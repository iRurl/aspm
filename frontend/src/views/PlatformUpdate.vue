<template>
  <div class="page">
    <!-- 顶部标题与上传入口 -->
    <div class="page-header">
      <h2 class="page-title">平台更新</h2>
      <el-upload
        v-if="canUpload"
        :show-file-list="false"
        :auto-upload="false"
        accept=".zip"
        :disabled="uploading"
        :on-change="handleFileChange"
      >
        <el-button type="primary" :loading="uploading">上传 APP 更新包</el-button>
      </el-upload>
    </div>

    <div v-loading="loading">
      <!-- 当前运行环境信息 -->
      <div class="card">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="当前版本">
            {{ updateInfo?.productVersion || '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="验签密钥">
            <el-tag :type="updateInfo?.hmacConfigured ? 'success' : 'danger'" size="small" effect="plain">
              {{ updateInfo?.hmacConfigured ? '已配置' : '未配置' }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="安装目录">
            {{ updateInfo?.installRoot || '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="换包脚本">
            <el-tag :type="updateInfo?.applyScriptPresent ? 'success' : 'warning'" size="small" effect="plain">
              {{ updateInfo?.applyScriptPresent ? '已找到' : '未找到' }}
            </el-tag>
            <span class="mono">{{ updateInfo?.applyScript || 'scripts/deploy/apply-update.ps1' }}</span>
          </el-descriptions-item>
        </el-descriptions>
      </div>

      <!-- 更新包列表 -->
      <div class="card">
        <el-table :data="updateInfo?.packs || []" stripe>
          <el-table-column prop="toVersion" label="目标版本" width="120" />
          <el-table-column label="状态" width="110">
            <template #default="{ row }">
              <el-tag :type="statusTagType(row.status)" size="small" effect="plain">
                {{ statusLabel(row.status) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="originalFilename" label="文件" min-width="180" show-overflow-tooltip />
          <el-table-column label="内容" width="120">
            <template #default="{ row }">
              {{ row.hasJar ? 'jar' : '' }}{{ row.hasJar && row.hasFrontend ? ' + ' : '' }}{{ row.hasFrontend ? '前端' : '' }}
            </template>
          </el-table-column>
          <el-table-column label="校验说明" min-width="220" show-overflow-tooltip>
            <template #default="{ row }">
              {{ row.errorMessage || row.verifyMessage || '—' }}
            </template>
          </el-table-column>
          <el-table-column label="操作" width="160" fixed="right">
            <template #default="{ row }">
              <el-button
                v-if="canApply && (row.status === 'VERIFIED' || row.status === 'FAILED')"
                link
                type="primary"
                :loading="applyingId === row.id"
                @click="applyPack(row)"
              >
                应用更新
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue';
import { ElMessage, ElMessageBox } from 'element-plus';
import http from '@/api/http';
import { hasPerm } from '@/stores/auth';

const canUpload = computed(() => hasPerm('system.update.upload'));
const canApply = computed(() => hasPerm('system.update.apply'));

const loading = ref(false);
const uploading = ref(false);
const applyingId = ref(null);
const updateInfo = ref(null);
let pollTimer = null;

function statusLabel(status) {
  return {
    UPLOADING: '上传中',
    VERIFIED: '已校验',
    APPLYING: '应用中',
    APPLIED: '已应用',
    FAILED: '失败',
  }[status] || status;
}

function statusTagType(status) {
  return {
    VERIFIED: 'success',
    APPLYING: 'warning',
    APPLIED: 'success',
    FAILED: 'danger',
  }[status] || 'info';
}

function hasApplyingPack(data) {
  return !!data?.packs?.some((item) => item.status === 'APPLYING');
}

// 有更新包处于“应用中”时每 4 秒轮询一次状态
function startPolling() {
  if (pollTimer) return;
  pollTimer = setInterval(async () => {
    try {
      const data = await http.get('/system/updates');
      updateInfo.value = data;
      if (!hasApplyingPack(data)) stopPolling();
    } catch {
      // 换包期间服务短暂中断属正常现象，忽略单次轮询错误
    }
  }, 4000);
}

function stopPolling() {
  if (pollTimer) {
    clearInterval(pollTimer);
    pollTimer = null;
  }
}

async function loadStatus() {
  loading.value = true;
  try {
    const data = await http.get('/system/updates');
    updateInfo.value = data;
    if (hasApplyingPack(data)) startPolling();
    else stopPolling();
  } catch (e) {
    ElMessage.error(e.message);
  } finally {
    loading.value = false;
  }
}

async function handleFileChange(file) {
  const rawFile = file.raw;
  if (!rawFile) return;
  uploading.value = true;
  try {
    const formData = new FormData();
    formData.append('file', rawFile);
    const res = await http.post('/system/updates', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
      timeout: 600000,
    });
    ElMessage.success(res?.verifyMessage || '验签通过');
    await loadStatus();
  } catch (e) {
    ElMessage.error(e.message);
  } finally {
    uploading.value = false;
  }
}

async function applyPack(row) {
  try {
    await ElMessageBox.confirm(
      `将把平台升级到 ${row.toVersion}。服务会短暂中断；健康检查失败则回滚。确认应用？`,
      '应用更新',
      { type: 'warning' },
    );
  } catch {
    return;
  }

  applyingId.value = row.id;
  try {
    const res = await http.post(`/system/updates/${row.id}/apply`);
    if (res?.launched === false && res?.applyCommand) {
      ElMessage.warning('未能自动拉起脚本，请在服务器执行：' + res.applyCommand);
    } else {
      ElMessage.success('已开始换包');
    }
    startPolling();
    await loadStatus();
  } catch (e) {
    ElMessage.error(e.message);
  } finally {
    applyingId.value = null;
  }
}

onMounted(loadStatus);
onUnmounted(stopPolling);
</script>

<style scoped>
.page {
  min-width: 0;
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
}
.mono {
  margin-left: 8px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  word-break: break-all;
}
</style>
