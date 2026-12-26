<template>
  <div class="page">
    <div class="page-header">
      <h2 class="page-title">日志管理</h2>
    </div>

    <!-- 查询条件 -->
    <div class="card query-card">
      <el-form class="query-form" @submit.prevent>
        <el-form-item label="分类">
          <el-select v-model="query.category" clearable placeholder="全部" style="width: 140px">
            <el-option v-for="item in categories" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="等级">
          <el-select v-model="query.level" clearable placeholder="全部" style="width: 120px">
            <el-option v-for="item in levels" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="关键词">
          <el-input
            v-model="query.keyword"
            clearable
            placeholder="标题/详情/操作人"
            style="width: 200px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :disabled="!canQuery" @click="handleSearch">查询</el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 日志列表 -->
    <div class="card">
      <div class="table-wrap" v-loading="loading">
        <el-table :data="rows" stripe style="width: 100%">
          <el-table-column label="时间" width="170">
            <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="分类" width="110">
            <template #default="{ row }">{{ optionLabel(categories, row.category) }}</template>
          </el-table-column>
          <el-table-column label="等级" width="100">
            <template #default="{ row }">
              <el-tag :type="levelTagType(row.level)" size="small">{{ optionLabel(levels, row.level) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="action" label="动作" width="150" show-overflow-tooltip />
          <el-table-column prop="title" label="摘要" min-width="160" show-overflow-tooltip />
          <el-table-column prop="operatorUsername" label="操作人" width="120" />
          <el-table-column prop="clientIp" label="IP" width="130" />
          <el-table-column label="结果" width="80">
            <template #default="{ row }">
              <el-tag :type="row.success ? 'success' : 'danger'" size="small" effect="plain">
                {{ row.success ? '成功' : '失败' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="详情" min-width="200" show-overflow-tooltip>
            <template #default="{ row }">{{ row.detail || '—' }}</template>
          </el-table-column>
        </el-table>
      </div>

      <div class="pager-bar">
        <el-pagination
          background
          layout="total, sizes, prev, pager, next, jumper"
          :total="total"
          :page-size="pageSize"
          :current-page="page + 1"
          :page-sizes="[10, 20, 50]"
          @current-change="handlePageChange"
          @size-change="handleSizeChange"
        />
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue';
import { ElMessage } from 'element-plus';
import http from '@/api/http';
import { hasPerm } from '@/stores/auth';

const loading = ref(false);
const rows = ref([]);
const total = ref(0);
const page = ref(0);
const pageSize = ref(20);
const categories = ref([]);
const levels = ref([]);
const query = reactive({ category: '', level: '', keyword: '' });

const canQuery = computed(() => hasPerm('system.logs.query') || hasPerm('system.logs'));

function optionLabel(options, value) {
  const list = Array.isArray(options) ? options : (options && options.value ? options.value : []);
  if (value === null || value === undefined || value === '') return '—';
  return list.find((item) => item.value === value)?.label || value;
}

function levelTagType(level) {
  if (level === 'ERROR' || level === 'CRITICAL') return 'danger';
  if (level === 'WARN') return 'warning';
  return 'info';
}

function formatDateTime(value) {
  if (value == null || value === '') return '—';
  const date = value instanceof Date ? value : new Date(value);
  if (Number.isNaN(date.getTime())) return String(value);
  const pad = (n) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`;
}

async function loadMeta() {
  const data = await http.get('/system/op-logs/meta');
  categories.value = data.categories || [];
  levels.value = data.levels || [];
}

async function loadLogs() {
  if (!canQuery.value) {
    ElMessage.warning('无日志查询权限');
    return;
  }
  loading.value = true;
  try {
    const data = await http.get('/system/op-logs', {
      params: {
        page: page.value,
        size: pageSize.value,
        category: query.category || undefined,
        level: query.level || undefined,
        keyword: query.keyword || undefined,
      },
    });
    rows.value = data.content || [];
    total.value = data.totalElements || 0;
  } catch (e) {
    ElMessage.error(e.message);
  } finally {
    loading.value = false;
  }
}

function handleSearch() {
  page.value = 0;
  loadLogs();
}

function handleReset() {
  query.category = '';
  query.level = '';
  query.keyword = '';
  page.value = 0;
  loadLogs();
}

function handlePageChange(currentPage) {
  page.value = currentPage - 1;
  loadLogs();
}

function handleSizeChange(size) {
  pageSize.value = size;
  page.value = 0;
  loadLogs();
}

onMounted(async () => {
  try { await loadMeta(); } catch { /* 元数据失败时仍尝试加载日志 */ }
  await loadLogs();
});
</script>

<style scoped>
.page {
  min-width: 0;
  overflow-x: hidden;
  color: var(--el-text-color-primary);
}
.page-title {
  font-size: 18px;
}
.card {
  background: var(--bg-elevated);
  border-radius: 8px;
  padding: 16px;
  color: var(--el-text-color-primary);
  margin-bottom: 16px;
  min-width: 0;
}
.query-form {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 8px;
  align-items: flex-end;
}
.query-form :deep(.el-form-item) {
  margin-bottom: 8px;
  margin-right: 0;
}
.table-wrap {
  width: 100%;
  overflow-x: auto;
}
.pager-bar {
  margin-top: 14px;
  display: flex;
  justify-content: flex-end;
  flex-wrap: wrap;
}
</style>
