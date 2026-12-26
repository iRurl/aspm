/**
 * 根据标签背景色生成 Element Plus 标签内联样式。
 * 浅色背景自动使用深色文字（#1F2A37），深色背景使用白字；无效颜色回退为 #1B3A5F。
 * @param {string} [color='#1B3A5F'] 6 位十六进制颜色（如 #1B3A5F）
 * @returns {{ backgroundColor: string, borderColor: string, color: string }}
 */
export function getTagStyle(color = '#1B3A5F') {
  const hex = (color || '#1B3A5F').replace('#', '');
  const r = Number.parseInt(hex.slice(0, 2), 16);
  const g = Number.parseInt(hex.slice(2, 4), 16);
  const b = Number.parseInt(hex.slice(4, 6), 16);
  const valid = [r, g, b].every((n) => Number.isFinite(n));
  const textColor = (valid ? (0.299 * r + 0.587 * g + 0.114 * b) / 255 : 0) > 0.62 ? '#1F2A37' : '#FFFFFF';
  const bgColor = valid ? `#${hex.slice(0, 6)}` : '#1B3A5F';
  return {
    backgroundColor: bgColor,
    borderColor: bgColor,
    color: textColor,
  };
}
