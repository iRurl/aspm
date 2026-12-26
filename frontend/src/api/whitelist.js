import http from './http.js';
import { saveBlob } from '../utils/download.js';

/** 分页查询白名单规则（params 如 { page, size, keyword, status }） -> { content, totalElements, ... } */
export function fetchWhitelists(params) {
  return http.get('/vuln-whitelist', { params });
}

/** 获取白名单规则详情（含 attachments 数组） -> 白名单对象 */
export function fetchWhitelist(id) {
  return http.get(`/vuln-whitelist/${id}`);
}

/** 新建白名单规则 -> 创建结果对象（含 created；单条含 id，批量可能含 items） */
export function createWhitelist(payload) {
  return http.post('/vuln-whitelist', payload);
}

/** 针对某个漏洞发起加白申请 -> 白名单规则对象（含 id） */
export function createVulnWhitelist(vulnId, payload) {
  return http.post(`/vulnerabilities/${vulnId}/whitelist`, payload);
}

/** 更新白名单规则（PATCH，如 { expiresAt, reason }） -> 白名单对象 */
export function updateWhitelist(id, payload) {
  return http.patch(`/vuln-whitelist/${id}`, payload);
}

/** 撤销白名单规则 */
export function revokeWhitelist(id) {
  return http.post(`/vuln-whitelist/${id}/revoke`);
}

/** 上传白名单证明材料（FormData 字段 file） -> 附件对象 */
export function uploadWhitelistAttachment(id, file) {
  const formData = new FormData();
  formData.append('file', file);
  return http.post(`/vuln-whitelist/${id}/attachments`, formData);
}

/**
 * 下载白名单证明材料并触发浏览器保存。
 * @param {number|string} id 白名单 ID
 * @param {{ id: number|string, fileName?: string }} attachment 附件对象（取 attachment.id 拼 URL，attachment.fileName 作下载名）
 */
export async function downloadWhitelistAttachment(id, attachment) {
  const data = await http.get(`/vuln-whitelist/${id}/attachments/${attachment.id}`, {
    responseType: 'blob',
  });
  saveBlob(data, attachment.fileName || 'file');
}

/** 删除白名单证明材料 */
export function deleteWhitelistAttachment(id, attachmentId) {
  return http.delete(`/vuln-whitelist/${id}/attachments/${attachmentId}`);
}
