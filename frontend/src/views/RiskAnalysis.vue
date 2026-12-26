<script setup>
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '@/api/http'
import { downloadReport } from '@/api/report'
import ExportFormatField from '@/components/ExportFormatField.vue'

const PAGE_SIZE = 20

const router = useRouter()
const inputLines = ref('')
const queriedLines = ref('')
const hasQueried = ref(false)
const loading = ref(false)
const exporting = ref(false)
const exportDialogVisible = ref(false)
const exportFormats = ref(['xlsx'])
const activeTab = ref('app')
const currentPage = ref(1)
const total = ref(0)
const level = ref('APP')
const summary = ref({
  systems: 0,
  projects: 0,
  modules: 0,
  total: 0,
  closed: 0,
  open: 0,
  falsePositive: 0,
  accepted: 0,
  whitelist: 0,
  baseline: 0
})
const groupRows = ref([])
const vulnRows = ref([])
const context = ref({})

const isTopLevel = computed(() => level.value === 'APP' || level.value === 'PROJECT')

const groupColumnLabel = computed(() => {
  if (level.value === 'PROJECT') return '项目'
  if (level.value === 'SYSTEM') return '系统'
  if (level.value === 'MODULE') return '模块'
  return '应用系统'
})

const childCountLabel = computed(() => {
  if (level.value === 'PROJECT') return '系统'
  if (level.value === 'MODULE') return '漏洞'
  return '模块'
})

const exportScopeText = computed(() => {
  const names = [
    context.value.projectName,
    context.value.systemName,
    context.value.moduleName
  ].filter(Boolean)
  if (!names.length) return '本次查询的全部结果'
  return [activeTab.value === 'app' ? '应用系统' : '项目', ...names].join(' / ')
})

function buildQueryPayload() {
  return {
    lines: queriedLines.value,
    view: activeTab.value === 'app' ? 'APP' : 'PROJECT',
    projectKey: context.value.projectKey,
    systemKey: context.value.systemKey,
    moduleKey: context.value.moduleKey
  }
}

function openExportDialog() {
  exportFormats.value = ['xlsx']
  exportDialogVisible.value = true
}

async function submitExport() {
  if (!exportFormats.value.length) {
    ElMessage.warning('请至少选择一种导出格式')
    return
  }
  exporting.value = true
  try {
    const result = await http.post(
      '/vuln-risk/export',
      {
        ...buildQueryPayload(),
        page: 0,
        size: PAGE_SIZE,
        formats: exportFormats.value.slice()
      },
      { timeout: 180000 }
    )
    await downloadReport(result.id, result.downloadName)
    exportDialogVisible.value = false
    ElMessage.success('已生成报告')
  } catch (err) {
    ElMessage.error(err.message || '导出失败')
  } finally {
    exporting.value = false
  }
}

async function runQuery() {
  if (!inputLines.value.trim()) {
    ElMessage.warning('请填写编号或组件')
    return
  }
  queriedLines.value = inputLines.value
  hasQueried.value = true
  context.value = {}
  currentPage.value = 1
  await loadData()
}

function handleTabChange() {
  context.value = {}
  currentPage.value = 1
  if (hasQueried.value) loadData()
}

function goRoot() {
  context.value = {}
  currentPage.value = 1
  loadData()
}

function goProject() {
  context.value = {
    projectKey: context.value.projectKey,
    projectName: context.value.projectName
  }
  currentPage.value = 1
  loadData()
}

function goSystem() {
  context.value = {
    projectKey: context.value.projectKey,
    projectName: context.value.projectName,
    systemKey: context.value.systemKey,
    systemName: context.value.systemName
  }
  currentPage.value = 1
  loadData()
}

function drillInto(row) {
  if (level.value === 'PROJECT') {
    context.value = { projectKey: row.key, projectName: row.name }
  } else if (level.value === 'APP' || level.value === 'SYSTEM') {
    context.value = {
      ...context.value,
      systemKey: row.key,
      systemName: row.name,
      moduleKey: undefined,
      moduleName: undefined
    }
  } else if (level.value === 'MODULE') {
    context.value = {
      ...context.value,
      moduleKey: row.key,
      moduleName: row.name
    }
  }
  currentPage.value = 1
  loadData()
}

function handlePageChange(current) {
  currentPage.value = current
  loadData()
}

async function loadData() {
  loading.value = true
  try {
    const result = await http.post('/vuln-risk/query', {
      ...buildQueryPayload(),
      page: currentPage.value - 1,
      size: PAGE_SIZE
    })
    summary.value = result.summary
    level.value = result.level
    total.value = result.totalElements || 0
    if (result.level === 'VULN') {
      groupRows.value = []
      vulnRows.value = result.rows || []
    } else {
      vulnRows.value = []
      groupRows.value = result.rows || []
    }
  } catch (err) {
    ElMessage.error(err.message || '查询失败')
  } finally {
    loading.value = false
  }
}

function openVulnDetail(id) {
  const href = router.resolve({ name: 'vuln-detail', params: { id } }).href
  window.open(href, '_blank')
}
</script>

<template>
  <div class="page">
    <div class="page-header">
      <div class="title-with-help">
        <h1 class="page-title">风险排查</h1>
        <el-popover placement="bottom-start" width="380" trigger="hover">
          <template #reference>
            <button type="button" class="help-btn" aria-label="风险排查说明">
              <el-icon :size="16"><QuestionFilled /></el-icon>
            </button>
          </template>
          <p class="help-text">
            应用系统和项目分开看。应用系统从系统点进模块，再看漏洞。项目从项目点进系统、模块，再看漏洞。编号精确匹配。组件名相等，填了版本则受影响版本里要包含它。
          </p>
        </el-popover>
      </div>
    </div>

    <div v-loading="loading" class="page-card">
      <div class="query-bar">
        <el-input
          v-model="inputLines"
          type="textarea"
          :rows="3"
          placeholder="一行一个。编号写 CVE-2014-3625；组件写 log4j-core，或 log4j-core 2.14.1"
          @keydown.ctrl.enter="runQuery"
        />
        <el-button type="primary" @click="runQuery">查询</el-button>
      </div>

      <el-empty
        v-if="!hasQueried"
        description="输入编号或组件后查询"
      />
      <el-empty
        v-else-if="
          !summary.total &&
          !context.projectKey &&
          !context.systemKey &&
          !context.moduleKey
        "
        description="没有命中。库里没有带这些编号或组件的漏洞"
      />
      <template v-else>
        <div class="summary-cards">
          <div class="sum-card">
            <div class="sum-num">{{ summary.systems }}</div>
            <div class="sum-label">涉及系统</div>
          </div>
          <div class="sum-card">
            <div class="sum-num">{{ summary.projects }}</div>
            <div class="sum-label">涉及项目</div>
          </div>
          <div class="sum-card">
            <div class="sum-num">{{ summary.modules }}</div>
            <div class="sum-label">涉及模块</div>
          </div>
          <div class="sum-card">
            <div class="sum-num">{{ summary.total }}</div>
            <div class="sum-label">
              已关闭 {{ summary.closed }} · 进行中 {{ summary.open }}<br />
              误报 {{ summary.falsePositive }} · 风险接受 {{ summary.accepted }} ·
              白名单 {{ summary.whitelist }} · 基线 {{ summary.baseline }}
            </div>
          </div>
        </div>

        <el-tabs v-model="activeTab" @tab-change="handleTabChange">
          <el-tab-pane label="应用系统" name="app" />
          <el-tab-pane label="项目" name="project" />
        </el-tabs>

        <div class="crumb">
          <button type="button" :class="{ current: isTopLevel }" @click="goRoot">
            {{ activeTab === 'app' ? '全部应用系统' : '全部项目' }}
          </button>
          <template v-if="context.projectName">
            <span class="sep">/</span>
            <button
              type="button"
              :class="{ current: level === 'SYSTEM' }"
              @click="goProject"
            >
              {{ context.projectName }}
            </button>
          </template>
          <template v-if="context.systemName">
            <span class="sep">/</span>
            <button
              type="button"
              :class="{ current: level === 'MODULE' }"
              @click="goSystem"
            >
              {{ context.systemName }}
            </button>
          </template>
          <template v-if="context.moduleName">
            <span class="sep">/</span>
            <span class="current">{{ context.moduleName }}</span>
          </template>
          <span class="crumb-spacer" />
          <el-button :loading="exporting" @click="openExportDialog">
            导出报告
          </el-button>
        </div>

        <el-table
          v-if="level !== 'VULN'"
          :data="groupRows"
          style="width: 100%"
        >
          <el-table-column
            :label="groupColumnLabel"
            min-width="220"
            show-overflow-tooltip
          >
            <template #default="{ row }">
              <el-button
                link
                type="primary"
                class="name-link"
                @click="drillInto(row)"
              >
                {{ row.name }}
              </el-button>
            </template>
          </el-table-column>
          <el-table-column
            v-if="level === 'MODULE'"
            label="负责人"
            width="140"
            show-overflow-tooltip
          >
            <template #default="{ row }">{{ row.owner || '-' }}</template>
          </el-table-column>
          <el-table-column :label="childCountLabel" width="90">
            <template #default="{ row }">{{ row.childCount }}</template>
          </el-table-column>
          <el-table-column prop="closed" label="已关闭" width="90" />
          <el-table-column prop="open" label="进行中" width="90" />
          <el-table-column prop="falsePositive" label="误报" width="80" />
          <el-table-column prop="accepted" label="风险接受" width="100" />
          <el-table-column prop="whitelist" label="白名单" width="90" />
          <el-table-column prop="baseline" label="基线" width="80" />
        </el-table>

        <el-table v-else :data="vulnRows" style="width: 100%">
          <el-table-column label="漏洞" min-width="240" show-overflow-tooltip>
            <template #default="{ row }">
              <el-button
                link
                type="primary"
                class="name-link"
                @click="openVulnDetail(row.id)"
              >
                {{ row.title }}
              </el-button>
            </template>
          </el-table-column>
          <el-table-column
            prop="ref"
            label="编号 / 组件"
            min-width="200"
            show-overflow-tooltip
          />
          <el-table-column label="状态" width="120">
            <template #default="{ row }">
              <el-tag v-if="row.bucket === 'closed'" type="success" size="small">
                已关闭
              </el-tag>
              <el-tag v-else-if="row.bucket === 'open'" type="warning" size="small">
                进行中
              </el-tag>
              <el-tag v-else type="info" size="small">
                {{ row.asideLabel || '另计' }}
              </el-tag>
            </template>
          </el-table-column>
        </el-table>

        <div v-if="total > PAGE_SIZE" class="pagination-bar">
          <el-pagination
            background
            layout="total, prev, pager, next"
            :total="total"
            :page-size="PAGE_SIZE"
            :current-page="currentPage"
            @current-change="handlePageChange"
          />
        </div>
      </template>
    </div>

    <el-dialog
      v-model="exportDialogVisible"
      title="导出报告"
      width="520px"
      destroy-on-close
    >
      <el-form label-width="88px">
        <el-form-item label="范围">{{ exportScopeText }}</el-form-item>
        <ExportFormatField v-model="exportFormats" />
      </el-form>
      <template #footer>
        <el-button @click="exportDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="exporting" @click="submitExport">
          生成
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.page {
  padding: 16px;
  color: var(--el-text-color-primary);
}

.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}

.title-with-help {
  display: flex;
  align-items: center;
  gap: 6px;
}

.page-title {
  margin: 0;
  font-size: 20px;
  font-weight: 600;
}

.help-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 0;
  border: none;
  background: transparent;
  color: var(--el-text-color-secondary);
  cursor: help;
  line-height: 1;
}

.help-btn:hover {
  color: var(--el-color-primary);
}

.help-text {
  margin: 0;
  font-size: 13px;
  line-height: 1.55;
}

.page-card {
  background: var(--bg-elevated);
  border-radius: 8px;
  padding: 16px;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.06);
}

.query-bar {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  max-width: 760px;
  margin-bottom: 16px;
}

.query-bar .el-input {
  flex: 1;
}

.summary-cards {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 12px;
}

.sum-card {
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
  padding: 16px 12px;
  text-align: center;
  background: var(--bg-elevated);
}

.sum-num {
  font-size: 28px;
  font-weight: 700;
  line-height: 1.1;
  color: var(--el-text-color-primary);
}

.sum-label {
  margin-top: 6px;
  font-size: 13px;
  line-height: 1.5;
  color: var(--el-text-color-secondary);
}

.crumb {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  margin: 16px 0 12px;
  font-size: 14px;
}

.crumb button {
  padding: 0;
  border: 0;
  background: transparent;
  color: var(--el-color-primary);
  font: inherit;
  cursor: pointer;
}

.crumb button.current,
.crumb .current {
  color: var(--el-text-color-primary);
  font-weight: 650;
  cursor: default;
}

.crumb-spacer {
  flex: 1;
}

.sep {
  color: var(--el-text-color-secondary);
}

.name-link {
  text-decoration: underline;
}

.pagination-bar {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}
</style>
