import http from './http.js';
import { downloadXlsxTemplate } from '../utils/download.js';

// 标签 CRUD 也从 api/tag.js 提供，这里一并转出便于漏洞页面统一引用
export { fetchVulnTags, createVulnTag, updateVulnTag, deleteVulnTag } from './tag.js';

/** 获取漏洞字段目录（sourceType 非空时按来源过滤） -> 字段数组 */
export function fetchVulnFields(sourceType) {
  return http.get('/vuln-fields', { params: sourceType ? { sourceType } : undefined });
}

/** 分页查询漏洞列表 -> { content, totalElements, ... } */
export function fetchVulnerabilities(params = {}) {
  return http.get('/vulnerabilities', { params });
}

/**
 * 获取漏洞详情 -> 漏洞详情对象
 * @param {number|string} id 漏洞 ID
 * @param {{ enrich?: boolean }} [options] 传 { enrich: false } 时请求参数带 enrich=false
 */
export function fetchVulnerability(id, options = {}) {
  return http.get(`/vulnerabilities/${id}`, {
    params: options.enrich === false ? { enrich: false } : undefined,
  });
}

/** 分页查询漏洞操作日志（params 如 { page, size }） -> { content, totalElements, ... } */
export function fetchVulnerabilityOpLogs(id, params = {}) {
  return http.get(`/vulnerabilities/${id}/op-logs`, { params });
}

/** 获取漏洞处置历史 -> 数组 */
export function fetchVulnerabilityDispositionHistory(id) {
  return http.get(`/vulnerabilities/${id}/disposition-history`);
}

/** 获取漏洞工作流进度 -> { workflowName, ... } 等进度对象（未配置时可能为 null） */
export function fetchVulnerabilityWorkflowProgress(id) {
  return http.get(`/vulnerabilities/${id}/workflow-progress`);
}

/** 手工录入漏洞 -> 漏洞对象（含 id） */
export function createVulnerability(payload) {
  return http.post('/vulnerabilities', payload);
}

/** 编辑漏洞 -> 漏洞对象 */
export function updateVulnerability(id, payload) {
  return http.put(`/vulnerabilities/${id}`, payload);
}

/**
 * 更新单个漏洞处置状态（PATCH）
 * @param {number|string} id 漏洞 ID
 * @param {string|{ dispositionStatus: string, [key: string]: any }} disposition 直接传状态字符串，或传含 dispositionStatus/forceClose 等字段的对象
 */
export function updateVulnerabilityDisposition(id, disposition) {
  const body = typeof disposition === 'string' ? { dispositionStatus: disposition } : disposition;
  return http.patch(`/vulnerabilities/${id}/disposition`, body);
}

/** 删除漏洞 */
export function deleteVulnerability(id) {
  return http.delete(`/vulnerabilities/${id}`);
}

/** 批量修改处置状态（ids 数组 + dispositionStatus 字符串） -> { updated, ... } */
export function batchUpdateDisposition(ids, dispositionStatus) {
  return http.post('/vulnerabilities/batch-disposition', {
    ids,
    dispositionStatus,
  });
}

/** 批量发起处置工单预览 -> { suggestedTitle, eligibleCount, ... } */
export function previewBatchLaunchWorkOrders(payload) {
  return http.post('/work-orders/batch-launch/preview', payload);
}

/** 执行批量发起处置工单 -> { ticketNo, successCount, ... } */
export function launchBatchWorkOrders(payload) {
  return http.post('/work-orders/batch-launch', payload);
}

/** 下载漏洞导入模板（触发浏览器下载） */
export function downloadVulnImportTemplate() {
  return downloadXlsxTemplate('/vulnerabilities/import-template', '漏洞导入模板.xlsx');
}

/** 导入漏洞 Excel（FormData 字段 file） -> { success, ... } */
export function importVulnerabilities(file) {
  const formData = new FormData();
  formData.append('file', file);
  return http.post('/vulnerabilities/import', formData);
}

// ---------- VPT（漏洞优先级评分）配置 ----------
/** 手动触发 VPT 重算（payload 如 { scope: 'VULN'|'TASK', id } 等） -> { runId, ... } */
export function recalculateVpt(payload) {
  return http.post('/vpt/recalculate', payload);
}

/** 上传 EPSS 数据文件更新评分（超时 180 秒） -> { message?, updated, ... } */
export function importEpssFeed(file) {
  const formData = new FormData();
  formData.append('file', file);
  return http.post('/vpt/feeds/epss', formData, { timeout: 180000 });
}

/** 上传 CISA KEV 数据文件（超时 180 秒） -> { message?, updated, ... } */
export function importKevFeed(file) {
  const formData = new FormData();
  formData.append('file', file);
  return http.post('/vpt/feeds/kev', formData, { timeout: 180000 });
}

/** 通过 URL 拉取并更新 EPSS 数据（超时 180 秒） -> { message, updated } */
export function importEpssFromUrl(url) {
  return http.post('/vpt/feeds/epss/url', { url }, { timeout: 180000 });
}

/** 通过 URL 拉取并导入 KEV 数据（超时 180 秒） -> { message, updated } */
export function importKevFromUrl(url) {
  return http.post('/vpt/feeds/kev/url', { url }, { timeout: 180000 });
}
