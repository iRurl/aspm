<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '@/api/http'
import { downloadReport, fetchReports } from '@/api/report'

const rows = ref([])
const total = ref(0)
const page = ref(0)
const size = ref(20)
const loading = ref(false)
const downloadingId = ref(null)
const users = ref([])

const filters = reactive({
  reportType: '',
  keyword: '',
  createdBy: undefined,
  createdRange: null
})

function formatDateTime(value) {
  if (value == null || value === '') return '—'
  const date = value instanceof Date ? value : new Date(value)
  if (Number.isNaN(date.getTime())) return String(value)
  const pad = (n) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

function userLabel(user) {
  if (!user) return ''
  const displayName = (user.displayName || '').trim()
  const username = (user.username || '').trim()
  return displayName && username ? `${displayName}（${username}）` : displayName || username
}

function sourceModeLabel(mode) {
  if (mode === 'SELECTION') return '勾选导出'
  if (mode === 'FILTER') return '筛选导出'
  if (mode === 'SCAN_TASK') return '扫描任务'
  if (mode === 'WORK_ORDER') return '整改清单'
  return mode || '-'
}

function sourceText(row) {
  if (row.reportType === 'SCAN_TASK') {
    if (row.sourceRef) return `任务：${row.sourceRef}`
    if (row.sourceId) return `任务 #${row.sourceId}`
    return '扫描任务'
  }
  if (row.reportType === 'WORK_ORDER') {
    if (row.sourceRef) return `工单：${row.sourceRef}`
    if (row.sourceId) return `工单 #${row.sourceId}`
    return '整改清单'
  }
  if (row.reportType === 'REGULATORY') return row.sourceRef || '监管漏洞'
  return sourceModeLabel(row.sourceMode)
}

function sourceRoute(row) {
  if (row.reportType === 'SCAN_TASK' && row.sourceId) {
    return { path: '/discovery/tasks', query: { taskId: String(row.sourceId) } }
  }
  if (row.reportType === 'WORK_ORDER' && row.sourceId) {
    return `/work-orders/${row.sourceId}`
  }
  if (row.reportType === 'REGULATORY') {
    return '/vulnerabilities/regulatory'
  }
  return null
}

async function loadReports() {
  loading.value = true
  try {
    const result = await fetchReports({
      reportType: filters.reportType || undefined,
      keyword: filters.keyword || undefined,
      createdBy: filters.createdBy,
      createdFrom: filters.createdRange?.[0],
      createdTo: filters.createdRange?.[1],
      page: page.value,
      size: size.value
    })
    rows.value = result?.content || []
    total.value = result?.totalElements || 0
  } catch (err) {
    ElMessage.error(err.message || '加载报告失败')
  } finally {
    loading.value = false
  }
}

function searchReports() {
  page.value = 0
  loadReports()
}

function resetFilters() {
  filters.reportType = ''
  filters.keyword = ''
  filters.createdBy = undefined
  filters.createdRange = null
  searchReports()
}

function handlePageChange(currentPage) {
  page.value = currentPage - 1
  loadReports()
}

function handleSizeChange(newSize) {
  size.value = newSize
  page.value = 0
  loadReports()
}

async function handleDownload(row) {
  downloadingId.value = row.id
  try {
    await downloadReport(row.id, row.downloadName)
  } catch (err) {
    ElMessage.error(err.message || '下载失败')
  } finally {
    downloadingId.value = null
  }
}

onMounted(async () => {
  try {
    users.value = (await http.get('/system/users')) || []
  } catch {
    users.value = []
  }
  await loadReports()
})
</script>

<template>
  <div class="page">
    <div class="page-header">
      <h1 class="page-title">报告中心</h1>
      <el-button @click="loadReports">刷新</el-button>
    </div>

    <div class="page-card filter-card">
      <el-form class="filter-form" inline @submit.prevent>
        <el-form-item label="类型">
          <el-select
            v-model="filters.reportType"
            clearable
            placeholder="全部"
            style="width: 120px"
          >
            <el-option label="漏洞报告" value="VULN_LIST" />
            <el-option label="整改清单" value="WORK_ORDER" />
            <el-option label="扫描报告" value="SCAN_TASK" />
            <el-option label="监管报告" value="REGULATORY" />
            <el-option label="风险排查" value="RISK" />
          </el-select>
        </el-form-item>
        <el-form-item label="关键词">
          <el-input
            v-model="filters.keyword"
            clearable
            placeholder="标题 / 报告号"
            style="width: 168px"
            @keyup.enter="searchReports"
          />
        </el-form-item>
        <el-form-item label="生成人">
          <el-select
            v-model="filters.createdBy"
            clearable
            filterable
            placeholder="全部"
            style="width: 160px"
          >
            <el-option
              v-for="user in users"
              :key="user.id"
              :label="user.label || userLabel(user)"
              :value="user.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="生成时间">
          <el-date-picker
            v-model="filters.createdRange"
            type="daterange"
            value-format="YYYY-MM-DD"
            range-separator="至"
            start-placeholder="开始"
            end-placeholder="结束"
            style="width: 228px"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="searchReports">查询</el-button>
          <el-button @click="resetFilters">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <div class="page-card">
      <el-table v-loading="loading" :data="rows" stripe style="width: 100%">
        <el-table-column
          prop="reportNo"
          label="报告号"
          min-width="160"
          show-overflow-tooltip
        />
        <el-table-column
          prop="title"
          label="标题"
          min-width="220"
          show-overflow-tooltip
        />
        <el-table-column label="类型" width="110">
          <template #default="{ row }">
            {{ row.reportTypeLabel || row.reportType }}
          </template>
        </el-table-column>
        <el-table-column prop="itemCount" label="条数" width="80" align="right" />
        <el-table-column
          prop="createdByName"
          label="生成人"
          width="120"
          show-overflow-tooltip
        />
        <el-table-column label="生成时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="来源" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">
            <router-link
              v-if="sourceRoute(row)"
              :to="sourceRoute(row)"
              class="source-link"
            >
              {{ sourceText(row) }}
            </router-link>
            <span v-else>{{ sourceText(row) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <el-button
              link
              type="primary"
              :loading="downloadingId === row.id"
              @click="handleDownload(row)"
            >
              下载
            </el-button>
          </template>
        </el-table-column>
      </el-table>
      <p v-if="!loading && !rows.length" class="empty-hint">暂无报告</p>
      <div class="pagination-bar">
        <el-pagination
          background
          layout="total, sizes, prev, pager, next, jumper"
          :total="total"
          :page-size="size"
          :page-sizes="[10, 20, 50, 100]"
          :current-page="page + 1"
          @current-change="handlePageChange"
          @size-change="handleSizeChange"
        />
      </div>
    </div>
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

.page-title {
  margin: 0;
  font-size: 20px;
  font-weight: 600;
}

.page-card {
  background: var(--bg-elevated);
  border-radius: 8px;
  padding: 16px;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.06);
}

.filter-card {
  margin-bottom: 12px;
  padding-bottom: 0;
}

.filter-form .el-form-item {
  margin-bottom: 16px;
}

.empty-hint {
  margin: 16px 0 0;
  color: var(--el-text-color-secondary);
  font-size: 13px;
}

.source-link {
  color: var(--el-color-primary);
  text-decoration: none;
}

.source-link:hover {
  text-decoration: underline;
}

.pagination-bar {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}
</style>
