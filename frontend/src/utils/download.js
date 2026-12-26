import http from '../api/http.js';

const XLSX_MIME = 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet';

/**
 * 生成带毫秒的时间戳字符串，如 20261226-153045-123。
 * @param {Date} [date=new Date()]
 * @returns {string}
 */
export function formatTimestamp(date = new Date()) {
  const pad = (n) => String(n).padStart(2, '0');
  const ms = String(date.getMilliseconds()).padStart(3, '0');
  return `${date.getFullYear()}${pad(date.getMonth() + 1)}${pad(date.getDate())}-${pad(date.getHours())}${pad(date.getMinutes())}${pad(date.getSeconds())}-${ms}`;
}

/**
 * 触发浏览器下载一个 Blob。
 * 注意：http.js 响应拦截器已直接返回 response.data，blob 请求 resolve 的就是 Blob 本身。
 * @param {Blob} blob 文件数据
 * @param {string} filename 下载文件名
 */
export function saveBlob(blob, filename) {
  const blobData = blob instanceof Blob ? blob : new Blob([blob?.data ?? blob], { type: 'application/octet-stream' });
  const url = URL.createObjectURL(blobData);
  const link = document.createElement('a');
  link.href = url;
  link.download = filename || 'download';
  document.body.appendChild(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(url);
}

/**
 * 从后端拉取 xlsx 模板并触发浏览器下载。
 * @param {string} url 以 / 开头的接口路径（不含 /api/v1）
 * @param {string} filename 下载文件名
 * @returns {Promise<void>}
 */
export async function downloadXlsxTemplate(url, filename) {
  const data = await http.get(url, { responseType: 'blob' });
  const blob = data instanceof Blob ? data : new Blob([data], { type: XLSX_MIME });
  saveBlob(blob, filename);
}
