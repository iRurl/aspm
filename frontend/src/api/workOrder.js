import http from './http.js';
import { saveBlob, formatTimestamp } from '../utils/download.js';

/** 分页查询工单待办（params 如 { view, page, size }） -> { content, totalElements, ... } */
export function fetchWorkOrderTodos(params = {}) {
  return http.get('/work-orders/todos', { params });
}

/** 获取工单详情 -> 工单详情对象（含 items、attachments 等） */
export function fetchWorkOrder(id) {
  return http.get(`/work-orders/${id}`);
}

/** 查询漏洞关联的工单 -> 工单对象或 null */
export function fetchVulnerabilityWorkOrder(vulnId) {
  return http.get(`/vulnerabilities/${vulnId}/work-order`);
}

/** 工单阶段流转（payload 如 { toStage, remark, itemOutcomes }） -> 最新工单对象 */
export function transitionWorkOrder(id, payload) {
  return http.post(`/work-orders/${id}/transition`, payload);
}

/** 保存工单条目处置结果（payload 如 { items, remark }） -> 最新工单对象 */
export function saveWorkOrderItemOutcomes(id, payload) {
  return http.put(`/work-orders/${id}/item-outcomes`, payload);
}

/** 改派工单（payload 如 { assigneeId, remark }） -> 最新工单对象 */
export function reassignWorkOrder(id, payload) {
  return http.post(`/work-orders/${id}/reassign`, payload);
}

/** 挂起工单（payload 含 remark、resumePlan、resumeDueOn 等） -> 最新工单对象 */
export function suspendWorkOrder(id, payload) {
  return http.post(`/work-orders/${id}/suspend`, payload);
}

/** 恢复挂起的工单（请求体为 {}） -> 最新工单对象 */
export function resumeWorkOrder(id) {
  return http.post(`/work-orders/${id}/resume`, {});
}

/** 工单会签（payload 如 { remark, userIds, toStage }） -> 最新工单对象 */
export function countersignWorkOrder(id, payload) {
  return http.post(`/work-orders/${id}/countersign`, payload);
}

/** 审批通过工单（payload 为空时发送 {}） -> 最新工单对象 */
export function approveWorkOrder(id, payload) {
  return http.post(`/work-orders/${id}/approve`, payload || {});
}

/** 审批驳回工单（payload 为空时发送 {}） -> 最新工单对象 */
export function rejectWorkOrder(id, payload) {
  return http.post(`/work-orders/${id}/reject`, payload || {});
}

/**
 * 下载工单漏洞整改清单 Excel 并触发浏览器保存。
 * 文件名：漏洞整改清单-${ticketNo || id}-${时间戳}.xlsx
 */
export async function downloadRemediationChecklist(id, ticketNo) {
  const data = await http.get(`/work-orders/${id}/remediation-checklist.xlsx`, {
    responseType: 'blob',
  });
  const name = ticketNo
    ? `漏洞整改清单-${ticketNo}-${formatTimestamp()}.xlsx`
    : `漏洞整改清单-${id}-${formatTimestamp()}.xlsx`;
  saveBlob(data, name);
}

/** 上传工单附件（FormData 字段 file） -> 附件对象 */
export function uploadWorkOrderAttachment(id, file) {
  const formData = new FormData();
  formData.append('file', file);
  return http.post(`/work-orders/${id}/attachments`, formData);
}

/** 下载工单附件并触发浏览器保存（fileName 为保存的文件名，一般传附件的 fileName） */
export async function downloadWorkOrderAttachment(id, attachmentId, fileName) {
  const data = await http.get(`/work-orders/${id}/attachments/${attachmentId}`, {
    responseType: 'blob',
  });
  saveBlob(data, fileName);
}

/** 删除工单附件 */
export function deleteWorkOrderAttachment(id, attachmentId) {
  return http.delete(`/work-orders/${id}/attachments/${attachmentId}`);
}
