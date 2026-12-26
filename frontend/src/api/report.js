import http from './http.js';
import { saveBlob, formatTimestamp } from '../utils/download.js';

/** 分页查询报告列表（超时 60 秒） -> { content, totalElements, ... } */
export function fetchReports(params) {
  return http.get('/reports', { params, timeout: 60000 });
}

/** 导出漏洞清单报告（超时 180 秒） -> { id, downloadName, itemCount, ... } */
export function exportVulnListReport(payload) {
  return http.post('/reports/vuln-list', payload, { timeout: 180000 });
}

/** 导出扫描任务报告（formats 为空时默认 ['xlsx']，超时 180 秒） -> { id, downloadName, ... } */
export function exportScanTaskReport(taskId, formats) {
  return http.post(
    `/reports/scan-tasks/${taskId}`,
    { formats: formats != null && formats.length ? formats : ['xlsx'] },
    { timeout: 180000 },
  );
}

/** 根据文件名后缀获取报告 MIME 类型 */
export function getReportMimeType(fileName) {
  switch (String(fileName).toLowerCase().split('.').pop()) {
    case 'docx':
      return 'application/vnd.openxmlformats-officedocument.wordprocessingml.document';
    case 'pdf':
      return 'application/pdf';
    case 'md':
      return 'text/markdown';
    case 'zip':
      return 'application/zip';
    default:
      return 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet';
  }
}

/**
 * 规范化报告文件名：未带 -yyyyMMdd-HHmmss(-SSS) 后缀时自动追加时间戳，缺后缀时补 .xlsx。
 */
export function normalizeReportFileName(fileName) {
  const trimmed = (fileName || '').trim() || 'report.xlsx';
  const match = trimmed.match(/^(.*)(\.(?:xlsx|docx|pdf|md|zip))$/i);
  const ext = (match?.[2] || '.xlsx').toLowerCase();
  const base = (match?.[1] || trimmed).trim() || 'report';
  return /-\d{8}-\d{6}(-\d{3})?$/.test(base) ? base + ext : `${base}-${formatTimestamp()}${ext}`;
}

/**
 * 下载报告并触发浏览器保存；返回 void。
 * @param {number|string} reportId 报告 ID
 * @param {string} [fileName] 文件名（通常传报告记录的 downloadName）
 */
export async function downloadReport(reportId, fileName) {
  const data = await http.get(`/reports/${reportId}/download`, {
    responseType: 'blob',
    timeout: 180000,
  });
  const name = normalizeReportFileName(fileName || `report-${reportId}.xlsx`);
  const blob = data instanceof Blob ? data : new Blob([data], { type: getReportMimeType(name) });
  saveBlob(blob, name);
}
