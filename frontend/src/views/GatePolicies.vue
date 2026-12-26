<script setup>
import { ref, reactive, computed, onMounted } from 'vue';
import { ElMessage, ElMessageBox } from 'element-plus';
import http from '@/api/http';
import { fetchProjects, fetchAppSystems, fetchAppSubsystems } from '@/api/asset';
import { hasPerm } from '@/stores/auth';

// 门禁管理权限：具备发现门禁管理或系统漏洞门禁策略配置权限均可管理
const canManage = computed(
  () => hasPerm('discovery.gate.manage') || hasPerm('system.vuln-config.gatePolicy'),
);

// ---------- 列表与基础数据状态 ----------
const loading = ref(false);
const saving = ref(false);
const policies = ref([]);
const projects = ref([]);
const appSystems = ref([]);
const appSubsystems = ref([]);

const dialogVisible = ref(false);
const editingId = ref(null);

// ---------- 触发日志抽屉状态 ----------
const logDrawerVisible = ref(false);
const logsLoading = ref(false);
const logs = ref([]);
const logsTotal = ref(0);
const logsPage = ref(0);
const logsSize = ref(20);
const currentPolicy = ref(null);
const logQuery = reactive({ keyword: '', range: null });
const logDrawerTitle = computed(() =>
  currentPolicy.value ? `触发日志 · ${currentPolicy.value.name}` : '触发日志',
);

// ---------- 编辑表单状态 ----------
const form = reactive({
  name: '',
  enabled: true,
  scopeType: 'ALL',
  scopeId: undefined,
  parentSystemId: undefined,
  repoUrl: '',
  repoBranch: '',
  effectiveRange: null,
  countScope: 'THIS_JOB',
  honorBaseline: true,
  honorWhitelist: true,
  failCombine: 'OR',
  failRules: [createRule()],
});

/** 按所选应用系统过滤系统模块下拉选项 */
const filteredSubsystems = computed(() =>
  form.parentSystemId
    ? appSubsystems.value.filter((s) => s.appSystemId === form.parentSystemId)
    : appSubsystems.value,
);

// 失败规则类型与文案映射
const RULE_TYPE_OPTIONS = {
  count: [
    { label: '严重级别', value: 'SEVERITY_COUNT' },
    { label: '监管漏洞', value: 'REGULATORY_COUNT' },
  ],
  regulatory: [
    { label: '监管编号包含', value: 'REGULATORY_NO_CONTAINS' },
    { label: '监管来源包含', value: 'REGULATORY_SOURCE_CONTAINS' },
  ],
  vuln: [
    { label: '名称包含', value: 'TITLE_CONTAINS' },
    { label: '编号包含', value: 'VENDOR_CONTAINS' },
    { label: 'CVE包含', value: 'CVE_CONTAINS' },
    { label: 'CNVD包含', value: 'CNVD_CONTAINS' },
    { label: 'CNNVD包含', value: 'CNNVD_CONTAINS' },
    { label: 'CWE包含', value: 'CWE_CONTAINS' },
    { label: 'GHSA包含', value: 'GHSA_CONTAINS' },
    { label: '类型包含', value: 'TYPE_CONTAINS' },
    { label: '组件包含', value: 'COMPONENT_CONTAINS' },
    { label: '位置包含', value: 'LOCATION_CONTAINS' },
    { label: '描述包含', value: 'DESC_CONTAINS' },
    { label: '指纹包含', value: 'FINGERPRINT_CONTAINS' },
  ],
};

const SEVERITY_TEXT = { CRITICAL: '严重', HIGH: '高危', MEDIUM: '中危', LOW: '低危' };

// ---------- 展示格式化辅助 ----------
function formatDateTime(value) {
  if (!value) return '—';
  const d = value instanceof Date ? value : new Date(value);
  if (Number.isNaN(d.getTime())) return String(value);
  const pad = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`;
}

function countScopeLabel(val) {
  return val === 'OPEN' ? '未关闭' : val === 'THIS_JOB' ? '本次入库' : '未处置';
}

function scopeLabel(row) {
  if (!row.scopeType) return row.scopeName || '全平台';
  const typeText =
    row.scopeType === 'PROJECT' ? '项目' : row.scopeType === 'APP_SYSTEM' ? '应用系统' : '系统模块';
  return `${typeText} · ${row.scopeName || '#' + row.scopeId}`;
}

function repoLabel(row) {
  if (!row.repoUrl && !row.repoBranch) return '不限制';
  return [row.repoUrl, row.repoBranch].filter(Boolean).join(' @ ');
}

function effectiveLabel(row) {
  if (!row.effectiveFrom && !row.effectiveTo) return '不限制';
  return `${row.effectiveFrom ? formatDateTime(row.effectiveFrom) : '…'} ~ ${row.effectiveTo ? formatDateTime(row.effectiveTo) : '…'}`;
}

function baselineWhitelistLabel(row) {
  return (
    (row.honorBaseline ? '基线' : '') +
      (row.honorBaseline && row.honorWhitelist ? '、' : '') +
      (row.honorWhitelist ? '白名单' : '') || '不关联'
  );
}

/** 规则输入框占位文案 */
function rulePlaceholder(type) {
  return (
    {
      VENDOR_CONTAINS: '第三方编号包含…',
      CVE_CONTAINS: 'CVE 包含…',
      CNVD_CONTAINS: 'CNVD 包含…',
      CNNVD_CONTAINS: 'CNNVD 包含…',
      CWE_CONTAINS: 'CWE 包含…',
      GHSA_CONTAINS: 'GHSA 包含…',
      TYPE_CONTAINS: '漏洞类型包含…',
      COMPONENT_CONTAINS: '组件名称包含…',
      LOCATION_CONTAINS: '位置包含…',
      DESC_CONTAINS: '描述包含…',
      FINGERPRINT_CONTAINS: '指纹包含…',
      REGULATORY_NO_CONTAINS: '监管编号 / 厂商编号…',
      REGULATORY_SOURCE_CONTAINS: '监管来源包含…',
    }[type] || '漏洞名称包含…'
  );
}

/** 单条失败规则的简要描述 */
function formatRule(rule) {
  const gt = rule.gt ?? 0;
  const type =
    rule.type || (rule.severities?.length ? 'SEVERITY_COUNT' : 'TITLE_CONTAINS');
  if (type === 'SEVERITY_COUNT') {
    const sevText = (rule.severities || []).map((s) => SEVERITY_TEXT[s] || s).join('/') || '级别';
    return `${sevText} > ${gt}`;
  }
  if (type === 'REGULATORY_COUNT') return `监管漏洞 > ${gt}`;
  const shortMap = {
    TITLE_CONTAINS: '名称包含',
    VENDOR_CONTAINS: '编号包含',
    CVE_CONTAINS: 'CVE包含',
    CNVD_CONTAINS: 'CNVD包含',
    CNNVD_CONTAINS: 'CNNVD包含',
    CWE_CONTAINS: 'CWE包含',
    GHSA_CONTAINS: 'GHSA包含',
    TYPE_CONTAINS: '类型包含',
    COMPONENT_CONTAINS: '组件包含',
    LOCATION_CONTAINS: '位置包含',
    DESC_CONTAINS: '描述包含',
    FINGERPRINT_CONTAINS: '指纹包含',
    REGULATORY_NO_CONTAINS: '监管编号包含',
    REGULATORY_SOURCE_CONTAINS: '监管来源包含',
  };
  return `${shortMap[type] || type}「${rule.value || ''}」> ${gt}`;
}

function rulesSummary(row) {
  const parts = (row.failRules || []).map(formatRule);
  return parts.length ? parts.join(row.failCombine === 'AND' ? ' 且 ' : ' 或 ') : '—';
}

// ---------- 规则编辑操作 ----------
function createRule() {
  return { type: 'SEVERITY_COUNT', severities: ['CRITICAL'], value: '', gt: 0 };
}

function isCountRule(type) {
  return type === 'SEVERITY_COUNT' || type === 'REGULATORY_COUNT';
}

function addRule() {
  form.failRules.push({ type: 'TITLE_CONTAINS', severities: [], value: '', gt: 0 });
}

/** 规则类型切换时清理不适用字段 */
function onRuleTypeChange(rule) {
  if (rule.type === 'SEVERITY_COUNT') {
    if (!rule.severities.length) rule.severities = ['CRITICAL'];
    rule.value = '';
  } else if (rule.type === 'REGULATORY_COUNT') {
    rule.severities = [];
    rule.value = '';
  } else {
    rule.severities = [];
  }
}

/** 给后端的时间字符串补 +08:00 时区偏移（若尚未携带时区） */
function withTimeZone(val) {
  if (!val) return null;
  return val.includes('+') || val.endsWith('Z') ? val : `${val}+08:00`;
}

function normalizeRule(rule) {
  return {
    type: rule.type || (rule.severities?.length ? 'SEVERITY_COUNT' : 'TITLE_CONTAINS'),
    severities: [...(rule.severities || [])],
    value: rule.value || '',
    gt: rule.gt ?? 0,
  };
}

function resetForm() {
  Object.assign(form, {
    name: '',
    enabled: true,
    scopeType: 'ALL',
    scopeId: undefined,
    parentSystemId: undefined,
    repoUrl: '',
    repoBranch: '',
    effectiveRange: null,
    countScope: 'THIS_JOB',
    honorBaseline: true,
    honorWhitelist: true,
    failCombine: 'OR',
    failRules: [createRule()],
  });
}

function onScopeTypeChange() {
  form.scopeId = undefined;
  form.parentSystemId = undefined;
}

function openCreateDialog() {
  editingId.value = null;
  resetForm();
  dialogVisible.value = true;
}

function openEditDialog(row) {
  editingId.value = row.id;
  Object.assign(form, {
    name: row.name,
    enabled: !!row.enabled,
    scopeType: row.scopeType || 'ALL',
    scopeId: row.scopeId ?? undefined,
    repoUrl: row.repoUrl || '',
    repoBranch: row.repoBranch || '',
    countScope: row.countScope || 'THIS_JOB',
    honorBaseline: row.honorBaseline !== false,
    honorWhitelist: row.honorWhitelist !== false,
    failCombine: row.failCombine === 'AND' ? 'AND' : 'OR',
    failRules: row.failRules?.length ? row.failRules.map(normalizeRule) : [createRule()],
  });
  const from = row.effectiveFrom ? row.effectiveFrom.slice(0, 19) : '';
  const to = row.effectiveTo ? row.effectiveTo.slice(0, 19) : '';
  form.effectiveRange = from && to ? [from, to] : null;
  if (form.scopeType === 'APP_SUBSYSTEM' && form.scopeId) {
    form.parentSystemId = appSubsystems.value.find((s) => s.id === form.scopeId)?.appSystemId;
  } else {
    form.parentSystemId = undefined;
  }
  dialogVisible.value = true;
}

/** 过滤出填写完整有效的规则 */
function collectValidRules() {
  return form.failRules.filter((rule) => {
    if (rule.type === 'SEVERITY_COUNT') return rule.severities.length > 0;
    if (rule.type === 'REGULATORY_COUNT') return true;
    return !!rule.value.trim();
  });
}

// ---------- 接口调用 ----------
/** 加载策略列表及项目/系统/模块基础数据 */
async function loadAll() {
  loading.value = true;
  try {
    const [policyList, projectList, systemList, subsystemList] = await Promise.all([
      http.get('/system/task-gate-policies'),
      fetchProjects(),
      fetchAppSystems(),
      fetchAppSubsystems(),
    ]);
    policies.value = policyList || [];
    projects.value = projectList || [];
    appSystems.value = systemList || [];
    appSubsystems.value = subsystemList || [];
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    loading.value = false;
  }
}

async function savePolicy() {
  if (!form.name.trim()) {
    ElMessage.warning('请填写策略名称');
    return;
  }
  if (form.scopeType !== 'ALL' && !form.scopeId) {
    ElMessage.warning('请选择生效范围');
    return;
  }
  const validRules = collectValidRules();
  if (!validRules.length) {
    ElMessage.warning('请至少配置一条有效的漏洞策略条件');
    return;
  }
  const payload = {
    name: form.name.trim(),
    enabled: form.enabled,
    scopeType: form.scopeType === 'ALL' ? null : form.scopeType,
    scopeId: form.scopeType === 'ALL' ? null : form.scopeId,
    repoUrl: form.repoUrl.trim() || null,
    repoBranch: form.repoBranch.trim() || null,
    effectiveFrom: withTimeZone(form.effectiveRange?.[0]),
    effectiveTo: withTimeZone(form.effectiveRange?.[1]),
    countScope: form.countScope,
    honorBaseline: form.honorBaseline,
    honorWhitelist: form.honorWhitelist,
    failCombine: form.failCombine,
    failRules: validRules.map((r) => ({
      type: r.type,
      severities: r.type === 'SEVERITY_COUNT' ? r.severities : undefined,
      value: isCountRule(r.type) ? undefined : r.value.trim(),
      gt: r.gt,
    })),
  };
  saving.value = true;
  try {
    if (editingId.value) {
      await http.put(`/system/task-gate-policies/${editingId.value}`, payload);
    } else {
      await http.post('/system/task-gate-policies', payload);
    }
    ElMessage.success('已保存');
    dialogVisible.value = false;
    await loadAll();
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    saving.value = false;
  }
}

async function removePolicy(row) {
  try {
    await ElMessageBox.confirm(
      `删除策略「${row.name}」？不影响已评过的任务结论。`,
      '删除确认',
      { type: 'warning' },
    );
  } catch {
    return;
  }
  try {
    await http.delete(`/system/task-gate-policies/${row.id}`);
    ElMessage.success('已删除');
    await loadAll();
  } catch (err) {
    ElMessage.error(err.message);
  }
}

// ---------- 触发日志 ----------
async function openLogs(row) {
  currentPolicy.value = row;
  logsPage.value = 0;
  logQuery.keyword = '';
  logQuery.range = null;
  logDrawerVisible.value = true;
  await loadLogs();
}

function searchLogs() {
  logsPage.value = 0;
  loadLogs();
}

function resetLogQuery() {
  logQuery.keyword = '';
  logQuery.range = null;
  logsPage.value = 0;
  loadLogs();
}

async function loadLogs() {
  if (!currentPolicy.value) return;
  logsLoading.value = true;
  try {
    const res = await http.get(`/system/task-gate-policies/${currentPolicy.value.id}/triggers`, {
      params: {
        page: logsPage.value,
        size: logsSize.value,
        keyword: logQuery.keyword.trim() || undefined,
        from: withTimeZone(logQuery.range?.[0]) || undefined,
        to: withTimeZone(logQuery.range?.[1]) || undefined,
      },
    });
    logs.value = res.content || [];
    logsTotal.value = res.totalElements || 0;
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    logsLoading.value = false;
  }
}

onMounted(loadAll);
</script>

<template>
  <div class="page">
    <div class="page-topbar">
      <h1 class="page-title">任务门禁</h1>
      <el-button v-if="canManage" type="primary" @click="openCreateDialog">新建策略</el-button>
    </div>

    <div v-loading="loading" class="page-body">
      <div class="card">
        <div class="card-head">
          <span class="card-title">
            策略列表
            <el-popover placement="bottom-start" width="460" trigger="hover">
              <template #reference>
                <button type="button" class="help-btn" aria-label="任务门禁说明">
                  <el-icon size="16"><QuestionFilled /></el-icon>
                </button>
              </template>
              <div class="help-pop">
                入库后评估启用中的策略。未命中或未触发失败条件则通过。
                漏洞策略可按严重级别、监管命中条数，或标题 / CVE / CNVD / CWE / 组件等字段包含条件计数。
              </div>
            </el-popover>
          </span>
        </div>

        <el-table :data="policies" stripe border size="small">
          <el-table-column prop="name" label="名称" min-width="140" show-overflow-tooltip />
          <el-table-column label="启用" width="70">
            <template #default="{ row }">{{ row.enabled ? '是' : '否' }}</template>
          </el-table-column>
          <el-table-column label="范围" min-width="160" show-overflow-tooltip>
            <template #default="{ row }">{{ scopeLabel(row) }}</template>
          </el-table-column>
          <el-table-column label="仓库/分支" min-width="140" show-overflow-tooltip>
            <template #default="{ row }">{{ repoLabel(row) }}</template>
          </el-table-column>
          <el-table-column label="数据源" width="100">
            <template #default="{ row }">{{ countScopeLabel(row.countScope) }}</template>
          </el-table-column>
          <el-table-column label="漏洞策略" min-width="220" show-overflow-tooltip>
            <template #default="{ row }">{{ rulesSummary(row) }}</template>
          </el-table-column>
          <el-table-column label="基线/白名单" width="120">
            <template #default="{ row }">{{ baselineWhitelistLabel(row) }}</template>
          </el-table-column>
          <el-table-column label="生效时间" min-width="200" show-overflow-tooltip>
            <template #default="{ row }">{{ effectiveLabel(row) }}</template>
          </el-table-column>
          <el-table-column label="触发次数" width="100" align="center">
            <template #default="{ row }">
              <el-button link type="primary" @click="openLogs(row)">{{ row.triggerCount ?? 0 }}</el-button>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="180" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openLogs(row)">日志</el-button>
              <el-button v-if="canManage" link type="primary" @click="openEditDialog(row)">编辑</el-button>
              <el-button v-if="canManage" link type="danger" @click="removePolicy(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <p v-if="!policies.length" class="hint">暂无策略</p>
      </div>
    </div>

    <!-- 新建 / 编辑门禁策略弹窗 -->
    <el-dialog
      v-model="dialogVisible"
      :title="editingId ? '编辑门禁策略' : '新建门禁策略'"
      width="800px"
      destroy-on-close
    >
      <el-form label-width="120px">
        <el-form-item label="名称" required>
          <el-input v-model="form.name" placeholder="策略名称" />
        </el-form-item>
        <el-form-item label="启用">
          <el-switch v-model="form.enabled" />
        </el-form-item>
        <el-form-item label="生效范围" required>
          <el-select v-model="form.scopeType" style="width: 100%" @change="onScopeTypeChange">
            <el-option label="全平台" value="ALL" />
            <el-option label="项目" value="PROJECT" />
            <el-option label="应用系统" value="APP_SYSTEM" />
            <el-option label="系统模块" value="APP_SUBSYSTEM" />
          </el-select>
        </el-form-item>

        <el-form-item v-if="form.scopeType === 'PROJECT'" label="项目" required>
          <el-select v-model="form.scopeId" filterable placeholder="请选择项目" style="width: 100%">
            <el-option v-for="p in projects" :key="p.id" :label="p.name" :value="p.id" />
          </el-select>
        </el-form-item>

        <el-form-item v-if="form.scopeType === 'APP_SYSTEM'" label="应用系统" required>
          <el-select v-model="form.scopeId" filterable placeholder="请选择应用系统" style="width: 100%">
            <el-option v-for="s in appSystems" :key="s.id" :label="s.name" :value="s.id" />
          </el-select>
        </el-form-item>

        <template v-if="form.scopeType === 'APP_SUBSYSTEM'">
          <el-form-item label="应用系统">
            <el-select
              v-model="form.parentSystemId"
              filterable
              clearable
              placeholder="先选系统（可筛选模块）"
              style="width: 100%"
              @change="form.scopeId = undefined"
            >
              <el-option v-for="s in appSystems" :key="s.id" :label="s.name" :value="s.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="系统模块" required>
            <el-select v-model="form.scopeId" filterable placeholder="请选择系统模块" style="width: 100%">
              <el-option v-for="s in filteredSubsystems" :key="s.id" :label="s.name" :value="s.id" />
            </el-select>
          </el-form-item>
        </template>

        <el-form-item label="仓库地址">
          <el-input v-model="form.repoUrl" placeholder="可选，空则不限制" />
        </el-form-item>
        <el-form-item label="分支">
          <el-input v-model="form.repoBranch" placeholder="可选，空则不限制" />
        </el-form-item>
        <el-form-item label="生效时间">
          <el-date-picker
            v-model="form.effectiveRange"
            type="datetimerange"
            range-separator="至"
            start-placeholder="开始"
            end-placeholder="结束"
            value-format="YYYY-MM-DDTHH:mm:ss"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="数据源" required>
          <el-select v-model="form.countScope" style="width: 100%">
            <el-option label="本次入库" value="THIS_JOB" />
            <el-option label="未处置" value="PENDING" />
            <el-option label="未关闭" value="OPEN" />
          </el-select>
        </el-form-item>
        <el-form-item label="关联基线">
          <el-switch v-model="form.honorBaseline" />
        </el-form-item>
        <el-form-item label="关联白名单">
          <el-switch v-model="form.honorWhitelist" />
        </el-form-item>
        <el-form-item label="条件关系" required>
          <el-radio-group v-model="form.failCombine">
            <el-radio value="OR">或（任一命中即不通过）</el-radio>
            <el-radio value="AND">与（全部命中才不通过）</el-radio>
          </el-radio-group>
        </el-form-item>

        <el-form-item label="漏洞策略" required>
          <div class="fail-rules">
            <div v-for="(rule, idx) in form.failRules" :key="idx" class="fail-rule-block">
              <div v-if="idx > 0" class="combine-chip">{{ form.failCombine === 'AND' ? '且' : '或' }}</div>
              <div class="fail-rule-row">
                <el-select v-model="rule.type" style="width: 168px" @change="onRuleTypeChange(rule)">
                  <el-option-group label="计数">
                    <el-option v-for="opt in RULE_TYPE_OPTIONS.count" :key="opt.value" :label="opt.label" :value="opt.value" />
                  </el-option-group>
                  <el-option-group label="监管字段">
                    <el-option v-for="opt in RULE_TYPE_OPTIONS.regulatory" :key="opt.value" :label="opt.label" :value="opt.value" />
                  </el-option-group>
                  <el-option-group label="漏洞字段">
                    <el-option v-for="opt in RULE_TYPE_OPTIONS.vuln" :key="opt.value" :label="opt.label" :value="opt.value" />
                  </el-option-group>
                </el-select>

                <el-checkbox-group v-if="rule.type === 'SEVERITY_COUNT'" v-model="rule.severities">
                  <el-checkbox value="CRITICAL">严重</el-checkbox>
                  <el-checkbox value="HIGH">高危</el-checkbox>
                  <el-checkbox value="MEDIUM">中危</el-checkbox>
                  <el-checkbox value="LOW">低危</el-checkbox>
                </el-checkbox-group>
                <span v-else-if="rule.type === 'REGULATORY_COUNT'" class="fail-hint">已命中监管台账</span>
                <el-input v-else v-model="rule.value" :placeholder="rulePlaceholder(rule.type)" style="width: 200px" />

                <span class="fail-gt">大于</span>
                <el-input-number
                  v-model="rule.gt"
                  :min="0"
                  :step="1"
                  controls-position="right"
                  style="width: 110px"
                />
                <el-button
                  link
                  type="danger"
                  :disabled="form.failRules.length <= 1"
                  @click="form.failRules.splice(idx, 1)"
                >
                  删除
                </el-button>
              </div>
            </div>
            <div>
              <el-button size="small" @click="addRule">添加条件</el-button>
            </div>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="savePolicy">保存</el-button>
      </template>
    </el-dialog>

    <!-- 触发日志抽屉 -->
    <el-drawer
      v-model="logDrawerVisible"
      :title="logDrawerTitle"
      direction="rtl"
      size="80%"
      destroy-on-close
      class="log-drawer"
    >
      <div class="log-drawer-body">
        <el-form class="log-query" inline @submit.prevent="searchLogs">
          <el-form-item label="关键词">
            <el-input
              v-model="logQuery.keyword"
              clearable
              placeholder="任务名称 / ID / 规则"
              style="width: 240px"
              @keyup.enter="searchLogs"
            />
          </el-form-item>
          <el-form-item label="触发时间">
            <el-date-picker
              v-model="logQuery.range"
              type="datetimerange"
              range-separator="至"
              start-placeholder="开始"
              end-placeholder="结束"
              value-format="YYYY-MM-DDTHH:mm:ss"
              style="width: 360px"
            />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="searchLogs">查询</el-button>
            <el-button @click="resetLogQuery">重置</el-button>
          </el-form-item>
        </el-form>

        <el-table v-loading="logsLoading" :data="logs" stripe border size="small" height="100%" class="log-table">
          <el-table-column label="触发时间" width="180">
            <template #default="{ row }">{{ formatDateTime(row.triggeredAt) }}</template>
          </el-table-column>
          <el-table-column label="任务" min-width="220" show-overflow-tooltip>
            <template #default="{ row }">
              {{ row.scanTaskId ? `#${row.scanTaskId} · ${row.taskName || '未命名'}` : row.taskName || '—' }}
            </template>
          </el-table-column>
          <el-table-column label="结果" width="90">
            <template #default>
              <el-tag type="danger" size="small" effect="plain">不通过</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="命中条数" width="90" align="center">
            <template #default="{ row }">{{ row.hitCount ?? 0 }}</template>
          </el-table-column>
          <el-table-column label="数据源" width="90">
            <template #default="{ row }">{{ countScopeLabel(row.countScope) }}</template>
          </el-table-column>
          <el-table-column label="触发规则" min-width="280" show-overflow-tooltip>
            <template #default="{ row }">{{ row.reason || '—' }}</template>
          </el-table-column>
        </el-table>

        <div class="pager-bar">
          <el-pagination
            background
            layout="total, sizes, prev, pager, next, jumper"
            :total="logsTotal"
            :page-size="logsSize"
            :current-page="logsPage + 1"
            :page-sizes="[10, 20, 50, 100]"
            @current-change="(p) => { logsPage = p - 1; loadLogs(); }"
            @size-change="(s) => { logsSize = s; logsPage = 0; loadLogs(); }"
          />
        </div>
      </div>
    </el-drawer>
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
.card {
  background: var(--bg-elevated);
  border-radius: 8px;
  padding: 16px;
  color: var(--el-text-color-primary);
}
.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 12px;
}
.card-title {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-weight: 600;
}
.help-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 0;
  border: none;
  background: transparent;
  color: var(--el-text-color-secondary);
  cursor: help;
  line-height: 1;
}
.help-btn:hover {
  color: var(--el-color-primary);
}
.help-pop {
  font-size: 13px;
  line-height: 1.55;
  color: var(--el-text-color-regular);
}
.hint {
  margin: 12px 0 0;
  color: #6b7280;
  font-size: 13px;
  line-height: 1.5;
}
.fail-rules {
  display: flex;
  flex-direction: column;
  gap: 8px;
  width: 100%;
}
.fail-rule-block {
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.combine-chip {
  font-size: 12px;
  color: var(--el-color-primary);
  padding-left: 4px;
}
.fail-rule-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}
.fail-gt {
  color: var(--el-text-color-regular);
  font-size: 13px;
}
.fail-hint {
  color: var(--el-text-color-secondary);
  font-size: 13px;
}
.pager-bar {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
  flex-shrink: 0;
}
.log-drawer-body {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
}
.log-query {
  margin-bottom: 4px;
  flex-shrink: 0;
}
.log-query :deep(.el-form-item) {
  margin-bottom: 12px;
}
.log-table {
  flex: 1;
  min-height: 0;
}
.log-drawer :deep(.el-drawer__body) {
  display: flex;
  flex-direction: column;
  overflow: hidden;
  padding-top: 8px;
}
</style>
