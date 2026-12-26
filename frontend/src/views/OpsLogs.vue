<template>
  <div class="page">
    <div class="page-header">
      <h2 class="page-title">运维日志</h2>
      <div class="header-actions">
        <el-button @click="loadFiles">刷新</el-button>
        <el-button type="primary" :disabled="!files.length" :loading="packingAll" @click="downloadPack()">
          打包下载全部
        </el-button>
      </div>
    </div>

    <div class="card" v-loading="loading">
      <p class="hint">
        按服务类别分文件。每次关键操作成功后追加一条，内容包含请求参数和响应。工具报文来自对接时的原始请求和回应。
      </p>
      <el-table :data="files" stripe>
        <el-table-column prop="label" label="类别" width="140" />
        <el-table-column prop="name" label="日期" width="140" />
        <el-table-column label="大小" width="120">
          <template #default="{ row }">{{ formatSize(row.size) }}</template>
        </el-table-column>
        <el-table-column label="更新时间" min-width="180">
          <template #default="{ row }">{{ formatDateTime(row.updatedAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="220">
          <template #default="{ row }">
            <el-button link type="primary" @click="downloadFile(row)">下载</el-button>
            <el-button link type="primary" @click="downloadPack(row.category, `${row.label}-日志.zip`)">
              打包该类别
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue';
import { ElMessage } from 'element-plus';
import http from '@/api/http';
import { saveBlob } from '@/utils/download';

const loading = ref(false);
const packingAll = ref(false);
const files = ref([]);

function formatSize(size = 0) {
  if (size < 1024) return `${size} B`;
  if (size < 1024 * 1024) return `${(size / 1024).toFixed(1)} KB`;
  return `${(size / 1024 / 1024).toFixed(1)} MB`;
}

function formatDateTime(value) {
  if (value == null || value === '') return '—';
  const date = value instanceof Date ? value : new Date(value);
  if (Number.isNaN(date.getTime())) return String(value);
  const pad = (n) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`;
}

async function loadFiles() {
  loading.value = true;
  try {
    files.value = await http.get('/system/ops-logs');
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载日志文件失败');
  } finally {
    loading.value = false;
  }
}

async function downloadFile(row) {
  try {
    const blob = await http.get('/system/ops-logs/file', {
      params: { category: row.category, month: row.month, name: row.name },
      responseType: 'blob',
    });
    saveBlob(blob, `${row.label}-${row.name}`);
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '下载失败');
  }
}

async function downloadPack(category, filename = '运维日志.zip') {
  if (!category) packingAll.value = true;
  try {
    const blob = await http.get('/system/ops-logs/pack', {
      params: category ? { category } : {},
      responseType: 'blob',
      timeout: 120000,
    });
    saveBlob(blob, filename);
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '打包失败');
  } finally {
    packingAll.value = false;
  }
}

onMounted(loadFiles);
</script>

<style scoped>
.page {
  min-width: 0;
  color: var(--el-text-color-primary);
}
.page-title {
  font-size: 18px;
}
.header-actions {
  display: flex;
  gap: 8px;
}
.card {
  background: var(--bg-elevated);
  border-radius: 8px;
  padding: 16px;
  color: var(--el-text-color-primary);
}
.hint {
  margin: 0 0 12px;
  color: var(--el-text-color-secondary);
  font-size: 13px;
}
</style>
