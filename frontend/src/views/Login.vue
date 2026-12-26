<template>
  <div class="login-page">
    <div class="login-card">
      <div class="login-brand-row">
        <img :src="'/logo.png'" class="login-logo" alt="logo" />
        <div>
          <div class="login-brand">{{ brand.productName || '补阙' }}</div>
          <div class="login-ver">版本 {{ brand.productVersion || '0.1.8' }}</div>
        </div>
      </div>
      <p class="login-sub">{{ brand.productIntro || '补阙，你的漏洞治理补位官。漏洞不烂尾，处置有交代。' }}</p>
      <el-form label-position="top" @submit.prevent>
        <el-form-item label="账号">
          <el-input v-model="form.username" size="large" placeholder="用户名 / 邮箱" autocomplete="username" @keyup.enter="onLogin" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" size="large" type="password" show-password placeholder="密码" autocomplete="current-password" @keyup.enter="onLogin" />
        </el-form-item>
        <el-form-item v-if="captcha.show" label="验证码">
          <div class="captcha-row">
            <el-input v-model="form.captchaCode" placeholder="请输入验证码" />
            <img v-if="captcha.image" :src="captcha.image" class="captcha-img" @click="loadCaptcha" title="点击刷新" />
          </div>
        </el-form-item>
        <el-alert v-if="errorMsg" type="error" :title="errorMsg" show-icon :closable="false" class="err-alert" />
        <el-button type="primary" size="large" class="login-btn" :loading="loading" @click="onLogin">登 录</el-button>
      </el-form>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import http from '@/api/http';
import { fetchMe } from '@/stores/auth';

const route = useRoute();
const router = useRouter();
const brand = ref({});
const loading = ref(false);
const errorMsg = ref('');
const form = reactive({ username: '', password: '', captchaCode: '', captchaId: '' });
const captcha = reactive({ show: false, image: '' });

async function loadCaptcha() {
  try {
    const res = await http.get('/auth/captcha', { params: { username: form.username } });
    captcha.image = res.imageBase64 || '';
    form.captchaId = res.captchaId || '';
    if (res.required) captcha.show = true;
  } catch (e) { /* ignore */ }
}

async function onLogin() {
  errorMsg.value = '';
  if (!form.username || !form.password) { errorMsg.value = '请输入用户名和密码'; return; }
  loading.value = true;
  try {
    const res = await http.post('/auth/login', {
      username: form.username, password: form.password,
      captchaId: captcha.show ? form.captchaId : undefined,
      captchaCode: captcha.show ? form.captchaCode : undefined
    });
    localStorage.setItem('vuln.token', res.token);
    await fetchMe(true).catch(() => {});
    router.replace(route.query.redirect ? String(route.query.redirect) : '/workbench/posture');
  } catch (e) {
    errorMsg.value = e.message || '登录失败';
    if (e.data?.captchaRequired || String(e.message).includes('验证码')) {
      captcha.show = true;
      await loadCaptcha();
    }
  } finally {
    loading.value = false;
  }
}

onMounted(async () => {
  if (localStorage.getItem('buque-theme') !== 'light') document.documentElement.classList.add('dark');
  try { brand.value = await http.get('/system/branding'); } catch (e) { /* ignore */ }
  document.title = brand.value.productName || '补阙';
});
</script>

<style scoped>
.login-page { min-height: 100vh; display: flex; align-items: center; justify-content: center; background: radial-gradient(1200px 600px at 20% 15%, rgba(45, 212, 191, .14), transparent 60%), radial-gradient(900px 500px at 85% 85%, rgba(56, 189, 248, .1), transparent 55%), var(--bg); }
.login-card { width: 410px; background: var(--bg-elevated); border: 1px solid var(--border); border-radius: 14px; padding: 34px 36px; box-shadow: 0 24px 64px rgba(0,0,0,0.42); }
.login-brand-row { display: flex; align-items: center; gap: 14px; }
.login-logo { width: 50px; height: 50px; object-fit: contain; filter: drop-shadow(0 0 10px rgba(45,212,191,.35)); }
.login-brand { font-size: 26px; font-weight: 700; color: var(--text); letter-spacing: .02em; }
.login-ver { font-size: 12px; color: var(--muted); margin-top: 4px; }
.login-sub { color: var(--muted); font-size: 13px; margin: 16px 0 20px; line-height: 1.6; }
.captcha-row { display: flex; gap: 8px; width: 100%; }
.captcha-img { height: 40px; border-radius: 4px; cursor: pointer; border: 1px solid var(--border); }
.err-alert { margin-bottom: 12px; }
.login-btn { width: 100%; margin-top: 6px; letter-spacing: 4px; }
</style>
