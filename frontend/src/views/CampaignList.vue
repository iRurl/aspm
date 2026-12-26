<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { fetchCampaigns, fetchCampaignSummary, previewCampaign, createCampaign } from '@/api/campaign'
import { hasPerm } from '@/stores/auth'

const router = useRouter()
const PAGE_SIZE = 20

// 列表与汇总数据
const loading = ref(false)
const campaigns = ref([])
const summary = ref({
  campaigns: 0,
  open: 0,
  closed: 0,
  vulnTotal: 0,
  vulnClosed: 0,
  progressPercent: 0
})
const total = ref(0)
const pageIndex = ref(0)

// 新建战役弹窗
const dialogVisible = ref(false)
const previewLoading = ref(false)
const createLoading = ref(false)
const previewText = ref('')
const form = reactive({
  name: '',
  groupType: 'CVE',
  lines: '',
  deadline: '',
  description: '',
  includeWhitelisted: false
})

const groupLabel = computed(() => {
  if (form.groupType === 'COMPONENT') return '组件'
  if (form.groupType === 'REG') return '监管编号'
  return '编号'
})

const linesPlaceholder = computed(() => {
  if (form.groupType === 'COMPONENT') return '每行一个。修复版本写在竖线后，例如 log4j-core|2.17.1'
  if (form.groupType === 'REG') return '每行一个监管编号，可填多个。纳入已关联到这些台账的资产漏洞。'
  return '每行一个，可填多个。带 CVE、CNVD、CNNVD 前缀的会自动识别。\nCVE-2024-1234\nCNVD-2024-00001'
})

function groupTypeLabel(type) {
  if (type === 'COMPONENT') return '组件'
  if (type === 'REG') return '监管编号'
  if (type === 'MIXED') return '多个编号'
  return type
}

function buildPayload() {
  const raw = form.lines.trim()
  const groupKeys = raw.split(/[\n,，;；]+/).map(s => s.trim()).filter(Boolean)
  return {
    name: form.name || undefined,
    groupType: form.groupType,
    groupKey: raw || undefined,
    groupKeys,
    deadline: form.deadline || undefined,
    description: form.description || undefined,
    includeWhitelisted: form.includeWhitelisted
  }
}

async function loadData() {
  loading.value = true
  try {
    const [pageData, summaryData] = await Promise.all([
      fetchCampaigns(pageIndex.value, PAGE_SIZE),
      fetchCampaignSummary()
    ])
    campaigns.value = pageData.content || []
    total.value = pageData.totalElements || 0
    summary.value = summaryData
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    loading.value = false
  }
}

function handlePageChange(page) {
  pageIndex.value = page - 1
  loadData()
}

function goDetail(row) {
  router.push(`/vulnerabilities/campaigns/${row.id}`)
}

function openCreateDialog() {
  previewText.value = ''
  dialogVisible.value = true
}

async function handlePreview() {
  previewLoading.value = true
  try {
    const res = await previewCampaign(buildPayload())
    const regTip = res.regWithoutHits ? ` ${res.regWithoutHits} 个监管编号没有关联到资产漏洞。` : ''
    previewText.value = `按 ${res.keyCount || 0} 个编号匹配，可纳入 ${res.total} 条。同一模块合并为一张工单，将新建 ${res.willCreateWorkOrder} 张，已有工单 ${res.alreadyHasWorkOrder} 条。另有 ${res.skippedInOtherCampaign} 条已在其他进行中的战役里。${regTip}`
  } catch (err) {
    previewText.value = ''
    ElMessage.error(err.message)
  } finally {
    previewLoading.value = false
  }
}

async function handleCreate() {
  createLoading.value = true
  try {
    const res = await createCampaign(buildPayload())
    ElMessage.success(`已创建，纳入 ${res.total} 条，新建工单 ${res.createdWorkOrders || 0} 张`)
    dialogVisible.value = false
    router.push(`/vulnerabilities/campaigns/${res.id}`)
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    createLoading.value = false
  }
}

onMounted(loadData)
</script>

<template>
  <div class="campaign-list-page">
    <div class="page-card">
      <div class="page-topbar">
        <div class="title-with-help">
          <h1>漏洞战役</h1>
          <el-popover placement="bottom-start" :width="360" trigger="hover">
            <template #reference>
              <button type="button" class="help-btn" aria-label="战役说明">
                <el-icon :size="16"><QuestionFilled /></el-icon>
              </button>
            </template>
            <div class="help-pop">
              <p>把同一编号或同一组件的未关闭漏洞放进一次限期整治。同一个模块的漏洞汇聚成一张工单。</p>
            </div>
          </el-popover>
        </div>
        <div class="toolbar-actions">
          <el-button v-if="hasPerm('vuln.campaign.manage')" type="primary" @click="openCreateDialog">新建战役</el-button>
          <el-button @click="loadData">刷新</el-button>
        </div>
      </div>

      <div class="summary-cards">
        <div class="sum-card">
          <div class="sum-num">{{ summary.campaigns }}</div>
          <div class="sum-label">总战役数</div>
        </div>
        <div class="sum-card">
          <div class="sum-num open">{{ summary.open }}</div>
          <div class="sum-label">进行中</div>
        </div>
        <div class="sum-card">
          <div class="sum-num done">{{ summary.closed }}</div>
          <div class="sum-label">已结束</div>
        </div>
        <div class="sum-card">
          <div class="sum-num">{{ summary.progressPercent }}%</div>
          <div class="sum-label">漏洞总体进度 {{ summary.vulnClosed }}/{{ summary.vulnTotal }}</div>
        </div>
      </div>
    </div>

    <div class="page-card table-card">
      <el-table v-loading="loading" :data="campaigns" style="width: 100%" @row-click="goDetail">
        <el-table-column label="名称" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">
            <el-button class="name-link" link type="primary" @click.stop="goDetail(row)">{{ row.name }}</el-button>
          </template>
        </el-table-column>
        <el-table-column label="归类" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">{{ groupTypeLabel(row.groupType) }} · {{ row.groupKey }}</template>
        </el-table-column>
        <el-table-column prop="deadline" label="截止日期" width="120" />
        <el-table-column label="进度" width="140">
          <template #default="{ row }">{{ row.openCount }} 未关 / {{ row.total }}</template>
        </el-table-column>
        <el-table-column label="超期" width="80">
          <template #default="{ row }">
            <span :class="{ overdue: row.overdueCount > 0 }">{{ row.overdueCount }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">{{ row.status === 'OPEN' ? '进行中' : '已结束' }}</template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          background
          layout="total, prev, pager, next"
          :total="total"
          :page-size="PAGE_SIZE"
          :current-page="pageIndex + 1"
          @current-change="handlePageChange"
        />
      </div>
    </div>

    <el-dialog v-model="dialogVisible" title="新建战役" width="560px" destroy-on-close>
      <el-form label-width="96px">
        <el-form-item label="名称">
          <el-input v-model="form.name" placeholder="不填则按归类自动生成" />
        </el-form-item>
        <el-form-item label="归类">
          <el-select v-model="form.groupType" style="width: 100%">
            <el-option label="CVE" value="CVE" />
            <el-option label="CNVD" value="CNVD" />
            <el-option label="CNNVD" value="CNNVD" />
            <el-option label="监管编号" value="REG" />
            <el-option label="组件和修复版本" value="COMPONENT" />
          </el-select>
        </el-form-item>
        <el-form-item :label="groupLabel">
          <el-input v-model="form.lines" type="textarea" :rows="5" :placeholder="linesPlaceholder" />
        </el-form-item>
        <el-form-item label="截止日期">
          <el-date-picker v-model="form.deadline" type="date" value-format="YYYY-MM-DD" placeholder="选择日期" />
        </el-form-item>
        <el-form-item label="白名单">
          <el-checkbox v-model="form.includeWhitelisted">把已加白的漏洞也纳入</el-checkbox>
        </el-form-item>
        <el-form-item label="说明">
          <el-input v-model="form.description" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <p v-if="previewText" class="preview">{{ previewText }}</p>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button :loading="previewLoading" @click="handlePreview">预览</el-button>
        <el-button type="primary" :loading="createLoading" @click="handleCreate">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.campaign-list-page {
  color: var(--el-text-color-primary);
}
.page-card {
  background: var(--bg-elevated);
  border-radius: 8px;
  padding: 16px;
  margin-bottom: 16px;
}
.page-topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
}
.title-with-help {
  display: flex;
  align-items: center;
  gap: 8px;
}
.title-with-help h1 {
  margin: 0;
  font-size: 20px;
}
.help-btn {
  border: none;
  background: transparent;
  cursor: pointer;
  padding: 4px;
  color: var(--el-text-color-secondary);
  display: inline-flex;
  align-items: center;
}
.toolbar-actions {
  display: flex;
  gap: 8px;
}
.summary-cards {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin-top: 16px;
}
.sum-card {
  background: var(--el-fill-color-light);
  border-radius: 8px;
  padding: 14px 16px;
}
.sum-num {
  font-size: 24px;
  font-weight: 600;
  line-height: 1.3;
}
.sum-num.open {
  color: var(--el-color-primary);
}
.sum-num.done {
  color: var(--el-color-success);
}
.sum-label {
  margin-top: 4px;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}
.table-card :deep(.el-table__row) {
  cursor: pointer;
}
.name-link {
  padding: 0;
  height: auto;
}
.overdue {
  color: var(--el-color-danger);
  font-weight: 600;
}
.pager {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
.preview {
  margin: 8px 0 0;
  padding: 10px 12px;
  border-radius: 6px;
  background: var(--el-color-primary-light-9);
  color: var(--el-color-primary-dark-2);
  font-size: 13px;
  line-height: 1.6;
}
</style>
