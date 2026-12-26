<template>
  <div class="page">
    <div class="page-topbar">
      <h1 class="page-title-lg">我的待办</h1>
      <div class="toolbar-actions">
        <el-button :loading="loading" @click="loadTodos">刷新</el-button>
      </div>
    </div>

    <div class="page-body">
      <el-card shadow="never" class="proto-card">
        <el-tabs v-model="activeView" @tab-change="resetPage">
          <el-tab-pane label="我的待办" name="TODO" />
          <el-tab-pane label="我参与的" name="PARTICIPATED" />
          <el-tab-pane label="我创建的" name="CREATED" />
          <el-tab-pane label="超期" name="OVERDUE" />
          <el-tab-pane label="挂起" name="SUSPENDED" />
          <el-tab-pane v-if="isPlatformAdmin" label="进行中" name="ALL" />
        </el-tabs>

        <el-table v-loading="loading" :data="todos" stripe>
          <el-table-column prop="ticketNo" label="工单号" min-width="150" show-overflow-tooltip />
          <el-table-column prop="title" label="标题" min-width="200" show-overflow-tooltip>
            <template #default="{ row }">
              <el-button link type="primary" class="title-link" @click="goDetail(row)">
                {{ row.title }}
              </el-button>
            </template>
          </el-table-column>
          <el-table-column label="漏洞数" width="120" align="center">
            <template #default="{ row }">
              <span v-if="row.itemChangePreview?.countChanged">
                {{ row.itemChangePreview.currentCount }} → {{ row.itemChangePreview.afterCount }}
              </span>
              <span v-else>{{ row.itemCount ?? 1 }}</span>
              <el-tag
                v-if="row.itemChangePreview?.willSplit"
                size="small"
                type="warning"
                effect="plain"
                style="margin-left: 4px"
              >拆单</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="类型" width="100">
            <template #default="{ row }">{{ todoTypeLabel(row.todoType) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="120">
            <template #default="{ row }">
              {{ statusLabel(row.status) }}
              <el-tag
                v-if="row.suspended"
                size="small"
                type="warning"
                effect="plain"
                style="margin-left: 4px"
              >挂起</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="currentStageName" label="当前阶段" width="110" />
          <el-table-column prop="assigneeName" label="负责人" width="110" show-overflow-tooltip />
          <el-table-column label="更新时间" width="170">
            <template #default="{ row }">{{ formatDateTime(row.updatedAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="100" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="goDetail(row)">
                {{ row.status === 'ACTIVE' ? '办理' : '查看' }}
              </el-button>
            </template>
          </el-table-column>
        </el-table>

        <div v-if="total > pageSize" class="pager">
          <el-pagination
            background
            layout="total, prev, pager, next"
            :total="total"
            :page-size="pageSize"
            :current-page="page + 1"
            @current-change="changePage"
          />
        </div>
      </el-card>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, watch, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { fetchWorkOrderTodos } from '@/api/workOrder'
import { authState } from '@/stores/auth'

const PAGE_SIZE = 20

const route = useRoute()
const router = useRouter()

// 原规格仅 PLATFORM_ADMIN 角色可见「进行中」标签
const isPlatformAdmin = computed(() =>
  (authState.me?.roles || authState.roles || []).includes('PLATFORM_ADMIN'),
)

const activeView = ref(
  typeof route.query.view === 'string' && route.query.view ? route.query.view : 'TODO',
)
const todos = ref([])
const loading = ref(false)
const page = ref(0)
const total = ref(0)
const pageSize = PAGE_SIZE

function todoTypeLabel(type) {
  if (type === 'APPROVAL') return '待审批'
  if (type === 'ASSIGNEE') return '待办理'
  if (type === 'APPROVED') return '曾审批'
  if (type === 'CREATED') return '我创建'
  return '-'
}

function statusLabel(status) {
  if (status === 'ACTIVE') return '进行中'
  if (status === 'CLOSED') return '已结束'
  if (status === 'CANCELLED') return '已取消'
  return status || '-'
}

function formatDateTime(value) {
  if (value == null || value === '') return '—'
  const date = value instanceof Date ? value : new Date(value)
  if (Number.isNaN(date.getTime())) return String(value)
  const pad = (n) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

function resetPage() {
  page.value = 0
  loadTodos()
}

function changePage(current) {
  page.value = current - 1
  loadTodos()
}

function goDetail(row) {
  router.push(`/work-orders/${row.id}`)
}

async function loadTodos() {
  loading.value = true
  try {
    const res = await fetchWorkOrderTodos({
      view: activeView.value,
      page: page.value,
      size: PAGE_SIZE,
    })
    todos.value = res?.content || []
    total.value = res?.totalElements || 0
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    loading.value = false
  }
}

watch(
  () => route.query.view,
  (view) => {
    activeView.value = typeof view === 'string' && view ? view : 'TODO'
    page.value = 0
    loadTodos()
  },
)

onMounted(loadTodos)
</script>

<style scoped>
.page {
  color: var(--el-text-color-primary);
}
.page-topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}
.page-title-lg {
  margin: 0;
  font-size: 20px;
}
.proto-card {
  background: var(--bg-elevated);
  border-radius: 8px;
}
.proto-card :deep(.el-card__body) {
  padding: 16px 20px;
}
.title-link {
  padding: 0;
  height: auto;
  text-align: left;
  white-space: normal;
}
.pager {
  margin-top: 12px;
  display: flex;
  justify-content: flex-end;
}
</style>
