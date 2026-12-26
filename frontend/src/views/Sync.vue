<script setup>
import { ref, reactive, computed, watch, onMounted } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import {
  fetchToolInstances,
  fetchScanTask,
  testRepoSync,
  createScanTaskDraft,
  uploadDependencyTrackBom,
  rerunScanTask,
  pullSync,
} from '@/api/discovery';
import {
  fetchProjects,
  fetchAppSystems,
  fetchAppSubsystems,
  fetchAppSubsystemVersions,
  fetchAppSystemRepos,
  fetchAppSubsystemRepos,
} from '@/api/asset';
import {
  matchesProjectDataScope,
  matchesAppSystemDataScope,
  matchesAppSubsystemDataScope,
} from '@/utils/dataScope';
import { authState, hasPerm } from '@/stores/auth';

const route = useRoute();
const router = useRouter();

/** 是否具备任一给定权限 */
function canAny(...perms) {
  return perms.some((p) => hasPerm(p));
}

// ---------- 基础选项与数据范围 ----------
const tools = ref([]); // 非停用工具实例
const projects = ref([]);
const appSystems = ref([]);
const appSubsystems = ref([]);

const subsystemVersions = ref([]);
const versionsLoading = ref(false);

const repoOptions = ref([]);
const selectedRepoKey = ref('');
const repoLoading = ref(false);

const draftId = ref(null); // 当前暂存草稿 ID（继续填写时存在）
const draftLoading = ref(false);
const draftSaving = ref(false);
const executing = ref(false);
const testingRepo = ref(false);
const lastResult = ref(null);
const sbomFile = ref(null); // Dependency-Track SBOM File 对象

// 归属与任务表单
const form = reactive({
  toolInstanceCode: '',
  taskName: '',
  defaultProjectAssetId: undefined,
  defaultAppSystemId: undefined,
  defaultAppSubsystemId: undefined,
  defaultAppSubsystemVersionId: undefined,
});

// 仓库与认证表单
const repo = reactive({
  repoType: 'GIT',
  repoUrl: '',
  branch: '',
  username: '',
  password: '',
});

const dataScope = computed(() => authState.me?.dataScope);
const currentTool = computed(() =>
  tools.value.find((item) => item.code === form.toolInstanceCode),
);

/** 是否为 SonarQube 类型工具（未选工具时默认按 Sonar 展示仓库字段） */
const isSonar = computed(() => {
  const adapter = (currentTool.value?.adapterCode || 'sonarqube').toLowerCase();
  return !form.toolInstanceCode || adapter === 'sonarqube';
});

/** 是否为 Dependency-Track 工具 */
const isDependencyTrack = computed(
  () => currentTool.value?.adapterCode === 'dependency-track',
);

// 数据范围过滤后的项目/系统/模块下拉选项
const filteredProjects = computed(() =>
  projects.value.filter((p) => matchesProjectDataScope(dataScope.value, p, appSystems.value)),
);

const filteredAppSystems = computed(() => {
  let list = appSystems.value.filter((s) => matchesAppSystemDataScope(dataScope.value, s));
  if (!form.defaultProjectAssetId) return list;
  const proj = projects.value.find((p) => p.id === form.defaultProjectAssetId);
  const ids = proj?.appSystemIds;
  if (!ids?.length) return list;
  const allowed = new Set(ids);
  return list.filter((s) => allowed.has(s.id));
});

const filteredSubsystems = computed(() => {
  const sysMap = new Map(appSystems.value.map((s) => [s.id, s]));
  let list = appSubsystems.value.filter((sub) =>
    matchesAppSubsystemDataScope(dataScope.value, sub, sysMap.get(sub.appSystemId)),
  );
  return form.defaultAppSystemId
    ? list.filter((sub) => sub.appSystemId === form.defaultAppSystemId)
    : list;
});

/** 执行结果 Alert 描述文案 */
const resultDescription = computed(() => {
  const r = lastResult.value;
  if (!r) return '';
  if (r.asyncAccepted) return r.message || '已提交';
  const gateSuffix =
    r.gateResult === 'FAIL' ? '，门禁不通过' : r.gateResult === 'PASS' ? '，门禁通过' : '';
  return `scanTask=${r.scanTaskId}, inserted=${r.inserted}, updated=${r.updated}, skipped=${r.skipped}, rejected=${r.rejected}${gateSuffix}`;
});

// ---------- 仓库联动与默认认证 ----------
function resetRepoSelection(clearRepoFields) {
  repoOptions.value = [];
  selectedRepoKey.value = '';
  if (clearRepoFields) {
    repo.repoUrl = '';
    repo.branch = '';
    repo.repoType = 'GIT';
  }
}

/** 将后端维护的仓库记录映射为下拉选项 */
function toRepoOption(item, sourceLabel) {
  const branch = item.branch?.trim() || '';
  const repoType = (item.repoType || 'GIT').toUpperCase() === 'SVN' ? 'SVN' : 'GIT';
  const addrText = branch ? `${item.repoUrl} @ ${branch}` : item.repoUrl;
  return {
    key: `${sourceLabel}-${item.id}`,
    label: `${sourceLabel} · ${repoType} · ${addrText}`,
    repoType,
    repoUrl: item.repoUrl,
    branch,
    username: item.username?.trim() || '',
  };
}

/** 选中关联仓库后回填仓库表单 */
function onRepoOptionChange() {
  const chosen = repoOptions.value.find((r) => r.key === selectedRepoKey.value);
  if (!chosen) return;
  applyToolDefaults();
  repo.repoType = chosen.repoType;
  repo.repoUrl = chosen.repoUrl;
  repo.branch = chosen.branch;
  if (chosen.username) repo.username = chosen.username;
}

/** 从工具实例 authConfig 带出默认仓库账号/密码/分支 */
function applyToolDefaults() {
  const cfg = currentTool.value?.authConfig || {};
  repo.username = cfg.repoUsername != null ? String(cfg.repoUsername) : '';
  repo.password = cfg.repoPassword != null && String(cfg.repoPassword) !== '' ? String(cfg.repoPassword) : '';
  if (!repo.branch.trim() && cfg.branch != null && String(cfg.branch).trim()) {
    repo.branch = String(cfg.branch);
  }
}

watch(
  () => form.toolInstanceCode,
  () => {
    if (!draftLoading.value) applyToolDefaults();
  },
);

/** 加载当前系统/模块维护的仓库列表；autoSelect 为 true 时优先保留或自动选中第一条 */
async function loadRepos(autoSelect) {
  const systemId = form.defaultAppSystemId;
  const subsystemId = form.defaultAppSubsystemId;
  if (!systemId && !subsystemId) {
    resetRepoSelection(!autoSelect);
    return;
  }
  repoLoading.value = true;
  try {
    const merged = [];
    const seen = new Set();
    const appendList = (list, label) => {
      for (const item of list || []) {
        const opt = toRepoOption(item, label);
        const dedupeKey = `${opt.repoType}|${opt.repoUrl}|${opt.branch}`;
        if (!seen.has(dedupeKey)) {
          seen.add(dedupeKey);
          merged.push(opt);
        }
      }
    };
    if (subsystemId) {
      const list = await fetchAppSubsystemRepos(subsystemId);
      appendList(list, '模块');
    }
    if (systemId) {
      const list = await fetchAppSystemRepos(systemId);
      appendList(list, '系统');
    }
    repoOptions.value = merged;
    if (autoSelect) {
      const matched = merged.find(
        (r) => r.repoUrl === repo.repoUrl.trim() && r.branch === repo.branch.trim(),
      );
      selectedRepoKey.value = matched?.key || '';
      return;
    }
    if (!merged.length) {
      selectedRepoKey.value = '';
      repo.repoUrl = '';
      repo.branch = '';
      return;
    }
    selectedRepoKey.value = merged[0].key;
    onRepoOptionChange();
  } catch (err) {
    repoOptions.value = [];
    selectedRepoKey.value = '';
    ElMessage.error(err.message);
  } finally {
    repoLoading.value = false;
  }
}

function onProjectChange() {
  form.defaultAppSystemId = undefined;
  form.defaultAppSubsystemId = undefined;
  form.defaultAppSubsystemVersionId = undefined;
  subsystemVersions.value = [];
  resetRepoSelection(true);
}

function onAppSystemChange() {
  form.defaultAppSubsystemId = undefined;
  form.defaultAppSubsystemVersionId = undefined;
  subsystemVersions.value = [];
  loadRepos(false);
}

async function onSubsystemChange() {
  form.defaultAppSubsystemVersionId = undefined;
  subsystemVersions.value = [];
  const subId = form.defaultAppSubsystemId;
  if (!subId) {
    loadRepos(false);
    return;
  }
  versionsLoading.value = true;
  try {
    subsystemVersions.value = (await fetchAppSubsystemVersions(subId)) || [];
    const latest = subsystemVersions.value.find((v) => v.latest);
    if (latest) form.defaultAppSubsystemVersionId = latest.id;
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    versionsLoading.value = false;
  }
  await loadRepos(false);
}

/** 按指定模块加载版本列表，优先选中指定版本，否则选最新版本 */
async function loadSubsystemVersions(subsystemId, preferredVersionId) {
  subsystemVersions.value = [];
  if (!subsystemId) return;
  versionsLoading.value = true;
  try {
    subsystemVersions.value = (await fetchAppSubsystemVersions(subsystemId)) || [];
    if (
      preferredVersionId &&
      subsystemVersions.value.some((v) => v.id === preferredVersionId)
    ) {
      form.defaultAppSubsystemVersionId = preferredVersionId;
    } else {
      form.defaultAppSubsystemVersionId = subsystemVersions.value.find((v) => v.latest)?.id;
    }
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    versionsLoading.value = false;
  }
}

// ---------- 初始化与草稿回填 ----------
/** 加载暂存任务并回填表单 */
async function loadDraftTask(id) {
  draftLoading.value = true;
  try {
    const task = await fetchScanTask(id);
    if ((task.status || '').toUpperCase() !== 'DRAFT') {
      ElMessage.warning('该任务不是暂存状态，已打开编辑前的创建页');
      if (tools.value.length && !form.toolInstanceCode) {
        form.toolInstanceCode = tools.value[0].code;
        applyToolDefaults();
      }
      return;
    }
    draftId.value = task.id;
    form.taskName = task.name === '未命名草稿' ? '' : task.name || '';
    form.toolInstanceCode =
      task.toolInstanceId || tools.value[0]?.code || '';
    form.defaultProjectAssetId = task.projectAssetId;
    form.defaultAppSystemId = task.appSystemId;
    form.defaultAppSubsystemId = task.appSubsystemId;
    form.defaultAppSubsystemVersionId = task.appSubsystemVersionId;
    repo.repoType = (task.repoType || 'GIT').toUpperCase() === 'SVN' ? 'SVN' : 'GIT';
    repo.repoUrl = task.repoUrl || '';
    repo.branch = task.repoBranch || '';
    applyToolDefaults();
    if (task.repoUsername) repo.username = task.repoUsername;
    if (task.hasRepoPassword) repo.password = '******';
    if (form.defaultAppSubsystemId) {
      await loadSubsystemVersions(
        form.defaultAppSubsystemId,
        task.appSubsystemVersionId,
      );
    }
    await loadRepos(true);
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    draftLoading.value = false;
  }
}

onMounted(async () => {
  try {
    const [toolList, projList, sysList, subList] = await Promise.all([
      fetchToolInstances(),
      fetchProjects(),
      fetchAppSystems(),
      fetchAppSubsystems(),
    ]);
    tools.value = (toolList || []).filter((t) => t.status !== 'DISABLED');
    projects.value = projList || [];
    appSystems.value = sysList || [];
    appSubsystems.value = subList || [];

    // 支持 draftId（规格默认）或 taskId 参数打开草稿，并支持 toolInstanceCode 预选工具实例
    const rawId = route.query.draftId ?? route.query.taskId;
    const id = Number(Array.isArray(rawId) ? rawId[0] : rawId);
    const queryToolCode =
      typeof route.query.toolInstanceCode === 'string' ? route.query.toolInstanceCode : '';
    const matchedQueryTool = tools.value.find((t) => t.code === queryToolCode);

    if (Number.isFinite(id) && id > 0) {
      await loadDraftTask(id);
      if (matchedQueryTool && form.toolInstanceCode !== matchedQueryTool.code) {
        form.toolInstanceCode = matchedQueryTool.code;
        applyToolDefaults();
      }
    } else {
      const initialTool = matchedQueryTool || tools.value[0];
      if (initialTool) {
        form.toolInstanceCode = initialTool.code;
        applyToolDefaults();
      }
    }
  } catch (err) {
    ElMessage.error(err.message);
  }
});

// ---------- 参数构造与提交 ----------
/** 组装扫描任务 taskConfig（仓库相关参数） */
function buildTaskConfig() {
  const cfg = {};
  if (repo.branch.trim()) cfg.branch = repo.branch.trim();
  if (isSonar.value) {
    cfg.repoType = repo.repoType;
    if (repo.repoUrl.trim()) cfg.repoUrl = repo.repoUrl.trim();
    if (repo.username.trim()) cfg.username = repo.username.trim();
    if (repo.password && repo.password !== '******') cfg.password = repo.password;
  }
  return Object.keys(cfg).length ? cfg : undefined;
}

/** 组装同步拉取/预览接口参数 */
function buildSyncPayload() {
  return {
    toolInstanceCode: form.toolInstanceCode,
    taskName: form.taskName || undefined,
    defaultProjectAssetId: form.defaultProjectAssetId,
    defaultAppSystemId: form.defaultAppSystemId,
    defaultAppSubsystemId: form.defaultAppSubsystemId,
    defaultAppSubsystemVersionId: form.defaultAppSubsystemVersionId,
    taskConfig: buildTaskConfig(),
  };
}

/** 组装暂存草稿接口参数 */
function buildDraftPayload() {
  return {
    id: draftId.value || undefined,
    name: form.taskName.trim() || undefined,
    toolInstanceId: form.toolInstanceCode || null,
    projectAssetId: form.defaultProjectAssetId ?? null,
    appSystemId: form.defaultAppSystemId ?? null,
    appSubsystemId: form.defaultAppSubsystemId ?? null,
    appSubsystemVersionId: form.defaultAppSubsystemVersionId ?? null,
    repoType: isSonar.value ? repo.repoType : null,
    repoUrl: repo.repoUrl.trim() || null,
    repoBranch: repo.branch.trim() || null,
    repoUsername: repo.username.trim() || null,
    repoPassword: repo.password,
  };
}

function onSbomChange(uploadFile) {
  sbomFile.value = uploadFile.raw ?? null;
}

function onSbomRemove() {
  sbomFile.value = null;
}

/** 暂存草稿并返回任务列表 */
async function saveDraft() {
  draftSaving.value = true;
  try {
    const saved = await createScanTaskDraft(buildDraftPayload());
    draftId.value = saved.id;
    ElMessage.success('已暂存');
    router.push('/discovery/tasks');
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    draftSaving.value = false;
  }
}

/** 执行检测任务（含 Dependency-Track SBOM 上传、草稿重跑、同步拉取分支） */
async function executeTask() {
  if (!form.toolInstanceCode) {
    ElMessage.warning('请选择工具实例');
    return;
  }
  if (isDependencyTrack.value && !form.defaultAppSubsystemId) {
    ElMessage.warning('请选择系统模块');
    return;
  }
  if (isDependencyTrack.value && !sbomFile.value) {
    ElMessage.warning('请上传 SBOM 文件');
    return;
  }
  if (isDependencyTrack.value && sbomFile.value) {
    executing.value = true;
    lastResult.value = null;
    try {
      const res = await uploadDependencyTrackBom(sbomFile.value, {
        ...buildSyncPayload(),
        scanTaskId: draftId.value || undefined,
      });
      ElMessage.success('SBOM 已上传，漏洞已同步');
      lastResult.value = res;
      router.push('/discovery/tasks');
    } catch (err) {
      ElMessage.error(err.message);
    } finally {
      executing.value = false;
    }
    return;
  }
  if (isSonar.value && !repo.repoUrl.trim()) {
    ElMessage.warning('请填写 Git 或 SVN 仓库地址');
    return;
  }
  executing.value = true;
  lastResult.value = null;
  try {
    let res;
    if (draftId.value) {
      await createScanTaskDraft(buildDraftPayload());
      res = await rerunScanTask(draftId.value, {
        name: form.taskName.trim() || undefined,
        repoType: repo.repoType,
        repoUrl: repo.repoUrl.trim(),
        repoBranch: repo.branch.trim() || undefined,
        username: repo.username.trim() || undefined,
        password: repo.password && repo.password !== '******' ? repo.password : undefined,
      });
    } else {
      res = await pullSync(buildSyncPayload());
    }
    ElMessage.success(res.asyncAccepted ? '扫描任务已提交' : '同步完成');
    router.push('/discovery/tasks');
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    executing.value = false;
  }
}

/** 测试 Git/SVN 仓库连通性 */
async function testRepo() {
  if (!form.toolInstanceCode) {
    ElMessage.warning('请选择工具实例');
    return;
  }
  if (!repo.repoUrl.trim()) {
    ElMessage.warning('请填写 Git 或 SVN 仓库地址');
    return;
  }
  testingRepo.value = true;
  try {
    const res = await testRepoSync(buildSyncPayload());
    ElMessage.success(res.message || '仓库连通成功');
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    testingRepo.value = false;
  }
}
</script>

<template>
  <div class="page">
    <div class="page-topbar">
      <h1 class="page-title">{{ draftId ? '继续填写检测任务' : '发起检测任务' }}</h1>
      <div class="toolbar-actions">
        <el-button @click="router.push('/discovery/tasks')">返回任务列表</el-button>
      </div>
    </div>

    <div class="page-body">
      <div class="card">
        <el-form label-width="120px" class="sync-form">
          <el-row :gutter="32">
            <!-- 左列：任务与资产归属 -->
            <el-col :xs="24" :lg="12">
              <el-form-item label="任务名称">
                <el-input v-model="form.taskName" placeholder="可选" />
              </el-form-item>
              <el-form-item label="项目">
                <el-select
                  v-model="form.defaultProjectAssetId"
                  clearable
                  filterable
                  placeholder="可选"
                  style="width: 100%"
                  @change="onProjectChange"
                >
                  <el-option
                    v-for="p in filteredProjects"
                    :key="p.id"
                    :label="`${p.name} (${p.code})`"
                    :value="p.id"
                  />
                </el-select>
              </el-form-item>
              <el-form-item label="应用系统">
                <el-select
                  v-model="form.defaultAppSystemId"
                  clearable
                  filterable
                  placeholder="可选"
                  style="width: 100%"
                  @change="onAppSystemChange"
                >
                  <el-option
                    v-for="s in filteredAppSystems"
                    :key="s.id"
                    :label="`${s.name} (${s.code})`"
                    :value="s.id"
                  />
                </el-select>
              </el-form-item>
              <el-form-item label="系统模块">
                <el-select
                  v-model="form.defaultAppSubsystemId"
                  clearable
                  filterable
                  placeholder="可选"
                  style="width: 100%"
                  @change="onSubsystemChange"
                >
                  <el-option
                    v-for="sub in filteredSubsystems"
                    :key="sub.id"
                    :label="`${sub.name} (${sub.code})`"
                    :value="sub.id"
                  />
                </el-select>
              </el-form-item>
              <el-form-item label="系统模块版本">
                <el-select
                  v-model="form.defaultAppSubsystemVersionId"
                  clearable
                  filterable
                  placeholder="请先选择系统模块；不选则用最新版本"
                  style="width: 100%"
                  :disabled="!form.defaultAppSubsystemId"
                  :loading="versionsLoading"
                >
                  <el-option
                    v-for="v in subsystemVersions"
                    :key="v.id"
                    :label="v.latest ? `${v.version}（最新）` : v.version"
                    :value="v.id"
                  />
                </el-select>
              </el-form-item>
            </el-col>

            <!-- 右列：工具与任务配置 -->
            <el-col :xs="24" :lg="12">
              <div class="tool-section-title">工具与任务配置</div>
              <el-form-item label="工具实例">
                <el-select v-model="form.toolInstanceCode" filterable style="width: 100%">
                  <el-option
                    v-for="t in tools"
                    :key="t.code"
                    :label="`${t.name} (${t.code}) · ${t.integrationMethod || 'API_PULL'}`"
                    :value="t.code"
                  />
                </el-select>
              </el-form-item>

              <!-- Sonar 仓库配置 -->
              <template v-if="isSonar">
                <el-form-item v-if="form.defaultAppSystemId || form.defaultAppSubsystemId" label="关联仓库">
                  <div class="repo-field">
                    <el-select
                      v-model="selectedRepoKey"
                      clearable
                      filterable
                      :loading="repoLoading"
                      :placeholder="repoOptions.length ? '选择要使用的仓库' : '该应用和模块还没有维护仓库'"
                      style="width: 100%"
                      @change="onRepoOptionChange"
                    >
                      <el-option v-for="opt in repoOptions" :key="opt.key" :label="opt.label" :value="opt.key" />
                    </el-select>
                    <div class="repo-hint">
                      {{
                        repoOptions.length
                          ? '已带出该应用或模块维护的仓库。多个时可切换。地址和分支可改，只作用于本次任务。'
                          : '还没有关联仓库，请直接填写下面的地址和分支。'
                      }}
                    </div>
                  </div>
                </el-form-item>
                <el-form-item label="仓库类型">
                  <el-radio-group v-model="repo.repoType">
                    <el-radio-button value="GIT">Git</el-radio-button>
                    <el-radio-button value="SVN">SVN</el-radio-button>
                  </el-radio-group>
                </el-form-item>
                <el-form-item label="仓库地址">
                  <el-input
                    v-model="repo.repoUrl"
                    clearable
                    :placeholder="repo.repoType === 'SVN' ? 'svn://host/repo 或 http(s)://host/svn/repo' : 'https://host/org/repo.git 或本地路径'"
                  />
                </el-form-item>
                <el-form-item label="分支">
                  <el-input
                    v-model="repo.branch"
                    clearable
                    :placeholder="repo.repoType === 'SVN' ? '可选，如 trunk' : '可选，如 main'"
                  />
                </el-form-item>
                <el-form-item label="仓库账号">
                  <el-input v-model="repo.username" clearable placeholder="默认用工具实例" />
                </el-form-item>
                <el-form-item label="仓库密码">
                  <el-input
                    v-model="repo.password"
                    type="password"
                    show-password
                    clearable
                    placeholder="默认用工具实例"
                  />
                </el-form-item>
                <el-form-item
                  v-if="canAny('discovery.tasks.sync', 'discovery.sync.run', 'discovery.tools.test')"
                  label=" "
                >
                  <el-button :loading="testingRepo" @click="testRepo">连通性测试</el-button>
                </el-form-item>
              </template>

              <!-- Dependency-Track SBOM 上传 -->
              <el-form-item v-else-if="isDependencyTrack" label="上传 SBOM">
                <el-upload
                  :auto-upload="false"
                  :limit="1"
                  accept=".json,.xml,.spdx"
                  :on-change="onSbomChange"
                  :on-remove="onSbomRemove"
                >
                  <el-button>选择文件</el-button>
                  <template #tip>
                    <div class="repo-hint">
                      CycloneDX 的 JSON、XML，带具体版本号的 pom.xml，或 SPDX JSON。pom 和 SPDX 会先转成 CycloneDX 再交给 Dependency-Track。执行必须上传。已有结果请到任务列表点重新拉取。
                    </div>
                  </template>
                </el-upload>
              </el-form-item>

              <!-- 其他工具：仅分析分支 -->
              <el-form-item v-else label="分析分支">
                <el-input
                  v-model="repo.branch"
                  clearable
                  placeholder="可选，对应 Sonar 分析分支，如 main"
                />
              </el-form-item>
            </el-col>
          </el-row>

          <el-form-item class="sync-actions" label-width="0">
            <el-button
              v-if="canAny('discovery.tasks.sync', 'discovery.tasks.edit')"
              :loading="draftSaving"
              @click="saveDraft"
            >
              暂存退出
            </el-button>
            <el-button
              v-if="canAny('discovery.tasks.sync', 'discovery.sync.run') && (isSonar || isDependencyTrack)"
              type="primary"
              :loading="executing"
              @click="executeTask"
            >
              执行
            </el-button>
          </el-form-item>
        </el-form>

        <el-alert
          v-if="lastResult"
          :type="lastResult.asyncAccepted ? 'info' : 'success'"
          :closable="false"
          :title="lastResult.asyncAccepted ? '扫描任务已提交' : '同步完成'"
          :description="resultDescription"
        />
      </div>
    </div>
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
  align-items: center;
  gap: 8px;
}
.card {
  background: var(--bg-elevated);
  border-radius: 8px;
  padding: 16px;
  color: var(--el-text-color-primary);
}
.sync-form {
  width: 100%;
}
.tool-section-title {
  margin: 0 0 12px;
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-regular);
}
.sync-actions {
  margin-top: 8px;
}
.repo-field {
  width: 100%;
}
.repo-hint {
  margin-top: 6px;
  font-size: 12px;
  line-height: 1.4;
  color: var(--el-text-color-secondary);
}
</style>
