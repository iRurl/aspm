import http from './http.js';
import { downloadXlsxTemplate } from '../utils/download.js';

/** 分页查询监管漏洞（params 含 page、size、keyword、agency 等） -> { content, totalElements, ... } */
export function fetchRegulatoryVulns(params) {
  return http.get('/regulatory-vulns', { params });
}

/** 获取监管漏洞筛选项/字典选项 -> { agencies, sourceTypes, ... } */
export function fetchRegulatoryOptions() {
  return http.get('/regulatory-vulns/options');
}

/** 获取监管漏洞详情 -> 监管漏洞对象 */
export function fetchRegulatoryVuln(id) {
  return http.get(`/regulatory-vulns/${id}`);
}

/** 新建监管漏洞 -> 监管漏洞对象 */
export function createRegulatoryVuln(payload) {
  return http.post('/regulatory-vulns', payload);
}

/** 批量入库监管漏洞（参数为条目数组，包装为 { items }） -> { success, ... } */
export function createRegulatoryVulnsBatch(items) {
  return http.post('/regulatory-vulns/batch', { items });
}

/** 修改监管漏洞（PATCH 部分更新） -> 监管漏洞对象 */
export function updateRegulatoryVuln(id, payload) {
  return http.patch(`/regulatory-vulns/${id}`, payload);
}

/** 删除监管漏洞 */
export function deleteRegulatoryVuln(id) {
  return http.delete(`/regulatory-vulns/${id}`);
}

/** 触发监管漏洞与资产漏洞重新匹配 -> { added, removed, ... } */
export function matchRegulatoryVuln(id) {
  return http.post(`/regulatory-vulns/${id}/match`);
}

/** 分页查询监管漏洞命中记录 -> { content, totalElements, ... } */
export function fetchRegulatoryHits(id, page = 0, size = 20) {
  return http.get(`/regulatory-vulns/${id}/hits`, { params: { page, size } });
}

/** 手动关联命中漏洞（vulnerabilityId 为平台漏洞 ID） */
export function addRegulatoryHit(id, vulnerabilityId) {
  return http.post(`/regulatory-vulns/${id}/hits`, { vulnerabilityId });
}

/** 解除监管漏洞命中关联；第二个路径参数为 vulnerabilityId */
export function removeRegulatoryHit(id, vulnerabilityId) {
  return http.delete(`/regulatory-vulns/${id}/hits/${vulnerabilityId}`);
}

/** 查询某个平台漏洞关联的监管漏洞列表 -> 数组 */
export function fetchRegulatoryByVulnerability(vulnId) {
  return http.get(`/regulatory-vulns/by-vulnerability/${vulnId}`);
}

/** 下载监管漏洞导入模板（触发浏览器下载） */
export function downloadRegulatoryImportTemplate() {
  return downloadXlsxTemplate('/regulatory-vulns/import-template', '监管漏洞导入模板.xlsx');
}

/** 导入监管漏洞 Excel（FormData 字段 file） -> { success, ... } */
export function importRegulatoryVulns(file) {
  const formData = new FormData();
  formData.append('file', file);
  return http.post('/regulatory-vulns/import', formData);
}
