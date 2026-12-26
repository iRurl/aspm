<script setup>
import { ref, reactive, computed, onMounted, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ElMessage, ElMessageBox } from 'element-plus';
import http from '@/api/http';
import {
  fetchToolInstances,
  fetchScanTasks,
  fetchScanTaskDetail,
  testRepoSync,
  createScanTaskDraft,
  updateScanTask,
  rerunScanTask,
  syncPullScanTask,
  batchDeleteScanTasks,
} from '@/api/discovery';
import {
  fetchProjects,
  fetchAppSystems,
  fetchAppSubsystems,
  fetchAppSubsystemVersions,
} from '@/api/asset';
import { recalculateVpt } from '@/api/vuln';
import { createBaseline, addBaselineItemsBatch, fetchBaselines } from '@/api/baseline';
import { exportScanTaskReport, downloadReport } from '@/api/report';
import ExportFormatField from '@/components/ExportFormatField.vue';
import {
  matchesProjectDataScope,
  matchesAppSystemDataScope,
  matchesAppSubsystemDataScope,
} from '@/utils/dataScope';
import { SEVERITY_OPTIONS, severityLabel } from '@/utils/severity';
import { authState, hasPerm } from '@/stores/auth';

const route = useRoute();
const router = useRouter();

/** 是否具备任一给定权限 */
function canAny(...perms) {
  return perms.some((p) => hasPerm(p));
}

// ---------- 列表与筛选状态 ----------
const rows = ref([]);
const toolInstances = ref([]);
const users = ref([]);
const projects = ref([]);
const appSystems = ref([]);
const appSubsystems = ref([]);

const loading = ref(false);
const total = ref(0);
const page = ref(0); // 后端分页从 0 开始
const size = ref(20);
const selectedIds = ref([]);
const filterExpanded = ref(false);

const filters = reactive({
  keyword: '',
  status: '',
  toolInstanceId: '',
  createdBy: undefined,
  createdRange: null,
  projectAssetId: undefined,
  appSystemId: undefined,
  appSubsystemId: undefined,
  gateResult: '',
  gateFrom: '',
  gateTo: '',
  postureScope: false,
});

// ---------- 编辑任务弹窗状态 ----------
const editDialogVisible = ref(false);
const editSaving = ref(false);
const editTaskId = ref(null);
const editStatus = ref('');
const editTestingRepo = ref(false);
const versionOptions = ref([]);
const versionsLoading = ref(false);

const editForm = reactive({
  name: '',
  toolInstanceId: '',
  projectAssetId: undefined,
  appSystemId: undefined,
  appSubsystemId: undefined,
  appSubsystemVersionId: undefined,
  repoType: 'GIT',
  repoUrl: '',
  repoBranch: '',
  repoUsername: '',
  repoPassword: '',
});

/** 当前编辑任务所选工具是否为 Dependency-Track（该工具不使用仓库地址） */
const isEditDt = computed(() => {
  const tool = toolInstances.value.find((t) => t.code === editForm.toolInstanceId);
  return tool?.adapterCode === 'dependency-track';
});

// ---------- 详情抽屉状态 ----------
const detailDrawerVisible = ref(false);
const detailLoading = ref(false);
const detail = ref(null);
const activeDetailTab = ref('pending');
const detailPage = ref(1); // 详情各 Tab 前端分页从 1 开始
const detailSize = ref(10);
const detailFilterInput = reactive({
  keyword: '',
  severity: '',
  disposition: '',
  ingestResult: '',
});
const appliedDetailFilter = reactive({
  keyword: '',
  severity: '',
  disposition: '',
  ingestResult: '',
});

const pullingId = ref(null);
const rerunningId = ref(null);
const vptLoading = ref(false);

// ---------- 安全基线弹窗状态 ----------
const baselineDialogVisible = ref(false);
const baselineSaving = ref(false);
const baselineMode = ref('existing'); // existing 加入已有基线 / create 新建基线并加入
const baselineOptions = ref([]);
const baselineForm = reactive({
  baselineId: undefined,
  name: '',
  planFixAt: undefined,
  planNote: '',
  scopeType: 'APP_SYSTEM',
  scopeId: undefined,
  parentSystemId: undefined,
});

// ---------- 导出与异常弹窗状态 ----------
const exportDialogVisible = ref(false);
const exporting = ref(false);
const exportFormats = ref(['xlsx']);
const exportTaskIds = ref([]);
const exportingTaskId = ref(null);

const errorDialogVisible = ref(false);
const errorTask = ref(null);

// ---------- 数据范围与级联下拉选项 ----------
const dataScope = computed(() => authState.me?.dataScope);
const scopedProjects = computed(() =>
  projects.value.filter((p) => matchesProjectDataScope(dataScope.value, p, appSystems.value)),
);
const scopedAppSystems = computed(() =>
  appSystems.value.filter((s) => matchesAppSystemDataScope(dataScope.value, s)),
);
const scopedSubsystems = computed(() => {
  const sysMap = new Map(appSystems.value.map((s) => [s.id, s]));
  return appSubsystems.value.filter((sub) =>
    matchesAppSubsystemDataScope(dataScope.value, sub, sysMap.get(sub.appSystemId)),
  );
});

/** 按项目 appSystemIds 进一步收窄系统下拉 */
function narrowSystemsByProject(appSystemIds, projectId) {
  if (!projectId) return appSystemIds;
  const proj = projects.value.find((p) => p.id === projectId);
  if (!proj?.appSystemIds?.length) return appSystemIds;
  const set = new Set(proj.appSystemIds);
  return appSystemIds.filter((s) => set.has(s.id));
}

// 筛选区下拉
const filterProjects = scopedProjects;
const filterAppSystems = computed(() =>
  narrowSystemsByProject(scopedAppSystems.value, filters.projectAssetId),
);
const filterSubsystems = computed(() =>
  filters.appSystemId
    ? scopedSubsystems.value.filter((s) => s.appSystemId === filters.appSystemId)
    : scopedSubsystems.value,
);

// 编辑弹窗下拉
const editAppSystems = computed(() =>
  narrowSystemsByProject(scopedAppSystems.value, editForm.projectAssetId),
);
const editSubsystems = computed(() =>
  editForm.appSystemId
    ? scopedSubsystems.value.filter((s) => s.appSystemId === editForm.appSystemId)
    : scopedSubsystems.value,
);

// 加入基线弹窗下拉
const baselineSubsystems = computed(() =>
  baselineForm.parentSystemId
    ? scopedSubsystems.value.filter((s) => s.appSystemId === baselineForm.parentSystemId)
    : scopedSubsystems.value,
);

// ---------- 详情数据派生 ----------
/** 本次扫描发现中已入库的漏洞 ID 去重集合 */
const detailVulnIds = computed(() => {
  const set = new Set();
  for (const f of detail.value?.findings || []) {
    if (f.vulnerabilityId != null) set.add(f.vulnerabilityId);
  }
  return [...set];
});

const hasTaskScope = computed(() => {
  const t = detail.value?.task;
  return !!(t?.appSubsystemId || t?.appSystemId);
});

const taskScopeLabel = computed(() => {
  const t = detail.value?.task;
  if (!t) return '-';
  if (t.appSubsystemId) return `系统模块 · ${t.appSubsystemName || '#' + t.appSubsystemId}`;
  if (t.appSystemId) return `应用系统 · ${t.appSystemName || '#' + t.appSystemId}`;
  return '-';
});

/** 关键字匹配（ID、标题、第三方编号、位置、监管编号） */
function matchKeyword(item, keyword) {
  if (!keyword) return true;
  const kw = keyword.trim().toLowerCase();
  if (!kw) return true;
  const idVal = item.id ?? item.vulnerabilityId;
  return (
    (idVal != null && String(idVal).includes(kw)) ||
    (item.title || '').toLowerCase().includes(kw) ||
    (item.vendorVulnId || '').toLowerCase().includes(kw) ||
    (item.location || '').toLowerCase().includes(kw) ||
    (item.regulatoryNos || '').toLowerCase().includes(kw)
  );
}

function matchUpper(val, target) {
  return target ? (val || '').toUpperCase() === target.toUpperCase() : true;
}

/** 跟踪/命中类列表过滤（不含入库结果筛选） */
function filterTrackList(list) {
  const f = appliedDetailFilter;
  return (list || []).filter(
    (item) =>
      matchKeyword(item, f.keyword) &&
      matchUpper(item.severityLevel, f.severity) &&
      matchUpper(item.dispositionStatus, f.disposition),
  );
}

/** 发现类列表过滤（额外支持入库结果筛选） */
function filterFindingList(list) {
  const f = appliedDetailFilter;
  return (list || []).filter(
    (item) =>
      matchKeyword({ ...item, id: item.vulnerabilityId }, f.keyword) &&
      matchUpper(item.severityLevel, f.severity) &&
      matchUpper(item.dispositionStatus, f.disposition) &&
      (!f.ingestResult || (item.ingestResult || '').toUpperCase() === f.ingestResult.toUpperCase()),
  );
}

function paginate(list) {
  const start = (detailPage.value - 1) * detailSize.value;
  return list.slice(start, start + detailSize.value);
}

const filteredPending = computed(() => filterTrackList(detail.value?.pendingTrack));
const filteredBaselineHits = computed(() => filterTrackList(detail.value?.baselineHits));
const filteredWhitelistHits = computed(() => filterTrackList(detail.value?.whitelistHits));
const filteredRegulatoryHits = computed(() => filterTrackList(detail.value?.regulatoryHits));
const filteredFindings = computed(() => filterFindingList(detail.value?.findings));
const filteredAllFindings = computed(() => filterFindingList(detail.value?.allFindings));

const pagePending = computed(() => paginate(filteredPending.value));
const pageBaselineHits = computed(() => paginate(filteredBaselineHits.value));
const pageWhitelistHits = computed(() => paginate(filteredWhitelistHits.value));
const pageRegulatoryHits = computed(() => paginate(filteredRegulatoryHits.value));
const pageFindings = computed(() => paginate(filteredFindings.value));
const pageAllFindings = computed(() => paginate(filteredAllFindings.value));

function applyDetailFilter() {
  Object.assign(appliedDetailFilter, detailFilterInput);
  detailPage.value = 1;
}

function resetDetailFilter() {
  Object.assign(detailFilterInput, {
    keyword: '',
    severity: '',
    disposition: '',
    ingestResult: '',
  });
  applyDetailFilter();
}

function onDetailTabChange() {
  detailPage.value = 1;
}

// ---------- 状态与标签格式化 ----------
function formatTime(value) {
  if (!value) return '—';
  const d = value instanceof Date ? value : new Date(value);
  if (Number.isNaN(d.getTime())) return String(value);
  const pad = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`;
}

function formatTimeMs(value) {
  if (!value) return '—';
  const d = value instanceof Date ? value : new Date(value);
  if (Number.isNaN(d.getTime())) return String(value);
  return `${formatTime(d)}.${String(d.getMilliseconds()).padStart(3, '0')}`;
}

function formatDuration(start, end) {
  if (!start || !end) return '—';
  const s = new Date(start).getTime();
  const e = new Date(end).getTime();
  if (Number.isNaN(s) || Number.isNaN(e)) return '—';
  const diff = Math.max(0, e - s);
  if (diff < 1000) return `${diff}ms`;
  if (diff < 60000) return `${(diff / 1000).toFixed(1)}s`;
  const totalSec = Math.round(diff / 1000);
  return `${Math.floor(totalSec / 60)}m${String(totalSec % 60).padStart(2, '0')}s`;
}

function statusLabel(status) {
  const s = (status || '').toUpperCase();
  if (s === 'DRAFT') return '暂存';
  if (['PENDING', 'QUEUED', 'WAITING', 'CREATED'].includes(s)) return '待开始';
  if (['RUNNING', 'IN_PROGRESS', 'PROCESSING'].includes(s)) return '进行中';
  if (['COMPLETED', 'SUCCESS', 'DONE'].includes(s)) return '已完成';
  if (['FAILED', 'ERROR', 'EXCEPTION'].includes(s)) return '异常';
  return status || '-';
}

function statusTagType(status) {
  const label = statusLabel(status);
  if (label === '暂存' || label === '待开始') return 'info';
  if (label === '进行中') return 'warning';
  if (label === '已完成') return 'success';
  if (label === '异常') return 'danger';
  return 'info';
}

function isErrorStatus(status) {
  return statusLabel(status) === '异常';
}

function isRunningStatus(status) {
  return statusLabel(status) === '进行中';
}

function isDraftStatus(status) {
  return (status || '').toUpperCase() === 'DRAFT';
}

/** 是否可重新扫描（非进行中且有工具实例与仓库地址） */
function canRerun(row) {
  if (isRunningStatus(row.status)) return false;
  return !!(
    row.toolInstanceId &&
    String(row.toolInstanceId).trim() &&
    row.repoUrl &&
    String(row.repoUrl).trim()
  );
}

/** 是否可重新拉取同步 */
function canPullSync(row) {
  if (isRunningStatus(row.status) || isDraftStatus(row.status) || !row.toolInstanceId) return false;
  const tool = toolInstances.value.find((t) => t.code === row.toolInstanceId);
  if (tool?.adapterCode === 'dependency-track') return !!row.appSubsystemId;
  return !!(row.sonarProjectKey && String(row.sonarProjectKey).trim());
}

function dispositionLabel(val) {
  const map = {
    PENDING: '未处置',
    IN_PROGRESS: '处置中',
    CLOSED: '已关闭',
    FALSE_POSITIVE: '误报',
    ACCEPTED: '已接受',
  };
  return map[(val || '').toUpperCase()] || val || '-';
}

function ingestResultLabel(val) {
  const map = {
    INSERTED: '新增',
    UPDATED: '更新',
    SKIPPED_EXISTING: '跳过已有',
    REJECTED: '拒绝',
  };
  return map[(val || '').toUpperCase()] || val || '-';
}

/** 组装门禁不通过原因文案 */
function gateReasonText(task) {
  const reason = (task.gateReason || '').trim();
  if (reason.includes('策略「')) return reason;
  const names = (
    task.gatePolicyNames?.length
      ? task.gatePolicyNames
      : task.gatePolicyName
        ? [task.gatePolicyName]
        : []
  )
    .map((n) => n.trim())
    .filter(Boolean);
  if (names.length && reason) {
    const missing = names.filter((n) => !reason.includes(n));
    if (missing.length) return missing.map((n) => `策略「${n}」`).join('、') + '：' + reason;
  }
  if (names.length && !reason) return `命中策略「${names.join('、')}」`;
  return reason;
}

// ---------- 列表查询与资产选项 ----------
async function loadTasks() {
  loading.value = true;
  try {
    const res = await fetchScanTasks({
      page: page.value,
      size: size.value,
      keyword: filters.keyword || undefined,
      status: filters.status || undefined,
      toolInstanceId: filters.toolInstanceId || undefined,
      createdBy: filters.createdBy,
      projectAssetId: filters.projectAssetId,
      appSystemId: filters.appSystemId,
      appSubsystemId: filters.appSubsystemId,
      createdFrom: filters.createdRange?.[0],
      createdTo: filters.createdRange?.[1],
      gateResult: filters.gateResult || undefined,
      gateFrom: filters.gateFrom || undefined,
      gateTo: filters.gateTo || undefined,
      postureScope: filters.postureScope || undefined,
    });
    rows.value = res.content || [];
    total.value = res.totalElements || 0;
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    loading.value = false;
  }
}

function searchTasks() {
  page.value = 0;
  loadTasks();
}

function resetFilters() {
  Object.assign(filters, {
    keyword: '',
    status: '',
    toolInstanceId: '',
    createdBy: undefined,
    createdRange: null,
    projectAssetId: undefined,
    appSystemId: undefined,
    appSubsystemId: undefined,
    gateResult: '',
    gateFrom: '',
    gateTo: '',
    postureScope: false,
  });
  if (route.query.gateResult) router.replace({ path: route.path });
  searchTasks();
}

function onFilterProjectChange() {
  filters.appSystemId = undefined;
  filters.appSubsystemId = undefined;
}

function onFilterSystemChange() {
  filters.appSubsystemId = undefined;
}

function onPageChange(p) {
  page.value = Math.max(p - 1, 0);
  loadTasks();
}

function onSizeChange(s) {
  size.value = s;
  page.value = 0;
  loadTasks();
}

function onSelectionChange(selection) {
  selectedIds.value = selection.map((item) => item.id);
}

// ---------- 任务操作：重跑、拉取、删除、计算优先级 ----------
async function handleRerun(row) {
  if (!canRerun(row)) {
    ElMessage.warning('无法重新扫描');
    return;
  }
  rerunningId.value = row.id;
  try {
    await rerunScanTask(row.id);
    ElMessage.success('已提交重新扫描');
    await loadTasks();
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    rerunningId.value = null;
  }
}

async function handlePullSync(row) {
  if (!canPullSync(row)) {
    ElMessage.warning('无法拉取同步');
    return;
  }
  pullingId.value = row.id;
  try {
    const res = await syncPullScanTask(row.id);
    ElMessage.success(`拉取完成：新增 ${res.inserted ?? 0}，更新 ${res.updated ?? 0}`);
    await loadTasks();
    if (detailDrawerVisible.value && detail.value?.task?.id === row.id) {
      await refreshDetail();
    }
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    pullingId.value = null;
  }
}

async function handleBatchDelete() {
  if (!selectedIds.value.length) return;
  try {
    await ElMessageBox.confirm(`批量删除已选 ${selectedIds.value.length} 条任务？`, '确认删除', {
      type: 'warning',
    });
  } catch {
    return;
  }
  try {
    const res = await batchDeleteScanTasks(selectedIds.value);
    ElMessage.success(`已删除 ${res.deleted} 条`);
    selectedIds.value = [];
    await loadTasks();
  } catch (err) {
    ElMessage.error(err.message);
  }
}

async function handleRecalcVpt() {
  if (!detail.value?.task?.id) return;
  vptLoading.value = true;
  try {
    const res = await recalculateVpt({ scope: 'TASK', id: detail.value.task.id });
    ElMessage.success(`已提交计算 #${res.runId}`);
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    vptLoading.value = false;
  }
}

// ---------- 编辑任务弹窗 ----------
function applyToolAuthDefaults() {
  const tool = toolInstances.value.find((t) => t.code === editForm.toolInstanceId);
  const cfg = tool?.authConfig || {};
  editForm.repoUsername = cfg.repoUsername != null ? String(cfg.repoUsername) : '';
  editForm.repoPassword =
    cfg.repoPassword != null && String(cfg.repoPassword) !== '' ? String(cfg.repoPassword) : '';
}

async function loadEditVersions(subsystemId, preferredVersionId) {
  versionOptions.value = [];
  if (!subsystemId) return;
  versionsLoading.value = true;
  try {
    versionOptions.value = (await fetchAppSubsystemVersions(subsystemId)) || [];
    if (preferredVersionId && versionOptions.value.some((v) => v.id === preferredVersionId)) {
      editForm.appSubsystemVersionId = preferredVersionId;
    } else {
      editForm.appSubsystemVersionId = versionOptions.value.find((v) => v.latest)?.id;
    }
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    versionsLoading.value = false;
  }
}

function onEditProjectChange() {
  editForm.appSystemId = undefined;
  editForm.appSubsystemId = undefined;
  editForm.appSubsystemVersionId = undefined;
  versionOptions.value = [];
}

function onEditSystemChange() {
  editForm.appSubsystemId = undefined;
  editForm.appSubsystemVersionId = undefined;
  versionOptions.value = [];
}

function onEditSubsystemChange() {
  editForm.appSubsystemVersionId = undefined;
  loadEditVersions(editForm.appSubsystemId);
}

function openEditDialog(row) {
  if (isRunningStatus(row.status)) {
    ElMessage.warning('任务执行中，无法编辑');
    return;
  }
  editTaskId.value = row.id;
  editStatus.value = row.status || '';
  Object.assign(editForm, {
    name: row.name || '',
    toolInstanceId: row.toolInstanceId || '',
    projectAssetId: row.projectAssetId,
    appSystemId: row.appSystemId,
    appSubsystemId: row.appSubsystemId,
    appSubsystemVersionId: row.appSubsystemVersionId,
    repoType: (row.repoType || 'GIT').toUpperCase() === 'SVN' ? 'SVN' : 'GIT',
    repoUrl: row.repoUrl || '',
    repoBranch: row.repoBranch || '',
  });
  applyToolAuthDefaults();
  if (row.repoUsername) editForm.repoUsername = row.repoUsername;
  if (row.hasRepoPassword) editForm.repoPassword = '******';
  editDialogVisible.value = true;
  loadEditVersions(row.appSubsystemId, row.appSubsystemVersionId);
}

async function testEditRepo() {
  if (!editForm.toolInstanceId) {
    ElMessage.warning('请选择工具实例');
    return;
  }
  if (!editForm.repoUrl.trim()) {
    ElMessage.warning('请填写 Git 或 SVN 仓库地址');
    return;
  }
  editTestingRepo.value = true;
  try {
    const taskConfig = { repoType: editForm.repoType, repoUrl: editForm.repoUrl.trim() };
    if (editForm.repoBranch.trim()) taskConfig.branch = editForm.repoBranch.trim();
    if (editForm.repoUsername.trim()) taskConfig.username = editForm.repoUsername.trim();
    if (editForm.repoPassword && editForm.repoPassword !== '******') {
      taskConfig.password = editForm.repoPassword;
    }
    const res = await testRepoSync({
      toolInstanceCode: editForm.toolInstanceId,
      taskConfig,
    });
    ElMessage.success(res.message || '仓库连通成功');
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    editTestingRepo.value = false;
  }
}

async function saveEdit() {
  const draft = isDraftStatus(editStatus.value);
  if (!draft && !editForm.name.trim()) {
    ElMessage.warning('请填写任务名称');
    return;
  }
  if (!draft && !editForm.toolInstanceId) {
    ElMessage.warning('请选择工具实例');
    return;
  }
  editSaving.value = true;
  try {
    const payload = {
      name: editForm.name.trim() || (draft ? '未命名草稿' : editForm.name.trim()),
      toolInstanceId: editForm.toolInstanceId || null,
      projectAssetId: editForm.projectAssetId ?? null,
      appSystemId: editForm.appSystemId ?? null,
      appSubsystemId: editForm.appSubsystemId ?? null,
      appSubsystemVersionId: editForm.appSubsystemVersionId ?? null,
      repoType: editForm.repoType,
      repoUrl: editForm.repoUrl.trim() || null,
      repoBranch: editForm.repoBranch.trim() || null,
      repoUsername: editForm.repoUsername.trim() || null,
      repoPassword: editForm.repoPassword,
    };
    if (draft) {
      await createScanTaskDraft({ id: editTaskId.value, ...payload });
    } else {
      await updateScanTask(editTaskId.value, { ...payload, toolInstanceId: editForm.toolInstanceId });
    }
    ElMessage.success('已暂存并关闭');
    editDialogVisible.value = false;
    await loadTasks();
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    editSaving.value = false;
  }
}

// ---------- 导出报告 ----------
function openExportDialog(taskIds) {
  if (!taskIds.length) {
    ElMessage.warning('请先勾选任务');
    return;
  }
  exportTaskIds.value = taskIds.slice();
  exportFormats.value = ['xlsx'];
  exportDialogVisible.value = true;
}

async function submitExport() {
  if (!exportFormats.value.length) {
    ElMessage.warning('请至少选择一种导出格式');
    return;
  }
  const ids = exportTaskIds.value.slice();
  const formats = exportFormats.value.slice();
  if (ids.length > 1) {
    try {
      await ElMessageBox.confirm(
        `将导出 ${ids.length} 份，浏览器可能拦截多次下载。`,
        '导出报告',
        { type: 'warning' },
      );
    } catch {
      return;
    }
  }
  exportDialogVisible.value = false;
  exporting.value = true;
  let successCount = 0;
  try {
    for (const id of ids) {
      exportingTaskId.value = id;
      const report = await exportScanTaskReport(id, formats);
      await downloadReport(report.id, report.downloadName);
      successCount += 1;
    }
    ElMessage.success(successCount === 1 ? '已生成报告' : `已生成 ${successCount} 份报告`);
  } catch (err) {
    if (successCount) {
      ElMessage.warning(`已生成 ${successCount} 份，后续失败：${err.message}`);
    } else {
      ElMessage.error(err.message);
    }
  } finally {
    exporting.value = false;
    exportingTaskId.value = null;
  }
}

// ---------- 异常与门禁提示弹窗 ----------
function openErrorDialog(row) {
  errorTask.value = row;
  errorDialogVisible.value = true;
}

function showGateFail(row) {
  ElMessageBox.alert(gateReasonText(row) || '门禁不通过', '门禁结论', { type: 'warning' });
}

// ---------- 任务详情抽屉与加入安全基线 ----------
async function openDetail(row) {
  detailDrawerVisible.value = true;
  detailLoading.value = true;
  detail.value = null;
  activeDetailTab.value = 'pending';
  resetDetailFilter();
  detailSize.value = 10;
  try {
    detail.value = await fetchScanTaskDetail(row.id);
  } catch (err) {
    ElMessage.error(err.message);
    detailDrawerVisible.value = false;
  } finally {
    detailLoading.value = false;
  }
}

/** 根据路由 query.taskId 自动打开详情抽屉 */
async function openDetailFromQuery() {
  const raw = route.query.taskId;
  const id = Number(Array.isArray(raw) ? raw[0] : raw);
  if (!Number.isFinite(id) || id <= 0) return;
  if (detailDrawerVisible.value && detail.value?.task?.id === id) return;
  await openDetail({ id });
}

async function refreshDetail() {
  if (!detail.value?.task?.id) return;
  try {
    detail.value = await fetchScanTaskDetail(detail.value.task.id);
  } catch (err) {
    ElMessage.error(err.message);
  }
}

function goVuln(id) {
  if (id) router.push(`/vulnerabilities/${id}`);
}

function resetBaselineScope() {
  baselineForm.scopeId = undefined;
  baselineForm.parentSystemId = undefined;
}

async function openBaselineDialog() {
  if (!detail.value) return;
  if (!detailVulnIds.value.length) {
    ElMessage.warning('本次扫描无可加入基线的漏洞');
    return;
  }
  Object.assign(baselineForm, {
    baselineId: undefined,
    name: `${detail.value.task.name || '扫描任务'}-基线`,
    planFixAt: undefined,
    planNote: '',
    scopeType: 'APP_SYSTEM',
    scopeId: undefined,
    parentSystemId: undefined,
  });
  try {
    const res = await fetchBaselines({ status: 'ACTIVE', size: 100 });
    baselineOptions.value = res.content || [];
    const t = detail.value.task;
    const matched = baselineOptions.value.find(
      (item) =>
        (t.appSubsystemId &&
          item.scopeType === 'APP_SUBSYSTEM' &&
          item.scopeId === t.appSubsystemId) ||
        (!t.appSubsystemId &&
          t.appSystemId &&
          item.scopeType === 'APP_SYSTEM' &&
          item.scopeId === t.appSystemId),
    );
    if (matched) {
      baselineMode.value = 'existing';
      baselineForm.baselineId = matched.id;
    } else if (baselineOptions.value.length) {
      baselineMode.value = 'existing';
    } else {
      baselineMode.value = 'create';
    }
    baselineDialogVisible.value = true;
  } catch (err) {
    ElMessage.error(err.message);
  }
}

async function submitBaseline() {
  if (!detail.value) return;
  const vulnIds = detailVulnIds.value;
  if (!vulnIds.length) {
    ElMessage.warning('本次扫描无可加入基线的漏洞');
    return;
  }
  const task = detail.value.task;
  let scopeType;
  let scopeId;
  if (baselineMode.value === 'create') {
    if (!baselineForm.name.trim()) {
      ElMessage.warning('请填写基线名称');
      return;
    }
    if (task.appSubsystemId) {
      scopeType = 'APP_SUBSYSTEM';
      scopeId = task.appSubsystemId;
    } else if (task.appSystemId) {
      scopeType = 'APP_SYSTEM';
      scopeId = task.appSystemId;
    } else {
      scopeType = baselineForm.scopeType;
      scopeId = baselineForm.scopeId;
      if (!scopeId) {
        ElMessage.warning(scopeType === 'APP_SYSTEM' ? '请选择应用系统' : '请选择系统模块');
        return;
      }
    }
  } else if (!baselineForm.baselineId) {
    ElMessage.warning('请选择基线');
    return;
  }

  baselineSaving.value = true;
  try {
    let targetBaselineId = baselineForm.baselineId;
    if (baselineMode.value === 'create') {
      const created = await createBaseline({
        name: baselineForm.name.trim(),
        scopeType,
        scopeId,
        sourceScanTaskId: task.id,
        description: `由扫描任务 #${task.id} 创建`,
      });
      targetBaselineId = created.id;
    }
    const res = await addBaselineItemsBatch(targetBaselineId, {
      vulnerabilityIds: vulnIds,
      planFixAt: baselineForm.planFixAt || undefined,
      planNote: baselineForm.planNote || undefined,
    });
    ElMessage.success(`已加入 ${res.added} 条，跳过 ${res.skipped} 条`);
    baselineDialogVisible.value = false;
    await refreshDetail();
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    baselineSaving.value = false;
  }
}

// ---------- 初始化与路由联动 ----------
onMounted(async () => {
  const q = route.query;
  if (typeof q.gateResult === 'string') filters.gateResult = q.gateResult;
  if (typeof q.gateFrom === 'string') filters.gateFrom = q.gateFrom;
  if (typeof q.gateTo === 'string') filters.gateTo = q.gateTo;
  if (q.postureScope === '1') filters.postureScope = true;
  if (typeof q.projectAssetId === 'string' && q.projectAssetId) {
    filters.projectAssetId = Number(q.projectAssetId);
  }

  try {
    const [toolList, userList, projectList, systemList, subsystemList] = await Promise.all([
      fetchToolInstances(),
      http.get('/system/users'),
      fetchProjects(),
      fetchAppSystems(),
      fetchAppSubsystems(),
    ]);
    toolInstances.value = (toolList || []).filter((t) => t.status !== 'DISABLED');
    users.value = userList || [];
    projects.value = projectList || [];
    appSystems.value = systemList || [];
    appSubsystems.value = subsystemList || [];
  } catch {
    // 基础下拉数据加载失败不阻塞任务列表本身加载
  }

  await loadTasks();
  await openDetailFromQuery();
});

watch(
  () => route.query.taskId,
  () => {
    openDetailFromQuery();
  },
);
</script>

<template>
  <div class="page">
    <!-- 顶部标题与工具栏 -->
    <div class="page-topbar">
      <h1 class="page-title">任务列表</h1>
      <div class="toolbar-actions">
        <el-button
          v-if="hasPerm('discovery.tasks.delete') || hasPerm('discovery.tasks.sync')"
          type="danger"
          plain
          :disabled="!selectedIds.length"
          @click="handleBatchDelete"
        >
          批量删除
        </el-button>
        <el-button
          v-if="hasPerm('discovery.tasks.sync')"
          type="primary"
          @click="router.push('/discovery/sync')"
        >
          发起检测任务
        </el-button>
        <el-button v-if="hasPerm('discovery.compare')" @click="router.push('/discovery/compare')">
          扫描对比
        </el-button>
        <el-button
          v-if="canAny('discovery.tasks.export', 'discovery.tasks')"
          :disabled="!selectedIds.length"
          :loading="exporting"
          @click="openExportDialog(selectedIds)"
        >
          导出报告
        </el-button>
        <el-button @click="loadTasks">刷新</el-button>
      </div>
    </div>

    <div class="page-body">
      <!-- 筛选卡片 -->
      <div class="card" style="margin-bottom: 12px">
        <el-form class="filter-form" label-width="90px" @submit.prevent>
          <div class="filter-row">
            <el-form-item label="关键词">
              <el-input
                v-model="filters.keyword"
                clearable
                placeholder="任务名称 / ID / 工具实例"
                class="filter-ctl"
                @keyup.enter="searchTasks"
              />
            </el-form-item>
            <el-form-item label="项目">
              <el-select
                v-model="filters.projectAssetId"
                clearable
                filterable
                placeholder="全部"
                class="filter-ctl"
                @change="onFilterProjectChange"
              >
                <el-option v-for="p in filterProjects" :key="p.id" :label="p.name" :value="p.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="应用系统">
              <el-select
                v-model="filters.appSystemId"
                clearable
                filterable
                placeholder="全部"
                class="filter-ctl"
                @change="onFilterSystemChange"
              >
                <el-option v-for="s in filterAppSystems" :key="s.id" :label="s.name" :value="s.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="系统模块">
              <el-select
                v-model="filters.appSubsystemId"
                clearable
                filterable
                placeholder="全部"
                class="filter-ctl"
              >
                <el-option v-for="s in filterSubsystems" :key="s.id" :label="s.name" :value="s.id" />
              </el-select>
            </el-form-item>
            <el-form-item class="filter-actions" label-width="0">
              <el-button type="primary" @click="searchTasks">查询</el-button>
              <el-button @click="resetFilters">重置</el-button>
              <el-button link type="primary" @click="filterExpanded = !filterExpanded">
                {{ filterExpanded ? '收起' : '展开' }}
                <span class="expand-icon">{{ filterExpanded ? '▲' : '▼' }}</span>
              </el-button>
            </el-form-item>
          </div>

          <div v-if="filterExpanded" class="filter-row filter-row-extra">
            <el-form-item label="状态">
              <el-select v-model="filters.status" clearable placeholder="全部" class="filter-ctl">
                <el-option label="暂存" value="DRAFT" />
                <el-option label="待开始" value="PENDING" />
                <el-option label="进行中" value="RUNNING" />
                <el-option label="已完成" value="COMPLETED" />
                <el-option label="异常" value="FAILED" />
              </el-select>
            </el-form-item>
            <el-form-item label="工具实例">
              <el-select
                v-model="filters.toolInstanceId"
                clearable
                filterable
                placeholder="全部"
                class="filter-ctl"
              >
                <el-option
                  v-for="t in toolInstances"
                  :key="t.code"
                  :label="`${t.name} (${t.code})`"
                  :value="t.code"
                />
              </el-select>
            </el-form-item>
            <el-form-item label="创建人">
              <el-select
                v-model="filters.createdBy"
                clearable
                filterable
                placeholder="全部"
                class="filter-ctl"
              >
                <el-option
                  v-for="u in users"
                  :key="u.id"
                  :label="u.displayName || u.username"
                  :value="u.id"
                />
              </el-select>
            </el-form-item>
            <el-form-item label="创建时间">
              <el-date-picker
                v-model="filters.createdRange"
                type="daterange"
                value-format="YYYY-MM-DD"
                range-separator="至"
                start-placeholder="开始"
                end-placeholder="结束"
                class="filter-ctl"
              />
            </el-form-item>
          </div>
        </el-form>
      </div>

      <p v-if="filters.gateResult === 'FAIL'" class="gate-hint">
        当前只显示近 7 天门禁失败的任务，与态势卡片同一口径。
      </p>

      <!-- 任务列表表格 -->
      <div class="card">
        <div v-if="selectedIds.length" class="selection-bar">已选 {{ selectedIds.length }} 条</div>
        <el-table
          v-loading="loading"
          :data="rows"
          stripe
          border
          table-layout="fixed"
          class="task-table"
          @selection-change="onSelectionChange"
        >
          <el-table-column type="selection" width="48" />
          <el-table-column label="任务编号" width="210" show-overflow-tooltip>
            <template #default="{ row }">{{ row.taskNo || row.id }}</template>
          </el-table-column>
          <el-table-column prop="name" label="任务名称" min-width="160" show-overflow-tooltip />
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <el-tag
                v-if="isErrorStatus(row.status)"
                type="danger"
                effect="plain"
                size="small"
                class="status-click"
                @click="openErrorDialog(row)"
              >
                {{ statusLabel(row.status) }}
              </el-tag>
              <el-tag v-else :type="statusTagType(row.status)" effect="plain" size="small">
                {{ statusLabel(row.status) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="门禁" width="100">
            <template #default="{ row }">
              <el-tag v-if="row.gateResult === 'PASS'" type="success" effect="plain" size="small">
                通过
              </el-tag>
              <el-tag
                v-else-if="row.gateResult === 'FAIL'"
                type="danger"
                effect="plain"
                size="small"
                class="status-click"
                :title="gateReasonText(row)"
                @click="showGateFail(row)"
              >
                不通过
              </el-tag>
              <span v-else class="muted">—</span>
            </template>
          </el-table-column>
          <el-table-column prop="toolInstanceId" label="工具实例" width="120" show-overflow-tooltip />
          <el-table-column label="创建人" width="100" show-overflow-tooltip>
            <template #default="{ row }">{{ row.createdByName || '-' }}</template>
          </el-table-column>
          <el-table-column label="最后处理人" width="120" show-overflow-tooltip>
            <template #default="{ row }">{{ row.lastHandledByName || '-' }}</template>
          </el-table-column>
          <el-table-column label="项目" min-width="100" show-overflow-tooltip>
            <template #default="{ row }">{{ row.projectAssetName || '-' }}</template>
          </el-table-column>
          <el-table-column label="应用系统" min-width="120" show-overflow-tooltip>
            <template #default="{ row }">
              {{
                row.appSystemName
                  ? row.appSystemVersion
                    ? `${row.appSystemName} · ${row.appSystemVersion}`
                    : row.appSystemName
                  : '-'
              }}
            </template>
          </el-table-column>
          <el-table-column label="系统模块" min-width="120" show-overflow-tooltip>
            <template #default="{ row }">
              {{
                row.appSubsystemName
                  ? row.appSubsystemVersion
                    ? `${row.appSubsystemName} · ${row.appSubsystemVersion}`
                    : row.appSubsystemName
                  : '-'
              }}
            </template>
          </el-table-column>
          <el-table-column label="仓库" min-width="160" show-overflow-tooltip>
            <template #default="{ row }">
              {{ row.repoUrl ? `${row.repoType || 'GIT'} · ${row.repoUrl}` : '-' }}
            </template>
          </el-table-column>
          <el-table-column label="创建时间" width="168" show-overflow-tooltip>
            <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="开始时间" width="168" show-overflow-tooltip>
            <template #default="{ row }">{{ formatTime(row.startedAt) }}</template>
          </el-table-column>
          <el-table-column label="结束时间" width="168" show-overflow-tooltip>
            <template #default="{ row }">{{ formatTime(row.finishedAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="340" fixed="right">
            <template #default="{ row }">
              <div class="ops">
                <el-button link type="primary" @click="openDetail(row)">查看</el-button>
                <el-button
                  v-if="isDraftStatus(row.status) && hasPerm('discovery.tasks.sync')"
                  link
                  type="primary"
                  @click="router.push({ path: '/discovery/sync', query: { draftId: String(row.id) } })"
                >
                  继续填写
                </el-button>
                <el-button
                  v-if="canRerun(row) && canAny('discovery.tasks.sync', 'discovery.sync.run', 'discovery.tasks.edit')"
                  link
                  type="warning"
                  :loading="rerunningId === row.id"
                  @click="handleRerun(row)"
                >
                  {{ isDraftStatus(row.status) ? '执行' : '重新扫描' }}
                </el-button>
                <el-button
                  v-else-if="canPullSync(row) && hasPerm('discovery.tasks.pull')"
                  link
                  type="warning"
                  :loading="pullingId === row.id"
                  @click="handlePullSync(row)"
                >
                  重新拉取
                </el-button>
                <el-button
                  v-if="canAny('discovery.tasks.export', 'discovery.tasks')"
                  link
                  type="primary"
                  :loading="exportingTaskId === row.id"
                  @click="openExportDialog([row.id])"
                >
                  导出报告
                </el-button>
                <el-button
                  v-if="hasPerm('discovery.tasks.edit') || hasPerm('discovery.tasks.sync')"
                  link
                  type="primary"
                  @click="openEditDialog(row)"
                >
                  编辑
                </el-button>
              </div>
            </template>
          </el-table-column>
        </el-table>

        <div class="pager">
          <el-pagination
            background
            layout="total, sizes, prev, pager, next, jumper"
            :total="total"
            :page-size="size"
            :page-sizes="[10, 20, 50, 100]"
            :current-page="page + 1"
            @current-change="onPageChange"
            @size-change="onSizeChange"
          />
        </div>
      </div>
    </div>

    <!-- 编辑任务弹窗 -->
    <el-dialog v-model="editDialogVisible" title="编辑任务" width="640px" destroy-on-close>
      <el-form label-width="110px">
        <el-form-item label="任务名称" :required="!isDraftStatus(editStatus)">
          <el-input v-model="editForm.name" maxlength="256" show-word-limit />
        </el-form-item>
        <el-form-item label="工具实例" :required="!isDraftStatus(editStatus)">
          <el-select
            v-model="editForm.toolInstanceId"
            filterable
            style="width: 100%"
            @change="applyToolAuthDefaults"
          >
            <el-option
              v-for="t in toolInstances"
              :key="t.code"
              :label="`${t.name} (${t.code})`"
              :value="t.code"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="项目">
          <el-select
            v-model="editForm.projectAssetId"
            clearable
            filterable
            style="width: 100%"
            @change="onEditProjectChange"
          >
            <el-option v-for="p in scopedProjects" :key="p.id" :label="p.name" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="应用系统">
          <el-select
            v-model="editForm.appSystemId"
            clearable
            filterable
            style="width: 100%"
            @change="onEditSystemChange"
          >
            <el-option v-for="s in editAppSystems" :key="s.id" :label="s.name" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="系统模块">
          <el-select
            v-model="editForm.appSubsystemId"
            clearable
            filterable
            style="width: 100%"
            @change="onEditSubsystemChange"
          >
            <el-option v-for="s in editSubsystems" :key="s.id" :label="s.name" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="系统模块版本">
          <el-select
            v-model="editForm.appSubsystemVersionId"
            clearable
            filterable
            style="width: 100%"
            :disabled="!editForm.appSubsystemId"
            :loading="versionsLoading"
            placeholder="不选则用最新版本"
          >
            <el-option
              v-for="v in versionOptions"
              :key="v.id"
              :label="v.latest ? `${v.version}（最新）` : v.version"
              :value="v.id"
            />
          </el-select>
        </el-form-item>

        <el-alert
          v-if="isEditDt"
          type="info"
          :closable="false"
          show-icon
          title="该任务按系统模块名称、编码和模块版本同步 Dependency-Track，不使用仓库地址。"
        />
        <template v-else>
          <el-form-item label="仓库类型">
            <el-radio-group v-model="editForm.repoType">
              <el-radio-button value="GIT">Git</el-radio-button>
              <el-radio-button value="SVN">SVN</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="仓库地址">
            <el-input
              v-model="editForm.repoUrl"
              clearable
              placeholder="仅填地址，勿带 @ 分支。例：https://git.example.com/org/app.git"
            />
          </el-form-item>
          <el-form-item label="分支">
            <el-input v-model="editForm.repoBranch" clearable placeholder="main" />
          </el-form-item>
          <el-form-item label="仓库账号">
            <el-input v-model="editForm.repoUsername" clearable placeholder="默认用工具实例" />
          </el-form-item>
          <el-form-item label="仓库密码">
            <el-input
              v-model="editForm.repoPassword"
              type="password"
              show-password
              clearable
              placeholder="默认用工具实例"
            />
          </el-form-item>
          <el-form-item v-if="hasPerm('discovery.sync.run') || hasPerm('discovery.tools.test')" label=" ">
            <el-button :loading="editTestingRepo" @click="testEditRepo">连通性测试</el-button>
          </el-form-item>
        </template>
        <p v-if="!isDraftStatus(editStatus)" class="edit-hint">执行中不可编辑</p>
      </el-form>
      <template #footer>
        <el-button @click="editDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="editSaving" @click="saveEdit">暂存退出</el-button>
      </template>
    </el-dialog>

    <!-- 任务执行详情抽屉 -->
    <el-drawer
      v-model="detailDrawerVisible"
      title="任务执行详情"
      direction="rtl"
      size="720px"
      destroy-on-close
      class="detail-drawer"
    >
      <div v-loading="detailLoading" class="detail-drawer-body">
        <template v-if="detail">
          <el-descriptions :column="1" border size="small" class="detail-desc">
            <el-descriptions-item label="任务">#{{ detail.task.id }} · {{ detail.task.name }}</el-descriptions-item>
            <el-descriptions-item label="状态">{{ statusLabel(detail.task.status) }}</el-descriptions-item>
            <el-descriptions-item label="工具实例">{{ detail.task.toolInstanceId || '-' }}</el-descriptions-item>
            <el-descriptions-item label="项目">{{ detail.task.projectAssetName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="应用系统">
              {{
                detail.task.appSystemName
                  ? detail.task.appSystemVersion
                    ? `${detail.task.appSystemName} · ${detail.task.appSystemVersion}`
                    : detail.task.appSystemName
                  : '-'
              }}
            </el-descriptions-item>
            <el-descriptions-item label="系统模块">
              {{
                detail.task.appSubsystemName
                  ? detail.task.appSubsystemVersion
                    ? `${detail.task.appSubsystemName} · ${detail.task.appSubsystemVersion}`
                    : detail.task.appSubsystemName
                  : '-'
              }}
            </el-descriptions-item>
            <el-descriptions-item label="仓库">
              {{
                detail.task.repoUrl
                  ? `${detail.task.repoType || 'GIT'} · ${detail.task.repoUrl}${detail.task.repoBranch ? ' @ ' + detail.task.repoBranch : ''}`
                  : '-'
              }}
            </el-descriptions-item>
            <el-descriptions-item v-if="detail.task.gateResult" label="门禁策略">
              {{
                detail.task.gatePolicyNames?.length
                  ? detail.task.gatePolicyNames.join('、')
                  : detail.task.gatePolicyName || '—'
              }}
            </el-descriptions-item>
            <el-descriptions-item label="创建人">{{ detail.task.createdByName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="最后处理人">{{ detail.task.lastHandledByName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="最后处理时间">{{ formatTime(detail.task.lastHandledAt) }}</el-descriptions-item>
            <el-descriptions-item label="开始">{{ formatTime(detail.task.startedAt) }}</el-descriptions-item>
            <el-descriptions-item label="结束">{{ formatTime(detail.task.finishedAt) }}</el-descriptions-item>
          </el-descriptions>

          <!-- 汇总标签 -->
          <div class="detail-summary">
            <el-tag effect="plain">全量 {{ detail.summary.findingCount }}</el-tag>
            <el-tag type="success" effect="plain">新增 {{ detail.summary.inserted }}</el-tag>
            <el-tag type="warning" effect="plain">更新 {{ detail.summary.updated }}</el-tag>
            <el-tag type="info" effect="plain">跳过 {{ detail.summary.skipped }}</el-tag>
            <el-tag type="danger" effect="plain">拒绝 {{ detail.summary.rejected }}</el-tag>
            <el-tag type="danger" effect="dark">自动关闭 {{ detail.summary.autoClosed ?? 0 }}</el-tag>
            <el-tag v-if="detail.task.gateResult === 'PASS'" type="success" effect="dark">门禁通过</el-tag>
            <el-tag v-else-if="detail.task.gateResult === 'FAIL'" type="danger" effect="dark">
              门禁不通过{{ detail.task.gatePolicyName ? ` · ${detail.task.gatePolicyName}` : '' }}
              {{ detail.summary.gateHitCount ?? detail.task.gateHitCount ?? 0 }}
            </el-tag>
            <el-tag type="primary" effect="plain">
              基线命中 {{ detail.summary.baselineHitCount ?? (detail.baselineHits || []).length }}
            </el-tag>
            <el-tag type="success" effect="dark">
              白名单命中 {{ detail.summary.whitelistHitCount ?? (detail.whitelistHits || []).length }}
            </el-tag>
            <el-tag type="danger" effect="dark">
              监管命中 {{ detail.summary.regulatoryHitCount ?? (detail.regulatoryHits || []).length }}
            </el-tag>
          </div>

          <el-alert
            v-if="detail.task.gateResult === 'FAIL' && (detail.task.gateReason || detail.task.gatePolicyName)"
            type="warning"
            :closable="false"
            show-icon
            :title="gateReasonText(detail.task)"
            style="margin-bottom: 12px"
          />
          <el-alert
            v-else-if="detail.task.gateResult === 'PASS'"
            type="success"
            :closable="false"
            show-icon
            title="检测任务门禁策略通过"
            style="margin-bottom: 12px"
          />
          <el-alert
            v-if="detail.task.errorMessage"
            type="error"
            :closable="false"
            show-icon
            :title="detail.task.errorMessage"
            style="margin-bottom: 12px"
          />

          <!-- 详情筛选条 -->
          <div v-if="activeDetailTab !== 'jobs'" class="detail-query">
            <el-input
              v-model="detailFilterInput.keyword"
              clearable
              placeholder="标题 / 第三方编号 / 漏洞ID / 位置"
              style="width: 240px"
              @keyup.enter="applyDetailFilter"
            />
            <el-select v-model="detailFilterInput.severity" clearable placeholder="级别" style="width: 120px">
              <el-option v-for="s in SEVERITY_OPTIONS" :key="s.value" :label="s.label" :value="s.value" />
            </el-select>
            <el-select v-model="detailFilterInput.disposition" clearable placeholder="处置状态" style="width: 130px">
              <el-option label="未处置" value="PENDING" />
              <el-option label="处置中" value="IN_PROGRESS" />
              <el-option label="已关闭" value="CLOSED" />
              <el-option label="误报" value="FALSE_POSITIVE" />
              <el-option label="已接受" value="ACCEPTED" />
            </el-select>
            <el-select
              v-if="activeDetailTab === 'findings' || activeDetailTab === 'allFindings'"
              v-model="detailFilterInput.ingestResult"
              clearable
              placeholder="入库结果"
              style="width: 130px"
            >
              <el-option label="新增" value="INSERTED" />
              <el-option label="更新" value="UPDATED" />
              <el-option label="跳过已有" value="SKIPPED_EXISTING" />
              <el-option label="拒绝" value="REJECTED" />
            </el-select>
            <el-button type="primary" @click="applyDetailFilter">查询</el-button>
            <el-button @click="resetDetailFilter">重置</el-button>
          </div>

          <el-tabs v-model="activeDetailTab" @tab-change="onDetailTabChange">
            <!-- 待跟踪 -->
            <el-tab-pane :label="`待跟踪 (${(detail.pendingTrack || []).length})`" name="pending">
              <el-table :data="pagePending" stripe border max-height="380" size="small">
                <el-table-column label="漏洞编号" width="210">
                  <template #default="{ row }">
                    <el-button link type="primary" @click="goVuln(row.id)">{{ row.vulnNo || row.id }}</el-button>
                  </template>
                </el-table-column>
                <el-table-column prop="title" label="标题" min-width="180" show-overflow-tooltip />
                <el-table-column label="级别" width="80">
                  <template #default="{ row }">{{ severityLabel(row.severityLevel) }}</template>
                </el-table-column>
                <el-table-column prop="vendorVulnId" label="第三方编号" min-width="120" show-overflow-tooltip />
                <el-table-column prop="location" label="位置" min-width="120" show-overflow-tooltip />
                <el-table-column label="处置状态" width="90">
                  <template #default="{ row }">{{ dispositionLabel(row.dispositionStatus) }}</template>
                </el-table-column>
              </el-table>
              <div class="detail-pager">
                <el-pagination
                  background
                  small
                  layout="total, sizes, prev, pager, next"
                  :total="filteredPending.length"
                  :page-size="detailSize"
                  :page-sizes="[10, 20, 50]"
                  :current-page="detailPage"
                  @current-change="(p) => (detailPage = p)"
                  @size-change="(s) => { detailSize = s; detailPage = 1; }"
                />
              </div>
              <p v-if="!(detail.pendingTrack || []).length" class="detail-empty">暂无待跟踪</p>
              <p v-else-if="!filteredPending.length" class="detail-empty">无匹配项</p>
            </el-tab-pane>

            <!-- 基线命中 -->
            <el-tab-pane :label="`基线命中 (${(detail.baselineHits || []).length})`" name="baseline">
              <el-table :data="pageBaselineHits" stripe border max-height="380" size="small">
                <el-table-column label="漏洞编号" width="210">
                  <template #default="{ row }">
                    <el-button link type="primary" @click="goVuln(row.id)">{{ row.vulnNo || row.id }}</el-button>
                  </template>
                </el-table-column>
                <el-table-column prop="title" label="标题" min-width="180" show-overflow-tooltip />
                <el-table-column label="级别" width="80">
                  <template #default="{ row }">{{ severityLabel(row.severityLevel) }}</template>
                </el-table-column>
                <el-table-column prop="vendorVulnId" label="第三方编号" min-width="120" show-overflow-tooltip />
                <el-table-column prop="location" label="位置" min-width="120" show-overflow-tooltip />
                <el-table-column label="处置状态" width="90">
                  <template #default="{ row }">{{ dispositionLabel(row.dispositionStatus) }}</template>
                </el-table-column>
              </el-table>
              <div class="detail-pager">
                <el-pagination
                  background
                  small
                  layout="total, sizes, prev, pager, next"
                  :total="filteredBaselineHits.length"
                  :page-size="detailSize"
                  :page-sizes="[10, 20, 50]"
                  :current-page="detailPage"
                  @current-change="(p) => (detailPage = p)"
                  @size-change="(s) => { detailSize = s; detailPage = 1; }"
                />
              </div>
              <p v-if="!(detail.baselineHits || []).length" class="detail-empty">暂无基线命中</p>
              <p v-else-if="!filteredBaselineHits.length" class="detail-empty">无匹配项</p>
            </el-tab-pane>

            <!-- 白名单命中 -->
            <el-tab-pane :label="`白名单命中 (${(detail.whitelistHits || []).length})`" name="whitelist">
              <el-table :data="pageWhitelistHits" stripe border max-height="380" size="small">
                <el-table-column label="漏洞编号" width="210">
                  <template #default="{ row }">
                    <el-button link type="primary" @click="goVuln(row.id)">{{ row.vulnNo || row.id }}</el-button>
                  </template>
                </el-table-column>
                <el-table-column prop="title" label="标题" min-width="180" show-overflow-tooltip />
                <el-table-column label="级别" width="80">
                  <template #default="{ row }">{{ severityLabel(row.severityLevel) }}</template>
                </el-table-column>
                <el-table-column prop="vendorVulnId" label="第三方编号" min-width="120" show-overflow-tooltip />
                <el-table-column prop="location" label="位置" min-width="120" show-overflow-tooltip />
                <el-table-column label="处置状态" width="90">
                  <template #default="{ row }">{{ dispositionLabel(row.dispositionStatus) }}</template>
                </el-table-column>
              </el-table>
              <div class="detail-pager">
                <el-pagination
                  background
                  small
                  layout="total, sizes, prev, pager, next"
                  :total="filteredWhitelistHits.length"
                  :page-size="detailSize"
                  :page-sizes="[10, 20, 50]"
                  :current-page="detailPage"
                  @current-change="(p) => (detailPage = p)"
                  @size-change="(s) => { detailSize = s; detailPage = 1; }"
                />
              </div>
              <p v-if="!(detail.whitelistHits || []).length" class="detail-empty">暂无白名单命中</p>
              <p v-else-if="!filteredWhitelistHits.length" class="detail-empty">无匹配项</p>
            </el-tab-pane>

            <!-- 监管命中 -->
            <el-tab-pane :label="`监管命中 (${(detail.regulatoryHits || []).length})`" name="regulatory">
              <el-table :data="pageRegulatoryHits" stripe border max-height="380" size="small">
                <el-table-column label="漏洞编号" width="210">
                  <template #default="{ row }">
                    <el-button link type="primary" @click="goVuln(row.id)">{{ row.vulnNo || row.id }}</el-button>
                  </template>
                </el-table-column>
                <el-table-column prop="title" label="标题" min-width="180" show-overflow-tooltip />
                <el-table-column label="级别" width="80">
                  <template #default="{ row }">{{ severityLabel(row.severityLevel) }}</template>
                </el-table-column>
                <el-table-column prop="regulatoryNos" label="监管编号" min-width="150" show-overflow-tooltip>
                  <template #default="{ row }">
                    <el-button
                      v-if="row.regulatoryId"
                      link
                      type="primary"
                      @click="router.push({ path: '/vulnerabilities/regulatory', query: { id: String(row.regulatoryId) } })"
                    >
                      {{ row.regulatoryNos || '查看' }}
                    </el-button>
                    <span v-else>{{ row.regulatoryNos || '-' }}</span>
                  </template>
                </el-table-column>
                <el-table-column label="监管来源" width="110" show-overflow-tooltip>
                  <template #default="{ row }">{{ row.regulatorySourceLabel || '-' }}</template>
                </el-table-column>
                <el-table-column prop="vendorVulnId" label="第三方编号" min-width="120" show-overflow-tooltip />
                <el-table-column prop="location" label="位置" min-width="120" show-overflow-tooltip />
                <el-table-column label="处置状态" width="90">
                  <template #default="{ row }">{{ dispositionLabel(row.dispositionStatus) }}</template>
                </el-table-column>
              </el-table>
              <div class="detail-pager">
                <el-pagination
                  background
                  small
                  layout="total, sizes, prev, pager, next"
                  :total="filteredRegulatoryHits.length"
                  :page-size="detailSize"
                  :page-sizes="[10, 20, 50]"
                  :current-page="detailPage"
                  @current-change="(p) => (detailPage = p)"
                  @size-change="(s) => { detailSize = s; detailPage = 1; }"
                />
              </div>
              <p v-if="!(detail.regulatoryHits || []).length" class="detail-empty">暂无监管命中</p>
              <p v-else-if="!filteredRegulatoryHits.length" class="detail-empty">无匹配项</p>
            </el-tab-pane>

            <!-- 本次扫描发现 -->
            <el-tab-pane :label="`本次扫描发现 (${(detail.findings || []).length})`" name="findings">
              <el-table :data="pageFindings" stripe border max-height="380" size="small">
                <el-table-column label="漏洞编号" width="210">
                  <template #default="{ row }">
                    <el-button v-if="row.vulnerabilityId" link type="primary" @click="goVuln(row.vulnerabilityId)">
                      {{ row.vulnNo || row.vulnerabilityId }}
                    </el-button>
                    <span v-else>-</span>
                  </template>
                </el-table-column>
                <el-table-column prop="title" label="标题" min-width="160" show-overflow-tooltip />
                <el-table-column label="级别" width="80">
                  <template #default="{ row }">{{ severityLabel(row.severityLevel) }}</template>
                </el-table-column>
                <el-table-column prop="vendorVulnId" label="第三方编号" min-width="120" show-overflow-tooltip />
                <el-table-column label="入库结果" width="100">
                  <template #default="{ row }">{{ ingestResultLabel(row.ingestResult) }}</template>
                </el-table-column>
                <el-table-column label="处置状态" width="90">
                  <template #default="{ row }">{{ dispositionLabel(row.dispositionStatus) }}</template>
                </el-table-column>
              </el-table>
              <div class="detail-pager">
                <el-pagination
                  background
                  small
                  layout="total, sizes, prev, pager, next"
                  :total="filteredFindings.length"
                  :page-size="detailSize"
                  :page-sizes="[10, 20, 50]"
                  :current-page="detailPage"
                  @current-change="(p) => (detailPage = p)"
                  @size-change="(s) => { detailSize = s; detailPage = 1; }"
                />
              </div>
              <p v-if="detail.findings?.length && !filteredFindings.length" class="detail-empty">无匹配项</p>
            </el-tab-pane>

            <!-- 同步作业 -->
            <el-tab-pane :label="`同步作业 (${(detail.syncJobs || []).length})`" name="jobs">
              <el-table :data="detail.syncJobs || []" stripe border max-height="320" size="small">
                <el-table-column prop="id" label="作业ID" width="80" />
                <el-table-column prop="status" label="状态" width="100" />
                <el-table-column prop="insertedCount" label="新增" width="70" />
                <el-table-column prop="updatedCount" label="更新" width="70" />
                <el-table-column prop="skippedCount" label="跳过" width="70" />
                <el-table-column prop="rejectedCount" label="拒绝" width="70" />
                <el-table-column prop="autoClosedCount" label="自动关闭" width="90" />
                <el-table-column label="门禁" min-width="140">
                  <template #default="{ row }">
                    <el-tag v-if="row.gateResult === 'PASS'" type="success" size="small" effect="plain">通过</el-tag>
                    <el-tag
                      v-else-if="row.gateResult === 'FAIL'"
                      type="danger"
                      size="small"
                      effect="plain"
                      :title="gateReasonText(row)"
                    >
                      不通过{{ row.gatePolicyName ? ` · ${row.gatePolicyName}` : '' }}
                    </el-tag>
                    <span v-else>—</span>
                  </template>
                </el-table-column>
                <el-table-column label="开始" min-width="170">
                  <template #default="{ row }">{{ formatTimeMs(row.createdAt) }}</template>
                </el-table-column>
                <el-table-column label="结束" min-width="170">
                  <template #default="{ row }">{{ formatTimeMs(row.finishedAt) }}</template>
                </el-table-column>
                <el-table-column label="耗时" width="90">
                  <template #default="{ row }">{{ formatDuration(row.createdAt, row.finishedAt) }}</template>
                </el-table-column>
              </el-table>
            </el-tab-pane>

            <!-- 全量发现 -->
            <el-tab-pane :label="`全量发现 (${(detail.allFindings || []).length})`" name="allFindings">
              <el-table :data="pageAllFindings" stripe border max-height="380" size="small">
                <el-table-column label="漏洞编号" width="210">
                  <template #default="{ row }">
                    <el-button v-if="row.vulnerabilityId" link type="primary" @click="goVuln(row.vulnerabilityId)">
                      {{ row.vulnNo || row.vulnerabilityId }}
                    </el-button>
                    <span v-else>-</span>
                  </template>
                </el-table-column>
                <el-table-column prop="title" label="标题" min-width="160" show-overflow-tooltip />
                <el-table-column label="级别" width="80">
                  <template #default="{ row }">{{ severityLabel(row.severityLevel) }}</template>
                </el-table-column>
                <el-table-column prop="vendorVulnId" label="第三方编号" min-width="120" show-overflow-tooltip />
                <el-table-column label="入库结果" width="100">
                  <template #default="{ row }">{{ ingestResultLabel(row.ingestResult) }}</template>
                </el-table-column>
                <el-table-column label="处置状态" width="90">
                  <template #default="{ row }">{{ dispositionLabel(row.dispositionStatus) }}</template>
                </el-table-column>
              </el-table>
              <div class="detail-pager">
                <el-pagination
                  background
                  small
                  layout="total, sizes, prev, pager, next"
                  :total="filteredAllFindings.length"
                  :page-size="detailSize"
                  :page-sizes="[10, 20, 50]"
                  :current-page="detailPage"
                  @current-change="(p) => (detailPage = p)"
                  @size-change="(s) => { detailSize = s; detailPage = 1; }"
                />
              </div>
              <p v-if="(detail.allFindings || []).length && !filteredAllFindings.length" class="detail-empty">无匹配项</p>
              <p v-if="!(detail.allFindings || []).length" class="detail-empty">暂无历史发现</p>
            </el-tab-pane>
          </el-tabs>
        </template>
      </div>

      <template #footer>
        <div class="detail-drawer-footer">
          <el-button
            v-if="detail && hasPerm('discovery.tasks.baseline')"
            type="warning"
            plain
            :disabled="!detailVulnIds.length"
            @click="openBaselineDialog"
          >
            加入安全基线
          </el-button>
          <el-button
            v-if="detail && canPullSync(detail.task) && hasPerm('discovery.tasks.pull')"
            type="success"
            :loading="pullingId === detail.task.id"
            @click="handlePullSync(detail.task)"
          >
            拉取同步
          </el-button>
          <el-button v-if="detail" :loading="vptLoading" @click="handleRecalcVpt">计算优先级</el-button>
          <el-button
            v-if="detail && canAny('discovery.tasks.export', 'discovery.tasks')"
            :loading="exportingTaskId === detail.task.id"
            @click="openExportDialog([detail.task.id])"
          >
            导出报告
          </el-button>
          <el-button type="primary" @click="detailDrawerVisible = false">关闭</el-button>
        </div>
      </template>
    </el-drawer>

    <!-- 导出报告弹窗 -->
    <el-dialog v-model="exportDialogVisible" title="导出报告" width="520px" destroy-on-close>
      <el-form label-width="88px">
        <el-form-item label="范围">{{ exportTaskIds.length }} 个扫描任务</el-form-item>
        <ExportFormatField v-model="exportFormats" />
      </el-form>
      <template #footer>
        <el-button @click="exportDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="exporting" @click="submitExport">生成</el-button>
      </template>
    </el-dialog>

    <!-- 加入安全基线弹窗 -->
    <el-dialog v-model="baselineDialogVisible" title="本次扫描加入安全基线" width="520px" destroy-on-close>
      <el-form label-width="110px">
        <el-form-item label="待加入">
          本次扫描发现共 <strong>{{ detailVulnIds.length }}</strong> 条漏洞
        </el-form-item>
        <el-form-item label="方式" required>
          <el-radio-group v-model="baselineMode">
            <el-radio value="existing">加入已有基线</el-radio>
            <el-radio value="create">新建基线并加入</el-radio>
          </el-radio-group>
        </el-form-item>

        <el-form-item v-if="baselineMode === 'existing'" label="目标基线" required>
          <el-select v-model="baselineForm.baselineId" filterable placeholder="选择生效中基线" style="width: 100%">
            <el-option
              v-for="item in baselineOptions"
              :key="item.id"
              :label="`${item.name}（${item.scopeType === 'APP_SYSTEM' ? '系统' : '系统模块'} · ${item.scopeName || item.scopeId}）`"
              :value="item.id"
            />
          </el-select>
        </el-form-item>

        <template v-else>
          <el-form-item label="基线名称" required>
            <el-input v-model="baselineForm.name" placeholder="基线名称" />
          </el-form-item>
          <el-form-item v-if="hasTaskScope" label="范围">
            <span>{{ taskScopeLabel }}</span>
          </el-form-item>
          <template v-else>
            <el-form-item label="范围类型" required>
              <el-select v-model="baselineForm.scopeType" style="width: 100%" @change="resetBaselineScope">
                <el-option label="应用系统" value="APP_SYSTEM" />
                <el-option label="系统模块" value="APP_SUBSYSTEM" />
              </el-select>
            </el-form-item>
            <el-form-item v-if="baselineForm.scopeType === 'APP_SYSTEM'" label="应用系统" required>
              <el-select v-model="baselineForm.scopeId" filterable placeholder="请选择应用系统" style="width: 100%">
                <el-option v-for="s in scopedAppSystems" :key="s.id" :label="s.name" :value="s.id" />
              </el-select>
            </el-form-item>
            <template v-else>
              <el-form-item label="应用系统" required>
                <el-select
                  v-model="baselineForm.parentSystemId"
                  filterable
                  clearable
                  placeholder="先选系统"
                  style="width: 100%"
                  @change="baselineForm.scopeId = undefined"
                >
                  <el-option v-for="s in scopedAppSystems" :key="s.id" :label="s.name" :value="s.id" />
                </el-select>
              </el-form-item>
              <el-form-item label="系统模块" required>
                <el-select v-model="baselineForm.scopeId" filterable placeholder="请选择系统模块" style="width: 100%">
                  <el-option v-for="s in baselineSubsystems" :key="s.id" :label="s.name" :value="s.id" />
                </el-select>
              </el-form-item>
            </template>
          </template>
        </template>

        <el-form-item label="计划修复日">
          <el-date-picker v-model="baselineForm.planFixAt" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="计划说明">
          <el-input v-model="baselineForm.planNote" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="baselineDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="baselineSaving" @click="submitBaseline">加入</el-button>
      </template>
    </el-dialog>

    <!-- 异常原因弹窗 -->
    <el-dialog v-model="errorDialogVisible" title="异常原因" width="560px" destroy-on-close>
      <p v-if="errorTask" class="err-meta">任务 #{{ errorTask.id }} · {{ errorTask.name }}</p>
      <el-input type="textarea" :rows="8" readonly :model-value="errorTask?.errorMessage || '暂无异常详情'" />
      <template #footer>
        <el-button
          v-if="errorTask && (canRerun(errorTask) || (canPullSync(errorTask) && hasPerm('discovery.tasks.pull')))"
          type="warning"
          :loading="rerunningId === errorTask.id || pullingId === errorTask.id"
          @click="
            errorDialogVisible = false;
            canRerun(errorTask) ? handleRerun(errorTask) : handlePullSync(errorTask);
          "
        >
          {{ canRerun(errorTask) ? '重新扫描' : '重新拉取' }}
        </el-button>
        <el-button type="primary" @click="errorDialogVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.page {
  color: var(--el-text-color-primary);
}
.page-topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
  margin-bottom: 16px;
}
.page-title {
  margin: 0;
  font-size: 20px;
  font-weight: 600;
}
.toolbar-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
}
.card {
  background: var(--bg-elevated);
  border-radius: 8px;
  padding: 16px;
  color: var(--el-text-color-primary);
}
.filter-form :deep(.el-form-item) {
  margin-bottom: 0;
}
.filter-row {
  display: grid;
  grid-template-columns: minmax(0, 1.1fr) repeat(3, minmax(0, 1fr)) auto;
  gap: 8px 12px;
  align-items: center;
}
.filter-row-extra {
  margin-top: 10px;
  grid-template-columns: repeat(4, minmax(0, 1fr));
}
.filter-ctl {
  width: 100%;
}
.filter-actions {
  display: flex;
  gap: 4px;
  align-items: center;
  flex-wrap: nowrap;
  white-space: nowrap;
}
.filter-actions :deep(.el-form-item__content) {
  display: flex;
  flex-wrap: nowrap;
}
.expand-icon {
  margin-left: 2px;
  font-size: 10px;
}
.gate-hint {
  margin: 0 0 12px;
  color: var(--el-text-color-secondary);
  font-size: 13px;
}
.selection-bar {
  margin-bottom: 10px;
  font-size: 13px;
  color: var(--el-color-primary);
}
.pager {
  margin-top: 14px;
  display: flex;
  justify-content: flex-end;
}
.status-click {
  cursor: pointer;
}
.status-click:hover {
  opacity: 0.85;
}
.muted {
  color: var(--el-text-color-placeholder);
}
.err-meta {
  margin: 0 0 10px;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}
.edit-hint {
  margin: 4px 0 0 110px;
  font-size: 12px;
  line-height: 1.5;
  color: var(--el-text-color-secondary);
}
.task-table :deep(.el-table__cell) {
  overflow: hidden;
}
.task-table :deep(.cell) {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.ops {
  display: flex;
  flex-wrap: wrap;
  gap: 2px 4px;
}
.ops :deep(.el-button + .el-button) {
  margin-left: 4px;
}
.detail-desc {
  margin-bottom: 12px;
}
.detail-summary {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 12px;
}
.detail-query {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
  margin-bottom: 12px;
}
.detail-pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 10px;
}
.detail-empty {
  margin: 12px 0 0;
  color: var(--el-text-color-secondary);
  font-size: 13px;
}
.detail-drawer-body {
  min-height: 200px;
}
.detail-drawer-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  flex-wrap: wrap;
}
.detail-drawer-footer :deep(.el-button + .el-button) {
  margin-left: 0;
}
.detail-drawer :deep(.el-drawer__body) {
  padding-top: 8px;
}
@media (max-width: 1200px) {
  .filter-row {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .filter-actions {
    grid-column: 1 / -1;
  }
  .filter-row-extra {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
