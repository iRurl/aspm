import http from './http.js';

/** 分页查询漏洞专项 -> { content, totalElements, ... } */
export function fetchCampaigns(page = 0, size = 20) {
  return http.get('/vuln-campaigns', { params: { page, size } });
}

/** 获取专项汇总统计 -> 统计对象 */
export function fetchCampaignSummary() {
  return http.get('/vuln-campaigns/summary');
}

/** 预览专项匹配范围 -> { regWithoutHits, ... } 等预览统计对象 */
export function previewCampaign(payload) {
  return http.post('/vuln-campaigns/preview', payload);
}

/** 创建漏洞专项 -> { total, createdWorkOrders, ... } */
export function createCampaign(payload) {
  return http.post('/vuln-campaigns', payload);
}

/** 获取专项详情（含 items 明细数组） -> 专项详情对象 */
export function fetchCampaign(id) {
  return http.get(`/vuln-campaigns/${id}`);
}

/** 关闭/结束专项 */
export function closeCampaign(id) {
  return http.post(`/vuln-campaigns/${id}/close`);
}

/** 向专项添加漏洞（参数为漏洞 ID 数组，请求体包装为 { vulnerabilityIds }） -> { added, ... } */
export function addCampaignItems(id, vulnerabilityIds) {
  return http.post(`/vuln-campaigns/${id}/items`, { vulnerabilityIds });
}

/** 从专项移出漏洞 -> 返回最新专项详情对象（含 items） */
export function removeCampaignItem(id, vulnerabilityId) {
  return http.delete(`/vuln-campaigns/${id}/items/${vulnerabilityId}`);
}
