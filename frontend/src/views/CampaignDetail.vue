<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowRight, ArrowDown } from '@element-plus/icons-vue'
import { fetchCampaign, closeCampaign, addCampaignItems, removeCampaignItem } from '@/api/campaign'
import { fetchVulnerabilities } from '@/api/vuln'
import { authState, hasPerm } from '@/stores/auth'

const route = useRoute()
const router = useRouter()

const GROUP_PAGE_SIZE = 20
const ITEM_PAGE_SIZE = 20

const loading = ref(false)
const detail = ref(null)

// 筛选条件：输入值与已应用值分开，点击“查询”后生效
const keywordInput = ref('')
const appliedKeyword = ref('')
const systemInput = ref('')
const appliedSystem = ref('')
const groupPage = ref(1)
const groupPages = ref({})
const collapsedMap = ref({})

// 添加漏洞弹窗
const addDialogVisible = ref(false)
const addKeyword = ref('')
const candidateRows = ref([])
const candidateLoading = ref(false)
const selectedIds = ref([])
const adding = ref(false)

const isPlatformAdmin = computed(() => authState.roles.includes('PLATFORM_ADMIN'))

const campaignId = computed(() => Number(route.params.id))

// 描述与名称重复时不单独展示
const displayDescription = computed(() => {
  const desc = detail.value?.description?.trim()
  return !desc || desc === detail.value?.name?.trim() ? '' : desc
})

const systemOptions = computed(() => {
  const set = new Set()
  for (const item of detail.value?.items || []) {
    if (item.appSystemName) set.add(item.appSystemName)
  }
  return [...set]
})

const filteredItems = computed(() => {
  const kw = appliedKeyword.value.trim().toLowerCase()
  return (detail.value?.items || []).filter(item => {
    if (appliedSystem.value && (item.appSystemName || '未归属系统') !== appliedSystem.value) return false
    if (!kw) return true
    return [item.appSystemName, item.subsystemName, item.title, item.assigneeName, item.ticketNo]
      .filter(Boolean)
      .join(' ')
      .toLowerCase()
      .includes(kw)
  })
})

// 按应用系统分组，未填写系统归入“未归属系统”
const systemGroups = computed(() => {
  const map = new Map()
  for (const item of filteredItems.value) {
    const name = item.appSystemName || '未归属系统'
    if (!map.has(name)) map.set(name, [])
    map.get(name).push(item)
  }
  return [...map.entries()].map(([name, rows]) => ({ name, rows }))
})

const pagedGroups = computed(() => {
  const start = (groupPage.value - 1) * GROUP_PAGE_SIZE
  return systemGroups.value.slice(start, start + GROUP_PAGE_SIZE)
})

function applyFilters() {
  appliedKeyword.value = keywordInput.value.trim()
  appliedSystem.value = systemInput.value
  groupPage.value = 1
  groupPages.value = {}
}

function isGroupExpanded(name) {
  return !collapsedMap.value[name]
}

function toggleGroup(name) {
  collapsedMap.value = { ...collapsedMap.value, [name]: !collapsedMap.value[name] }
}

function getGroupPage(name) {
  return groupPages.value[name] || 1
}

function setGroupPage(name, page) {
  groupPages.value = { ...groupPages.value, [name]: page }
}

function groupRows(group) {
  const start = (getGroupPage(group.name) - 1) * ITEM_PAGE_SIZE
  return group.rows.slice(start, start + ITEM_PAGE_SIZE)
}

function openVulnDetail(id) {
  const href = router.resolve({ name: 'vuln-detail', params: { id } }).href
  window.open(href, '_blank')
}

function groupTypeLabel(type) {
  if (type === 'COMPONENT') return '组件'
  if (type === 'REG') return '监管编号'
  if (type === 'MIXED') return '多个编号'
  return type
}

function itemStatusText(item) {
  if (item.overdue) return '超期未关'
  if (item.closed) return '已关闭'
  if (item.dispositionStatus === 'IN_PROGRESS') return '处置中'
  if (item.dispositionStatus === 'FIXED') return '已修复'
  return '未关闭'
}

async function loadDetail() {
  loading.value = true
  try {
    detail.value = await fetchCampaign(campaignId.value)
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    loading.value = false
  }
}

async function handleCloseCampaign() {
  try {
    await ElMessageBox.confirm('结束后不再占用这些漏洞，已有工单保持不变。', '结束战役', { type: 'warning' })
  } catch {
    return
  }
  try {
    await closeCampaign(campaignId.value)
    ElMessage.success('已结束')
    await loadDetail()
  } catch (err) {
    ElMessage.error(err.message)
  }
}

function openAddDialog() {
  addKeyword.value = ''
  candidateRows.value = []
  selectedIds.value = []
  addDialogVisible.value = true
  searchCandidates()
}

async function searchCandidates() {
  candidateLoading.value = true
  try {
    const res = await fetchVulnerabilities({ keyword: addKeyword.value.trim(), page: 0, size: 20 })
    candidateRows.value = res.content || []
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    candidateLoading.value = false
  }
}

function handleSelectionChange(rows) {
  selectedIds.value = rows.map(row => row.id)
}

async function handleAddItems() {
  adding.value = true
  try {
    const res = await addCampaignItems(campaignId.value, selectedIds.value)
    ElMessage.success(`已加入 ${res?.added ?? selectedIds.value.length} 条`)
    addDialogVisible.value = false
    if (res && Array.isArray(res.items)) {
      detail.value = res
    } else {
      await loadDetail()
    }
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    adding.value = false
  }
}

async function handleRemoveItem(row) {
  try {
    await ElMessageBox.confirm(`移出「${row.title || row.vulnerabilityId}」？工单仍保留。`, '移出战役', { type: 'warning' })
  } catch {
    return
  }
  try {
    const res = await removeCampaignItem(campaignId.value, row.vulnerabilityId)
    ElMessage.success('已移出')
    if (res && Array.isArray(res.items)) {
      detail.value = res
    } else {
      await loadDetail()
    }
  } catch (err) {
    ElMessage.error(err.message)
  }
}

onMounted(loadDetail)
watch(() => route.params.id, (val, oldVal) => {
  if (val && val !== oldVal) loadDetail()
})
</script>

<template>
  <div v-loading="loading" class="campaign-detail-page">
    <div class="page-card">
      <div class="page-topbar">
        <div>
          <el-button link @click="router.push('/vulnerabilities/campaigns')">返回列表</el-button>
          <h1>{{ detail?.name || '漏洞战役' }}</h1>
          <p v-if="detail" class="sub">
            {{ detail.keys && detail.keys.length > 1 ? detail.keys.join('、') : `${groupTypeLabel(detail.groupType)} · ${detail.groupKey}` }}
            · 截止 {{ detail.deadline }} · {{ detail.openCount }} 未关 / {{ detail.total }}
            <span v-if="detail.overdueCount" class="overdue"> · 超期 {{ detail.overdueCount }}</span>
          </p>
        </div>
        <div class="actions">
          <el-button v-if="isPlatformAdmin && detail?.status === 'OPEN'" type="primary" @click="openAddDialog">添加漏洞</el-button>
          <el-button v-if="detail?.status === 'OPEN' && hasPerm('vuln.campaign.manage')" @click="handleCloseCampaign">结束战役</el-button>
        </div>
      </div>

      <p v-if="displayDescription" class="desc">说明：{{ displayDescription }}</p>

      <div class="filters">
        <el-input
          v-model="keywordInput"
          clearable
          placeholder="系统、模块、漏洞、处理人、工单"
          style="width: 280px"
          @keyup.enter="applyFilters"
        />
        <el-select v-model="systemInput" clearable placeholder="全部系统" style="width: 180px">
          <el-option v-for="name in systemOptions" :key="name" :label="name" :value="name" />
        </el-select>
        <el-button type="primary" @click="applyFilters">查询</el-button>
      </div>
    </div>

    <div v-for="group in pagedGroups" :key="group.name" class="page-card group-card">
      <button type="button" class="group-title" @click="toggleGroup(group.name)">
        <el-icon :size="14">
          <ArrowDown v-if="isGroupExpanded(group.name)" />
          <ArrowRight v-else />
        </el-icon>
        <span>{{ group.name }}</span>
        <span class="count">{{ group.rows.length }}</span>
      </button>
      <template v-if="isGroupExpanded(group.name)">
        <el-table :data="groupRows(group)" style="width: 100%">
          <el-table-column prop="subsystemName" label="模块" min-width="140" show-overflow-tooltip />
          <el-table-column label="漏洞" min-width="220" show-overflow-tooltip>
            <template #default="{ row }">
              <el-button v-if="row.vulnerabilityId" link type="primary" @click="openVulnDetail(row.vulnerabilityId)">
                {{ row.title || '查看漏洞' }}
              </el-button>
              <span v-else>{{ row.title || '-' }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="assigneeName" label="处理人" width="140" show-overflow-tooltip />
          <el-table-column label="工单" width="170">
            <template #default="{ row }">
              <el-button v-if="row.workOrderId" link type="primary" @click="router.push(`/work-orders/${row.workOrderId}`)">
                {{ row.ticketNo || '查看' }}
              </el-button>
              <span v-else>-</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="120">
            <template #default="{ row }">
              <span :class="{ overdue: row.overdue }">{{ itemStatusText(row) }}</span>
            </template>
          </el-table-column>
          <el-table-column v-if="isPlatformAdmin && detail?.status === 'OPEN'" label="操作" width="80">
            <template #default="{ row }">
              <el-button link type="danger" @click="handleRemoveItem(row)">移出</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div v-if="group.rows.length > ITEM_PAGE_SIZE" class="pager inner">
          <el-pagination
            background
            layout="total, prev, pager, next"
            :total="group.rows.length"
            :page-size="ITEM_PAGE_SIZE"
            :current-page="getGroupPage(group.name)"
            @current-change="page => setGroupPage(group.name, page)"
          />
        </div>
      </template>
    </div>

    <div v-if="systemGroups.length > GROUP_PAGE_SIZE" class="pager page-card">
      <span class="pager-label">系统</span>
      <el-pagination
        background
        layout="total, prev, pager, next"
        :total="systemGroups.length"
        :page-size="GROUP_PAGE_SIZE"
        :current-page="groupPage"
        @current-change="page => (groupPage = page)"
      />
    </div>

    <el-dialog v-model="addDialogVisible" title="添加漏洞" width="720px" destroy-on-close>
      <div class="filters">
        <el-input
          v-model="addKeyword"
          clearable
          placeholder="标题、CVE、漏洞编号"
          style="width: 280px"
          @keyup.enter="searchCandidates"
        />
        <el-button type="primary" :loading="candidateLoading" @click="searchCandidates">查询</el-button>
      </div>
      <el-table v-loading="candidateLoading" :data="candidateRows" @selection-change="handleSelectionChange">
        <el-table-column type="selection" width="48" />
        <el-table-column prop="vulnNo" label="编号" width="180" show-overflow-tooltip />
        <el-table-column prop="title" label="漏洞" min-width="220" show-overflow-tooltip />
        <el-table-column prop="cveId" label="CVE" width="150" show-overflow-tooltip />
      </el-table>
      <template #footer>
        <el-button @click="addDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="adding" :disabled="!selectedIds.length" @click="handleAddItems">加入战役</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.campaign-detail-page {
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
  align-items: flex-start;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
}
.page-topbar h1 {
  margin: 4px 0 8px;
  font-size: 20px;
}
.sub {
  margin: 0;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}
.actions {
  display: flex;
  gap: 8px;
}
.desc {
  margin: 12px 0 0;
  font-size: 13px;
  color: var(--el-text-color-regular);
}
.filters {
  margin-top: 16px;
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.group-card {
  margin-bottom: 12px;
}
.group-title {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  border: none;
  background: transparent;
  padding: 4px 0 12px;
  font-size: 15px;
  font-weight: 600;
  color: var(--el-text-color-primary);
  cursor: pointer;
  text-align: left;
}
.count {
  color: var(--el-text-color-secondary);
  font-weight: 400;
  font-size: 13px;
}
.overdue {
  color: var(--el-color-danger);
  font-weight: 600;
}
.pager {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 12px;
}
.pager.inner {
  margin-top: 12px;
}
.pager-label {
  font-size: 13px;
  color: var(--el-text-color-secondary);
}
</style>
