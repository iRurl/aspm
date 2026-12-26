<template>
  <div class="page">
    <div class="page-header">
      <h2 class="page-title">密码策略管理</h2>
      <el-button v-if="canEdit" type="primary" :loading="saving" @click="savePolicy">保存</el-button>
    </div>

    <div v-loading="loading">
      <!-- 密码复杂度 -->
      <div class="card">
        <div class="card-head">密码复杂度</div>
        <el-form label-width="140px" class="policy-form">
          <el-form-item label="最小长度" required>
            <el-input-number v-model="form.minLength" :min="6" :max="32" :disabled="!canEdit" />
            <span class="unit">位（6–32）</span>
          </el-form-item>
          <el-form-item label="必须包含">
            <el-checkbox v-model="form.requireUpper" :disabled="!canEdit">大写字母</el-checkbox>
            <el-checkbox v-model="form.requireLower" :disabled="!canEdit">小写字母</el-checkbox>
            <el-checkbox v-model="form.requireDigit" :disabled="!canEdit">数字</el-checkbox>
            <el-checkbox v-model="form.requireSpecial" :disabled="!canEdit">特殊字符</el-checkbox>
          </el-form-item>
        </el-form>
      </div>

      <!-- 会话超时 -->
      <div class="card">
        <div class="card-head">会话超时</div>
        <el-form label-width="140px" class="policy-form">
          <el-form-item label="空闲超时" required>
            <el-input-number v-model="form.idleTimeoutMinutes" :min="5" :max="1440" :step="5" :disabled="!canEdit" />
            <span class="unit">分钟（无操作后需重新登录）</span>
          </el-form-item>
        </el-form>
      </div>

      <!-- 密码更换周期 -->
      <div class="card">
        <div class="card-head">密码更换周期</div>
        <el-form label-width="140px" class="policy-form">
          <el-form-item label="定期更换">
            <el-switch v-model="expireEnabled" :disabled="!canEdit" />
          </el-form-item>
          <el-form-item v-if="expireEnabled" label="更换周期" required>
            <el-input-number v-model="form.passwordExpireDays" :min="1" :max="3650" :disabled="!canEdit" />
            <span class="unit">天（到期后登录须先改密）</span>
          </el-form-item>
        </el-form>
        <p v-if="!canEdit" class="hint">当前账号无修改权限，仅可查看。</p>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue';
import { ElMessage } from 'element-plus';
import http from '@/api/http';
import { hasPerm } from '@/stores/auth';

const canEdit = computed(() => hasPerm('system.password-policy.edit'));
const loading = ref(false);
const saving = ref(false);
const expireEnabled = ref(false);

const form = reactive({
  minLength: 8,
  requireUpper: true,
  requireLower: true,
  requireDigit: true,
  requireSpecial: true,
  idleTimeoutMinutes: 30,
  maxLifetimeMinutes: 480,
  passwordExpireDays: 90,
});

async function loadPolicy() {
  loading.value = true;
  try {
    const data = await http.get('/system/password-policy');
    form.minLength = data.minLength;
    form.requireUpper = data.requireUpper;
    form.requireLower = data.requireLower;
    form.requireDigit = data.requireDigit;
    form.requireSpecial = data.requireSpecial;
    form.idleTimeoutMinutes = data.idleTimeoutMinutes;
    form.maxLifetimeMinutes = data.maxLifetimeMinutes;
    expireEnabled.value = data.passwordExpireDays > 0;
    form.passwordExpireDays = data.passwordExpireDays > 0 ? data.passwordExpireDays : 90;
  } catch (e) {
    ElMessage.error(e.message);
  } finally {
    loading.value = false;
  }
}

async function savePolicy() {
  saving.value = true;
  try {
    const data = await http.put('/system/password-policy', {
      minLength: form.minLength,
      requireUpper: form.requireUpper,
      requireLower: form.requireLower,
      requireDigit: form.requireDigit,
      requireSpecial: form.requireSpecial,
      idleTimeoutMinutes: form.idleTimeoutMinutes,
      maxLifetimeMinutes: Math.max(form.maxLifetimeMinutes, form.idleTimeoutMinutes),
      passwordExpireDays: expireEnabled.value ? form.passwordExpireDays : 0,
    });
    form.maxLifetimeMinutes = data.maxLifetimeMinutes;
    expireEnabled.value = data.passwordExpireDays > 0;
    if (data.passwordExpireDays > 0) form.passwordExpireDays = data.passwordExpireDays;
    ElMessage.success('已保存');
  } catch (e) {
    ElMessage.error(e.message);
  } finally {
    saving.value = false;
  }
}

onMounted(loadPolicy);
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
.card-head {
  font-weight: 600;
  margin-bottom: 16px;
}
.policy-form {
  max-width: 760px;
}
.unit {
  margin-left: 8px;
  color: var(--el-text-color-secondary);
  font-size: 13px;
}
.hint {
  margin: 0;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  line-height: 1.6;
}
</style>
