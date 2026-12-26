import http from './http.js';

/** 分页查询漏洞基线 -> { content, totalElements, ... }（params 支持 page、size、keyword、status、scopeType、scopeId 等） */
export function fetchBaselines(params) {
  return http.get('/vuln-baselines', { params });
}

/** 新建漏洞基线 -> 基线对象 */
export function createBaseline(payload) {
  return http.post('/vuln-baselines', payload);
}

/** 修改漏洞基线（PATCH 部分更新） -> 基线对象 */
export function updateBaseline(id, payload) {
  return http.patch(`/vuln-baselines/${id}`, payload);
}

/** 删除漏洞基线 */
export function deleteBaseline(id) {
  return http.delete(`/vuln-baselines/${id}`);
}

/** 分页查询基线明细 -> { content, totalElements, ... } */
export function fetchBaselineItems(id, page = 0, size = 20) {
  return http.get(`/vuln-baselines/${id}/items`, { params: { page, size } });
}

/** 向基线添加单个漏洞（payload 含 vulnerabilityId、planFixAt、planNote 等） */
export function addBaselineItem(id, payload) {
  return http.post(`/vuln-baselines/${id}/items`, payload);
}

/** 批量向基线添加漏洞（payload 为 { vulnerabilityIds, planFixAt?, planNote? } 等对象） */
export function addBaselineItemsBatch(id, payload) {
  return http.post(`/vuln-baselines/${id}/items/batch`, payload);
}

/** 将漏洞移出基线；第二个路径参数为漏洞 ID（vulnerabilityId） */
export function removeBaselineItem(id, vulnerabilityId) {
  return http.delete(`/vuln-baselines/${id}/items/${vulnerabilityId}`);
}
