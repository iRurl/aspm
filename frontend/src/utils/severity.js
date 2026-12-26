// 漏洞严重级别常量与展示工具

/** 标准严重级别下拉选项（按严重程度从高到低排列） */
export const SEVERITY_OPTIONS = [
  { value: 'CRITICAL', label: '严重' },
  { value: 'HIGH', label: '高危' },
  { value: 'MEDIUM', label: '中危' },
  { value: 'LOW', label: '低危' },
];

const SEVERITY_LABELS = Object.fromEntries(SEVERITY_OPTIONS.map((item) => [item.value, item.label]));

/** 严重级别排序权重（值越大越严重，用于排序） */
export const SEVERITY_WEIGHTS = {
  CRITICAL: 4,
  HIGH: 3,
  MEDIUM: 2,
  LOW: 1,
};

/**
 * 将中英文严重级别转换为标准中文标签。
 * 兼容 CRITICAL/HIGH/MEDIUM/LOW（大小写不敏感）、超危、高、中、低等写法。
 * 空值返回 '-'，未识别的值原样返回。
 */
export function severityLabel(value) {
  if (!value) return '-';
  const upper = String(value).toUpperCase();
  if (SEVERITY_LABELS[upper]) return SEVERITY_LABELS[upper];
  if (value === '严重' || value === '超危') return '严重';
  if (value === '高危' || value === '高') return '高危';
  if (value === '中危' || value === '中') return '中危';
  if (value === '低危' || value === '低') return '低危';
  return value;
}

/**
 * 返回 Element Plus el-tag 的 type 值：
 * CRITICAL/HIGH -> 'danger'，MEDIUM -> 'warning'，其余（含 LOW） -> 'info'。
 */
export function severityTagType(value) {
  const upper = String(value || '').toUpperCase();
  if (upper === 'CRITICAL' || upper === 'HIGH') return 'danger';
  if (upper === 'MEDIUM') return 'warning';
  return 'info';
}

/**
 * 返回严重级别排序权重（CRITICAL=4，HIGH=3，MEDIUM=2，LOW=1，未知=0）。
 * 可用于列表排序：items.sort((a, b) => severityWeight(b.severity) - severityWeight(a.severity))。
 */
export function severityWeight(value) {
  const upper = String(value || '').toUpperCase();
  if (SEVERITY_WEIGHTS[upper]) return SEVERITY_WEIGHTS[upper];
  const mapped = severityLabel(value);
  const found = SEVERITY_OPTIONS.find((item) => item.label === mapped);
  return found ? SEVERITY_WEIGHTS[found.value] : 0;
}
