import http from './http.js';

// AI 生成类接口超时时间：120 秒
export const AI_REQUEST_TIMEOUT = 120000;

/** 获取 AI 功能开关状态 -> { enabled, ready, ... } */
export function fetchAiStatus() {
  return http.get('/ai/status');
}

/** 获取 AI 配置 -> { enabled, baseUrl, model, ... } */
export function fetchAiConfig() {
  return http.get('/ai/config');
}

/** 保存 AI 配置 -> 最新 AI 配置对象 */
export function updateAiConfig(payload) {
  return http.put('/ai/config', payload);
}

/** 测试 AI 配置连通性（超时 45 秒） -> { ok, latencyMs, message } */
export function testAiConfig(payload) {
  return http.post('/ai/config/test', payload, { timeout: 45000 });
}

/** 获取漏洞 AI 解读结果 -> 解读对象或空 */
export function fetchVulnerabilityInterpretation(vulnId) {
  return http.get(`/ai/vulnerabilities/${vulnId}/interpret`);
}

/** 生成漏洞 AI 解读（超时 120 秒） -> 解读对象 */
export function generateVulnerabilityInterpretation(vulnId) {
  return http.post(`/ai/vulnerabilities/${vulnId}/interpret`, {}, { timeout: AI_REQUEST_TIMEOUT });
}

/** 采纳 AI 修复建议 -> 后端返回的采纳结果对象 */
export function acceptAiSuggestion(suggestionId, payload) {
  return http.post(`/ai/suggestions/${suggestionId}/accept`, payload, { timeout: AI_REQUEST_TIMEOUT });
}

/**
 * AI 提取监管漏洞信息（文件和文本至少传一项；两者可同时传）
 * @param {File|null} [file] 上传文件
 * @param {string} [text] 监管原文文本（会自动 trim）
 */
export function extractRegulatoryWithAi(file, text) {
  const formData = new FormData();
  if (file) formData.append('file', file);
  if (text && text.trim()) formData.append('text', text.trim());
  return http.post('/ai/regulatory/extract', formData, { timeout: AI_REQUEST_TIMEOUT });
}

/** 获取 AI 提示词列表 -> { items, purposes, sourceTypes } */
export function fetchAiPrompts() {
  return http.get('/ai/prompts');
}

/** 新建 AI 提示词 -> 提示词对象 */
export function createAiPrompt(payload) {
  return http.post('/ai/prompts', payload);
}

/** 更新 AI 提示词；sourceTypeId 非 null/undefined 时作为查询参数传递 */
export function updateAiPrompt(purposeCode, payload, sourceTypeId) {
  return http.put(`/ai/prompts/${purposeCode}`, payload, {
    params: sourceTypeId != null ? { sourceTypeId } : undefined,
  });
}

/** 恢复默认 AI 提示词；sourceTypeId 非 null/undefined 时作为查询参数传递 */
export function resetAiPrompt(purposeCode, sourceTypeId) {
  return http.post(`/ai/prompts/${purposeCode}/reset`, undefined, {
    params: sourceTypeId != null ? { sourceTypeId } : undefined,
  });
}

/** 删除 AI 提示词（按用途编码 + 可选 sourceTypeId） */
export function deleteAiPrompt(purposeCode, sourceTypeId) {
  return http.delete(`/ai/prompts/${purposeCode}`, {
    params: sourceTypeId != null ? { sourceTypeId } : undefined,
  });
}
