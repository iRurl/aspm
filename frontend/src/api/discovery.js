import http from './http.js';

// ---------- 扫描任务 ----------
/** 分页查询扫描任务（params 含 page、size、keyword、status 等） -> { content, totalElements, ... } */
export function fetchScanTasks(params) {
  return http.get('/scan-tasks', { params });
}

/** 获取单个扫描任务 -> 扫描任务对象 */
export function fetchScanTask(id) {
  return http.get(`/scan-tasks/${id}`);
}

/** 保存扫描任务草稿（新建暂存） -> 任务对象（含 id） */
export function createScanTaskDraft(payload) {
  return http.post('/scan-tasks/draft', payload);
}

/** 更新扫描任务 -> 任务对象 */
export function updateScanTask(id, payload) {
  return http.put(`/scan-tasks/${id}`, payload);
}

/** 重新执行扫描任务；payload 为空时发送 {} */
export function rerunScanTask(id, payload) {
  return http.post(`/scan-tasks/${id}/rerun`, payload || {});
}

/** 从工具平台拉取该任务扫描结果 -> { inserted, updated, ... } */
export function syncPullScanTask(id) {
  return http.post(`/scan-tasks/${id}/sync-pull`);
}

/** 获取扫描任务详情（含 task、syncJobs 等） -> 详情对象 */
export function fetchScanTaskDetail(id) {
  return http.get(`/scan-tasks/${id}/detail`);
}

/** 批量删除扫描任务（参数为任务 ID 数组，包装为 { ids }） -> { deleted } */
export function batchDeleteScanTasks(ids) {
  return http.post('/scan-tasks/batch-delete', { ids });
}

/** 对比两次扫描任务结果 -> 对比结果对象 */
export function compareScanTasks(base, target, view = 'both', options = {}) {
  return http.get('/scan-tasks/compare', {
    params: {
      base,
      target,
      view,
      baseJob: options.baseJob,
      targetJob: options.targetJob,
    },
  });
}

// ---------- 工具类型与工具实例 ----------
/** 获取工具类型列表 -> 数组 */
export function fetchToolTypes() {
  return http.get('/tool-types');
}

/** 获取工具实例列表 -> 数组 */
export function fetchToolInstances() {
  return http.get('/tool-instances');
}

/** 新建工具实例 -> 实例对象 */
export function createToolInstance(payload) {
  return http.post('/tool-instances', payload);
}

/** 更新工具实例 -> 实例对象 */
export function updateToolInstance(id, payload) {
  return http.put(`/tool-instances/${id}`, payload);
}

/** 删除/停用工具实例（接口方法为 DELETE） */
export function deleteToolInstance(id) {
  return http.delete(`/tool-instances/${id}`);
}

/** 测试工具实例连接 -> { demo?, message, ... } */
export function testToolInstanceConnection(id) {
  return http.post(`/tool-instances/${id}/test-connection`);
}

/** 测试代码仓库连通性（payload 如 { toolInstanceCode, taskConfig }） -> { message, ... } */
export function testRepoSync(payload) {
  return http.post('/sync/test-repo', payload);
}

/** 获取工具实例的能力配置 -> 数组 */
export function fetchToolInstanceCapabilities(id) {
  return http.get(`/tool-instances/${id}/capabilities`);
}

/** 获取工具类型的默认能力配置 -> 数组 */
export function fetchToolTypeCapabilities(toolTypeId) {
  return http.get(`/tool-types/${toolTypeId}/capabilities`);
}

// ---------- Sonar Scanner 集成 ----------
/** 获取内置 Sonar Scanner 元信息 -> { version, notes, originalFileName, ... } 或空对象/null */
export function fetchSonarScannerInfo() {
  return http.get('/integration/sonar-scanner');
}

/**
 * 上传 Sonar Scanner 安装包（超时 600 秒）
 * @param {File} file 安装包文件
 * @param {{ version?: string, notes?: string }} [meta] 非空时附加 version、notes 表单字段
 */
export function uploadSonarScanner(file, meta) {
  const formData = new FormData();
  formData.append('file', file);
  if (meta != null && meta.version) formData.append('version', meta.version);
  if (meta != null && meta.notes) formData.append('notes', meta.notes);
  return http.post('/integration/sonar-scanner', formData, { timeout: 600000 });
}

/** 更新 Sonar Scanner 版本/备注元信息（{ version, notes }） */
export function updateSonarScannerMeta(payload) {
  return http.put('/integration/sonar-scanner/meta', payload);
}

/** 删除平台内置 Scanner 客户端 */
export function deleteSonarScanner() {
  return http.delete('/integration/sonar-scanner');
}

/**
 * 获取 Sonar Scanner 安装包 Blob（超时 600 秒）。
 * 注意：本函数不自动触发浏览器下载，resolve 为 Blob，调用方可自行 URL.createObjectURL(blob) 保存。
 */
export function downloadSonarScanner() {
  return http.get('/integration/sonar-scanner/download', {
    responseType: 'blob',
    timeout: 600000,
  });
}

// ---------- 数据清洗规则集 ----------
/** 获取清洗规则集列表 -> 数组 */
export function fetchCleansingProfiles() {
  return http.get('/cleansing-profiles');
}

/** 获取单个清洗规则集详情 -> 规则集对象 */
export function fetchCleansingProfile(id) {
  return http.get(`/cleansing-profiles/${id}`);
}

/** 获取清洗规则集元数据（目标字段、转换器、来源提示等） -> { targetFields, transforms, sourceHints, ... } */
export function fetchCleansingProfileMeta() {
  return http.get('/cleansing-profiles/meta');
}

/** 新建清洗规则集 -> 规则集对象 */
export function createCleansingProfile(payload) {
  return http.post('/cleansing-profiles', payload);
}

/** 更新清洗规则集 -> 规则集对象 */
export function updateCleansingProfile(id, payload) {
  return http.put(`/cleansing-profiles/${id}`, payload);
}

/** 删除清洗规则集 */
export function deleteCleansingProfile(id) {
  return http.delete(`/cleansing-profiles/${id}`);
}

// ---------- 同步拉取与 BOM 导入 ----------
/** 预览工具同步数据（limit 默认 10） -> { samples, previewCount, totalPulled, ... } */
export function previewSync(payload, limit = 10) {
  return http.post('/sync/preview', payload, { params: { limit } });
}

/** 执行同步拉取 -> { asyncAccepted, ... } */
export function pullSync(payload) {
  return http.post('/sync/pull', payload);
}

/**
 * 导入 Dependency-Track BOM 文件（超时 180 秒）。
 * options.toolInstanceCode 必填；可选 taskName、defaultProjectAssetId、defaultAppSystemId、
 * defaultAppSubsystemId、defaultAppSystemVersionId、defaultAppSubsystemVersionId、scanTaskId。
 */
export function uploadDependencyTrackBom(file, options = {}) {
  const formData = new FormData();
  formData.append('file', file);
  formData.append('toolInstanceCode', options.toolInstanceCode);
  if (options.taskName) formData.append('taskName', options.taskName);
  if (options.defaultProjectAssetId != null) {
    formData.append('defaultProjectAssetId', String(options.defaultProjectAssetId));
  }
  if (options.defaultAppSystemId != null) {
    formData.append('defaultAppSystemId', String(options.defaultAppSystemId));
  }
  if (options.defaultAppSubsystemId != null) {
    formData.append('defaultAppSubsystemId', String(options.defaultAppSubsystemId));
  }
  if (options.defaultAppSystemVersionId != null) {
    formData.append('defaultAppSystemVersionId', String(options.defaultAppSystemVersionId));
  }
  if (options.defaultAppSubsystemVersionId != null) {
    formData.append('defaultAppSubsystemVersionId', String(options.defaultAppSubsystemVersionId));
  }
  if (options.scanTaskId != null) {
    formData.append('scanTaskId', String(options.scanTaskId));
  }
  return http.post('/sync/dependency-track/bom', formData, { timeout: 180000 });
}
