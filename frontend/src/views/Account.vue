<template>
  <div class="page">
    <div class="page-header">
      <h2 class="page-title">账号与密码</h2>
    </div>

    <div class="card">
      <el-alert
        v-if="me?.mustChangePassword"
        type="warning"
        :closable="false"
        show-icon
        title="请先修改密码后再使用系统"
        style="margin-bottom: 16px"
      />

      <!-- 当前账号信息 -->
      <el-descriptions :column="1" border style="margin-bottom: 20px">
        <el-descriptions-item label="登录名">{{ username }}</el-descriptions-item>
        <el-descriptions-item label="显示名">{{ displayName }}</el-descriptions-item>
        <el-descriptions-item label="角色">{{ roleText }}</el-descriptions-item>
      </el-descriptions>

      <!-- 修改密码表单 -->
      <h3 class="section-title">修改密码</h3>
      <el-form label-width="100px" @submit.prevent>
        <el-form-item label="原密码">
          <el-input v-model="passwordForm.oldPassword" type="password" show-password autocomplete="current-password" />
        </el-form-item>
        <el-form-item label="新密码">
          <el-input v-model="passwordForm.newPassword" type="password" show-password autocomplete="new-password" />
        </el-form-item>
        <el-form-item label="确认新密码">
          <el-input v-model="passwordForm.confirm" type="password" show-password autocomplete="new-password" @keyup.enter="submitPassword" />
        </el-form-item>
        <el-form-item>
          <el-button v-if="canChangePassword" type="primary" :loading="submitting" @click="submitPassword">
            保存新密码
          </el-button>
        </el-form-item>
      </el-form>
      <p class="hint">{{ policyHintText }}</p>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue';
import { useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import http from '@/api/http';
import { authState, fetchMe, clearSession, hasPerm } from '@/stores/auth';

const router = useRouter();
const submitting = ref(false);
const policyHint = ref('');
const passwordForm = reactive({ oldPassword: '', newPassword: '', confirm: '' });

const me = computed(() => authState.me);
const username = computed(() =>
  me.value?.user?.username || me.value?.username || localStorage.getItem('vuln.username') || '-'
);
const displayName = computed(() =>
  me.value?.user?.displayName || localStorage.getItem('vuln.username') || username.value
);
const roleText = computed(() => {
  const roleNames = Array.isArray(me.value?.roleNames) ? me.value.roleNames.filter(Boolean) : [];
  const roles = roleNames.length ? roleNames : (me.value?.roles || authState.roles || []);
  return roles.join('、') || '-';
});
const canChangePassword = computed(() => hasPerm('system.account.password') || !!me.value?.mustChangePassword);
const policyHintText = computed(() => {
  const hint = policyHint.value || me.value?.passwordPolicyHint;
  const expiresAt = me.value?.passwordExpiresAt;
  const expireText = expiresAt ? ` 当前密码将于 ${String(expiresAt).replace('T', ' ').slice(0, 16)} 到期。` : '';
  return (hint ? `密码要求：${hint}。` : '初始密码为 Vuln@2026。') + expireText + '修改后请使用新密码重新登录。';
});

async function submitPassword() {
  if (!passwordForm.oldPassword || !passwordForm.newPassword) {
    ElMessage.warning('请填写完整');
    return;
  }
  if (passwordForm.newPassword !== passwordForm.confirm) {
    ElMessage.warning('两次输入的新密码不一致');
    return;
  }

  submitting.value = true;
  try {
    await http.post('/auth/change-password', {
      oldPassword: passwordForm.oldPassword,
      newPassword: passwordForm.newPassword,
    });
    ElMessage.success('密码已修改，请重新登录');
    try {
      await http.post('/auth/logout');
    } catch {
      // 改密后旧令牌可能已失效，注销失败不影响本地清理
    }
    clearSession();
    router.replace('/login');
  } catch (e) {
    ElMessage.error(e.message);
  } finally {
    submitting.value = false;
  }
}

onMounted(async () => {
  if (!authState.me) {
    try { await fetchMe(); } catch { /* 路由守卫已兜底 */ }
  }
  try {
    const data = await http.get('/system/password-policy');
    policyHint.value = data?.hint || '';
  } catch {
    // 无策略读取权限时使用 /auth/me 自带的提示
  }
});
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
  max-width: 520px;
  background: var(--bg-elevated);
  border-radius: 8px;
  padding: 16px;
  color: var(--el-text-color-primary);
}
.section-title {
  margin: 0 0 12px;
  font-size: 15px;
}
.hint {
  margin: 0;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  line-height: 1.6;
}
</style>
