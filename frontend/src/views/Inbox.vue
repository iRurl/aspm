<template>
  <div class="page">
    <div class="page-topbar">
      <h1 class="page-title-lg">消息</h1>
      <div class="toolbar-actions">
        <el-checkbox v-model="unreadOnly" @change="resetPage">仅未读</el-checkbox>
        <el-button :disabled="!unreadCount" @click="markAllRead">全部已读</el-button>
        <el-button :loading="loading" @click="loadMessages">刷新</el-button>
      </div>
    </div>

    <div class="page-body">
      <el-card shadow="never" class="proto-card">
        <el-table v-loading="loading" :data="messages" stripe @row-click="openMessage">
          <el-table-column label="" width="44">
            <template #default="{ row }">
              <span class="dot" :class="{ unread: !row.read }"></span>
            </template>
          </el-table-column>
          <el-table-column prop="title" label="标题" min-width="160" show-overflow-tooltip />
          <el-table-column prop="body" label="内容" min-width="320" show-overflow-tooltip />
          <el-table-column label="时间" width="180">
            <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
          </el-table-column>
        </el-table>
        <p v-if="!loading && !messages.length" class="hint">暂无消息</p>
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
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '@/api/http'

const PAGE_SIZE = 20

const router = useRouter()
const loading = ref(false)
const unreadOnly = ref(false)
const messages = ref([])
const total = ref(0)
const page = ref(0)
const unreadCount = ref(0)
const pageSize = PAGE_SIZE

// 日期格式化为 YYYY-MM-DD HH:mm:ss
function formatDateTime(value) {
  if (value == null || value === '') return '—'
  const date = value instanceof Date ? value : new Date(value)
  if (Number.isNaN(date.getTime())) return String(value)
  const pad = (n) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

function notifyHeaderRefresh() {
  window.dispatchEvent(new Event('notify-refresh'))
}

async function loadMessages() {
  loading.value = true
  try {
    const res = await http.get('/notifications', {
      params: { unreadOnly: unreadOnly.value, page: page.value, size: PAGE_SIZE },
    })
    messages.value = res?.content || []
    total.value = res?.totalElements || 0
    const unreadRes = await http.get('/notifications/unread-count')
    unreadCount.value = unreadRes?.count || 0
    notifyHeaderRefresh()
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    loading.value = false
  }
}

function resetPage() {
  page.value = 0
  loadMessages()
}

function changePage(current) {
  page.value = current - 1
  loadMessages()
}

async function markAllRead() {
  try {
    await http.post('/notifications/read-all')
    await loadMessages()
  } catch (err) {
    ElMessage.error(err.message)
  }
}

async function openMessage(row) {
  try {
    if (!row.read) {
      await http.post(`/notifications/${row.id}/read`)
    }
    notifyHeaderRefresh()
  } catch {
    // 标记已读失败不阻塞跳转
  }
  if (row.linkPath) router.push(row.linkPath)
}

onMounted(loadMessages)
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
  flex-wrap: wrap;
  gap: 12px;
}
.page-title-lg {
  margin: 0;
  font-size: 20px;
}
.toolbar-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}
.proto-card {
  background: var(--bg-elevated);
  border-radius: 8px;
}
.proto-card :deep(.el-card__body) {
  padding: 16px 20px;
}
.proto-card :deep(.el-table__row) {
  cursor: pointer;
}
.dot {
  display: inline-block;
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: transparent;
}
.dot.unread {
  background: var(--el-color-primary);
}
.hint {
  margin: 16px 0 0;
  color: var(--el-text-color-secondary);
  font-size: 13px;
}
.pager {
  margin-top: 12px;
  display: flex;
  justify-content: flex-end;
}
</style>
