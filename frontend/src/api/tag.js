import http from './http.js';

/** 获取漏洞标签列表；enabledOnly 为 true 时只返回启用标签 -> 标签数组 */
export function fetchVulnTags(enabledOnly = false) {
  return http.get('/vuln-tags', { params: { enabledOnly } });
}

/** 新建漏洞标签（{ name, color, catalog? } 等） -> 标签对象 */
export function createVulnTag(payload) {
  return http.post('/vuln-tags', payload);
}

/** 更新漏洞标签（可只传 { color } 或 { enabled } 部分字段） -> 标签对象 */
export function updateVulnTag(id, payload) {
  return http.put(`/vuln-tags/${id}`, payload);
}

/** 删除漏洞标签 */
export function deleteVulnTag(id) {
  return http.delete(`/vuln-tags/${id}`);
}
