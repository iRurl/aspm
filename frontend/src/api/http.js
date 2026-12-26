import axios from 'axios';
import { ElMessage } from 'element-plus';

const http = axios.create({
  baseURL: '/api/v1',
  timeout: 120000
});

http.interceptors.request.use((config) => {
  const token = localStorage.getItem('vuln.token');
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
});

http.interceptors.response.use(
  (response) => response.data,
  (error) => {
    const status = error.response?.status;
    const data = error.response?.data;
    const msg = (data && (data.message || data.error || data.detail)) || error.message || '请求失败';
    if (status === 401 && !String(error.config?.url || '').includes('/auth/login')) {
      localStorage.removeItem('vuln.token');
      if (!location.pathname.startsWith('/login')) location.href = '/login';
    } else if (!error.config?.silent) {
      // 调用方可用 catch 自行处理；此处不全局弹窗避免重复提示
    }
    const err = new Error(typeof msg === 'string' ? msg : JSON.stringify(msg));
    err.status = status;
    err.data = data;
    return Promise.reject(err);
  }
);

export { ElMessage };
export default http;
