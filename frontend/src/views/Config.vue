<template>
  <div>
    <div class="page-card">
      <div class="page-header">
        <h3 class="page-title">系统信息配置</h3>
      </div>
      <el-row :gutter="20">
        <el-col :span="14">
          <el-form label-width="110px" v-loading="loading">
            <el-form-item label="产品名称" required>
              <el-input v-model="form.productName" maxlength="64" show-word-limit />
            </el-form-item>
            <el-form-item label="产品版本">
              <el-input v-model="form.productVersion" maxlength="32" placeholder="如 0.1.8" />
            </el-form-item>
            <el-form-item label="产品简介">
              <el-input v-model="form.productIntro" type="textarea" :rows="4" maxlength="500" show-word-limit placeholder="显示在登录页与系统信息中的产品简介" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="saving" @click="saveProduct">保存系统信息</el-button>
              <el-button @click="loadConfig">重置</el-button>
            </el-form-item>
          </el-form>
        </el-col>
        <el-col :span="10">
          <el-card shadow="never">
            <template #header><span>系统 Logo</span></template>
            <div class="logo-box">
              <img v-if="logoUrl" :src="logoUrl" alt="logo" />
              <span v-else class="muted">尚未上传 Logo</span>
            </div>
            <el-upload
              :show-file-list="false"
              accept="image/png,image/jpeg,image/svg+xml,image/webp"
              :http-request="uploadLogo"
            >
              <el-button type="primary" plain :loading="uploading">上传 Logo</el-button>
            </el-upload>
            <div class="muted" style="margin-top:8px">建议 PNG/SVG，尺寸不超过 2MB。</div>
          </el-card>
        </el-col>
      </el-row>
    </div>

    <div class="page-card">
      <h3 class="page-title" style="margin-bottom:12px">登录页展示预览</h3>
      <div class="preview-box">
        <img :src="logoUrl || '/logo.png'" alt="logo" class="preview-logo" />
        <div>
          <div class="preview-title">{{ form.productName || '补阙' }}</div>
          <div class="preview-ver">版本 {{ form.productVersion || '0.1.8' }}</div>
          <p class="preview-intro">{{ form.productIntro }}</p>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue';
import { ElMessage } from 'element-plus';
import http from '@/api/http';

const form = ref({ productName: '', productVersion: '', productIntro: '' });
const logoUrl = ref('');
const loading = ref(false);
const saving = ref(false);
const uploading = ref(false);

async function loadConfig() {
  loading.value = true;
  try {
    const res = await http.get('/system/config');
    form.value = {
      productName: res.productName || '',
      productVersion: res.productVersion || '',
      productIntro: res.productIntro || ''
    };
    logoUrl.value = res.logoUrl ? `${res.logoUrl}?t=${Date.now()}` : '';
  } catch (e) {
    ElMessage.error(e.message || '加载失败');
  } finally {
    loading.value = false;
  }
}

async function saveProduct() {
  if (!form.value.productName.trim()) { ElMessage.warning('产品名称不能为空'); return; }
  saving.value = true;
  try {
    await http.put('/system/config', form.value);
    ElMessage.success('系统信息已保存');
    await loadConfig();
  } catch (e) {
    ElMessage.error(e.message || '保存失败');
  } finally {
    saving.value = false;
  }
}

async function uploadLogo(req) {
  uploading.value = true;
  try {
    const fd = new FormData();
    fd.append('file', req.file);
    const res = await http.post('/system/config/logo', fd);
    logoUrl.value = res.logoUrl ? `${res.logoUrl}?t=${Date.now()}` : '';
    ElMessage.success('Logo 已更新');
  } catch (e) {
    ElMessage.error(e.message || '上传失败');
  } finally {
    uploading.value = false;
  }
}

onMounted(loadConfig);
</script>

<style scoped>
.muted { color: #6b7280; font-size: 12px; }
.logo-box { min-height: 100px; display: flex; align-items: center; justify-content: center; border: 1px dashed var(--border-strong); border-radius: 6px; margin-bottom: 12px; padding: 12px; background: var(--subtle-bg); }
.logo-box img { max-width: 100%; max-height: 80px; }
.preview-box { display: flex; align-items: center; gap: 16px; }
.preview-logo { width: 56px; height: 56px; object-fit: contain; }
.preview-title { font-size: 20px; font-weight: 700; color: var(--text); }
.preview-ver { font-size: 13px; color: #6b7280; margin-top: 2px; }
.preview-intro { margin: 8px 0 0; color: #4b5563; }
</style>
