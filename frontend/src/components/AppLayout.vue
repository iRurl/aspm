<template>
  <div class="app-shell">
    <header class="app-header">
      <div class="brand" @click="goModule('workbench')">
        <img :src="'/logo.png'" alt="logo" class="brand-logo" />
        <div class="brand-text">
          <span class="brand-name">{{ brand.productName || '补阙' }}</span>
          <span class="brand-ver">v{{ brand.productVersion || '0.1.8' }}</span>
        </div>
      </div>

      <nav class="top-nav">
        <button
          v-for="m in visibleModules"
          :key="m.key"
          class="top-nav-btn"
          :class="{ active: activeModule === m.key }"
          @click="goModule(m.key)"
        >{{ m.title }}</button>
      </nav>

      <div class="header-right">
        <div class="theme-switch" role="group" aria-label="界面风格">
          <button :class="{ active: theme === 'dark' }" @click="setTheme('dark')">暗色</button>
          <button :class="{ active: theme === 'light' }" @click="setTheme('light')">亮色</button>
        </div>

        <el-badge :value="unreadCount" :hidden="!unreadCount" :max="99" class="bell-badge">
          <button class="icon-btn" title="消息通知" @click="router.push('/notifications')">
            <el-icon :size="17"><Bell /></el-icon>
          </button>
        </el-badge>

        <el-dropdown @command="onUserCommand">
          <div class="header-user">
            <span class="user-dot"></span>
            <div class="user-meta">
              <div class="user-name">{{ displayName }}</div>
              <div class="user-role">{{ roleName }}</div>
            </div>
            <el-icon class="muted-icon"><ArrowDown /></el-icon>
          </div>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="account">账号设置</el-dropdown-item>
              <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
    </header>

    <div class="layout-body">
      <aside class="sidebar">
        <div class="sub-nav-title">{{ currentModuleTitle }}</div>
        <template v-for="(grp, gIdx) in sideGroups" :key="gIdx">
          <button v-if="grp.title" class="sub-nav-group" @click="toggleGroup(grp.key)">
            <el-icon class="group-arrow" :class="{ collapsed: collapsedGroups.has(grp.key) }"><ArrowDown /></el-icon>
            <span>{{ grp.title }}</span>
          </button>
          <template v-if="!collapsedGroups.has(grp.key)">
            <a
              v-for="item in grp.items"
              :key="item.path"
              class="sub-nav-item"
              :class="{ active: isItemActive(item.path) }"
              @click.prevent="router.push(item.path)"
              href="#"
            >{{ item.title }}</a>
          </template>
        </template>
        <el-empty v-if="!sideGroups.length" description="无可用菜单" :image-size="50" />
      </aside>

      <main class="main-area">
        <router-view />
      </main>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import http from '@/api/http';
import { authState, fetchMe, hasPerm, clearSession } from '@/stores/auth';
import menuConfig from '@/menu-config.json';

const route = useRoute();
const router = useRouter();

const MODULES = [
  { key: 'workbench', title: '工作台', groups: ['posture', 'workorder'], fallbackGroupTitle: '日常协同' },
  { key: 'vuln', title: '漏洞中心', groups: ['vuln'], fallbackGroupTitle: '' },
  { key: 'asset', title: '资产库', groups: ['asset'], fallbackGroupTitle: '' },
  { key: 'system', title: '系统管理', groups: ['system'], fallbackGroupTitle: '' }
];

const brand = ref({});
const theme = ref(localStorage.getItem('buque-theme') || 'dark');
const unreadCount = ref(0);
const activeModule = ref('workbench');
const collapsedGroups = reactive(new Set());

const displayName = computed(() => authState.me?.user?.displayName || authState.me?.user?.username || '用户');
const roleName = computed(() => {
  const names = authState.me?.roleNames;
  return Array.isArray(names) && names.length ? names.join(' / ') : (authState.me?.roles?.[0] || '平台用户');
});

function buildModuleGroups(m) {
  const out = [];
  for (const gk of m.groups) {
    const raw = menuConfig[gk] || [];
    const allowed = raw.filter((it) => hasPerm(it.menuCode));
    if (!allowed.length) continue;
    const byGroup = new Map();
    for (const it of allowed) {
      const g = it.group || (m.fallbackGroupTitle && gk !== 'posture' ? m.fallbackGroupTitle : '');
      if (!byGroup.has(g)) byGroup.set(g, []);
      byGroup.get(g).push(it);
    }
    for (const [gTitle, items] of byGroup.entries()) {
      out.push({ key: gk + ':' + gTitle, title: gTitle, items });
    }
  }
  return out;
}

const moduleGroupsCache = computed(() => {
  const map = {};
  for (const m of MODULES) map[m.key] = buildModuleGroups(m);
  return map;
});

const visibleModules = computed(() => MODULES.filter((m) => (moduleGroupsCache.value[m.key] || []).length > 0));
const sideGroups = computed(() => moduleGroupsCache.value[activeModule.value] || []);
const currentModuleTitle = computed(() => (MODULES.find((m) => m.key === activeModule.value) || {}).title || '导航');

function matchModuleByRoute() {
  const mod = route.meta?.module;
  if (mod === 'posture' || mod === 'workorder') return 'workbench';
  if (mod === 'vuln' || mod === 'asset' || mod === 'system') return mod;
  // 按菜单路径匹配
  for (const m of MODULES) {
    for (const g of moduleGroupsCache.value[m.key] || []) {
      if (g.items.some((it) => it.path === route.path)) return m.key;
    }
  }
  return activeModule.value;
}

watch(() => route.fullPath, () => { activeModule.value = matchModuleByRoute(); });

function isItemActive(path) {
  if (route.path === path) return true;
  // 列表页高亮对应详情页（如 /vulnerabilities/:id 高亮 /vulnerabilities）
  if (path.length > 1 && route.path.startsWith(path + '/') && path !== '/workbench/posture') return true;
  return false;
}

function goModule(key) {
  activeModule.value = key;
  const groups = moduleGroupsCache.value[key] || [];
  for (const g of groups) {
    if (g.items.length) { router.push(g.items[0].path); return; }
  }
}

function toggleGroup(key) {
  if (collapsedGroups.has(key)) collapsedGroups.delete(key);
  else collapsedGroups.add(key);
}

function setTheme(t) {
  theme.value = t;
  localStorage.setItem('buque-theme', t);
  document.documentElement.classList.remove('dark', 'light');
  document.documentElement.classList.add(t);
}

async function loadUnread() {
  try {
    const r = await http.get('/notifications/unread-count');
    unreadCount.value = typeof r === 'number' ? r : (r?.count ?? r?.unread ?? 0);
  } catch (e) { /* ignore */ }
}

function onUserCommand(cmd) {
  if (cmd === 'logout') {
    http.post('/auth/logout').catch(() => {}).finally(() => {
      clearSession();
      router.replace('/login');
    });
  } else if (cmd === 'account') {
    router.push('/system/account');
  }
}

onMounted(async () => {
  setTheme(theme.value);
  fetchMe().catch(() => {});
  try { brand.value = await http.get('/system/branding'); } catch (e) { /* ignore */ }
  activeModule.value = matchModuleByRoute();
  loadUnread();
  setInterval(loadUnread, 60000);
});
</script>

<style scoped>
.app-shell { display: flex; flex-direction: column; height: 100vh; background: var(--bg); color: var(--text); overflow: hidden; }
.app-header { display: flex; align-items: center; gap: 24px; padding: 0 20px; height: var(--header-h); flex-shrink: 0; background: linear-gradient(180deg, var(--header-from) 0%, var(--header-to) 100%); color: var(--nav-strong); border-bottom: 1px solid var(--nav-line); box-shadow: 0 1px rgba(45,212,191,0.08); z-index: 10; }
.brand { display: flex; align-items: center; gap: 10px; cursor: pointer; user-select: none; }
.brand-logo { width: 30px; height: 30px; object-fit: contain; filter: drop-shadow(0 0 8px rgba(45,212,191,0.25)); }
.brand-text { display: flex; align-items: baseline; gap: 8px; }
.brand-name { font-size: 16px; font-weight: 700; color: var(--nav-strong); letter-spacing: .02em; }
.brand-ver { font-size: 11px; color: var(--nav-muted); background: var(--accent-soft); padding: 2px 6px; border-radius: 4px; }
.top-nav { display: flex; align-items: center; gap: 4px; flex: 1; min-width: 0; }
.top-nav-btn { border: none; background: transparent; color: var(--nav-text); padding: 7px 14px; border-radius: 6px; cursor: pointer; font-size: 14px; font-family: inherit; transition: background .15s, color .15s; }
.top-nav-btn:hover { background: var(--nav-hover-bg); color: var(--nav-strong); }
.top-nav-btn.active { background: var(--nav-active-bg); color: var(--nav-active); font-weight: 600; }
.header-right { display: flex; align-items: center; gap: 16px; }
.theme-switch { display: inline-flex; padding: 2px; border: 1px solid var(--border); border-radius: 6px; background: var(--bg-elevated); }
.theme-switch button { border: none; background: transparent; color: var(--nav-muted); font-size: 12px; padding: 4px 10px; border-radius: 4px; cursor: pointer; font-family: inherit; }
.theme-switch button.active { background: var(--nav-active-bg); color: var(--nav-active); font-weight: 600; }
.icon-btn { border: 1px solid var(--border); background: var(--bg-elevated); color: var(--nav-text); width: 32px; height: 32px; border-radius: 6px; display: flex; align-items: center; justify-content: center; cursor: pointer; }
.icon-btn:hover { color: var(--nav-active); border-color: var(--accent); }
.bell-badge { display: flex; }
.header-user { display: flex; align-items: center; gap: 8px; cursor: pointer; outline: none; color: var(--nav-strong); }
.user-dot { width: 8px; height: 8px; border-radius: 50%; background: var(--accent); box-shadow: 0 0 8px rgba(45,212,191,0.6); }
.user-name { font-size: 13px; font-weight: 500; line-height: 1.2; }
.user-role { font-size: 11px; color: var(--nav-muted); margin-top: 2px; }
.muted-icon { color: var(--nav-muted); }
.layout-body { display: flex; flex: 1; min-height: 0; width: 100%; }
.sidebar { width: var(--sidebar-w); flex-shrink: 0; background: linear-gradient(180deg, var(--sidebar-from) 0%, var(--sidebar-to) 100%); border-right: 1px solid var(--nav-line); padding: 12px 8px; overflow-y: auto; }
.sub-nav-title { font-size: 12px; font-weight: 650; letter-spacing: .06em; color: var(--nav-muted); padding: 4px 10px 10px; text-transform: uppercase; }
.sub-nav-group { display: flex; align-items: center; gap: 6px; width: 100%; margin: 10px 0 3px; padding: 6px 8px; border: none; border-top: 1px solid var(--nav-line); background: transparent; color: var(--nav-muted); cursor: pointer; font-size: 12px; font-weight: 600; font-family: inherit; text-align: left; }
.sub-nav-group:hover { color: var(--nav-strong); }
.group-arrow { font-size: 12px; transition: transform .15s; }
.group-arrow.collapsed { transform: rotate(-90deg); }
.sub-nav-item { display: block; padding: 7px 10px 7px 16px; margin: 1px 0; border-radius: 6px; font-size: 13px; color: var(--nav-text); text-decoration: none; position: relative; transition: all .15s; cursor: pointer; }
.sub-nav-item:hover { background: var(--nav-hover-bg); color: var(--nav-strong); }
.sub-nav-item.active { background: var(--nav-active-bg); color: var(--nav-active); font-weight: 600; }
.sub-nav-item.active::before { content: ''; position: absolute; left: 0; top: 6px; bottom: 6px; width: 3px; border-radius: 2px; background: var(--accent); }
.main-area { flex: 1; min-width: 0; overflow: auto; background: var(--bg); padding: 16px 20px; color: var(--text); }
</style>
