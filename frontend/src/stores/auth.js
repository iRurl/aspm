import { reactive, computed } from 'vue';
import http from '@/api/http';

export const authState = reactive({
  me: null,
  menus: new Set(),
  roles: [],
  loadingMe: null
});

export async function fetchMe(force = false) {
  if (authState.me && !force) return authState.me;
  if (authState.loadingMe) return authState.loadingMe;
  authState.loadingMe = http.get('/auth/me')
    .then((data) => {
      authState.me = data;
      authState.menus = new Set(Array.isArray(data.menus) ? data.menus : []);
      authState.roles = Array.isArray(data.roles) ? data.roles : [];
      return data;
    })
    .finally(() => { authState.loadingMe = null; });
  return authState.loadingMe;
}

export function isAdmin() {
  return authState.roles.includes('PLATFORM_ADMIN') || authState.roles.includes('ADMIN');
}

export function hasPerm(perm) {
  if (!perm) return true;
  if (isAdmin()) return true;
  if (authState.menus.has(perm)) return true;
  // 若拥有父级菜单权限则放行（如拥有 system.config 则可进入）
  const parts = String(perm).split('.');
  if (parts.length > 1 && authState.menus.has(parts.slice(0, -1).join('.'))) return true;
  return false;
}

export function clearSession() {
  localStorage.removeItem('vuln.token');
  authState.me = null;
  authState.menus = new Set();
  authState.roles = [];
}
