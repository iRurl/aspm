<template>
  <div class="page">
    <!-- 页面标题与新建入口 -->
    <div class="page-header">
      <h2 class="page-title">流程管理</h2>
      <el-button v-if="canCreate" type="primary" @click="openCreateWorkflow">新建流程</el-button>
    </div>

    <!-- 功能页签 -->
    <el-tabs v-model="activeTab" class="wf-tabs">
      <el-tab-pane label="流程列表" name="flows" />
      <el-tab-pane label="阶段与流转" name="design" :disabled="!selectedWorkflowId" />
      <el-tab-pane label="版本" name="versions" :disabled="!selectedWorkflowId" />
      <el-tab-pane label="绑定规则" name="rules" />
    </el-tabs>

    <!-- 当前选中流程概要 -->
    <p v-if="currentWorkflow" class="ctx-line">
      当前流程：<strong>{{ currentWorkflow.name }}</strong>
      · 已发布：{{ currentWorkflow.publishedVersionNo != null ? `v${currentWorkflow.publishedVersionNo}` : '—' }}
      · 草稿：{{ currentWorkflow.draftVersionNo != null ? `v${currentWorkflow.draftVersionNo}` : '—' }}
      · 允许流转附件：{{ currentWorkflow.allowTransitionAttachment ? '是' : '否' }}
    </p>

    <!-- 流程列表 -->
    <div v-show="activeTab === 'flows'" v-loading="workflowsLoading" class="card">
      <el-table :data="workflows" stripe>
        <el-table-column prop="name" label="名称" min-width="160" />
        <el-table-column label="已发布版本" width="110">
          <template #default="{ row }">
            {{ row.publishedVersionNo != null ? `v${row.publishedVersionNo}` : '—' }}
          </template>
        </el-table-column>
        <el-table-column prop="stageCount" label="阶段数" width="90" />
        <el-table-column label="默认" width="80">
          <template #default="{ row }">{{ row.isDefault ? '是' : '—' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">{{ row.enabled ? '启用' : '停用' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="248" fixed="right">
          <template #default="{ row }">
            <div class="ops">
              <el-button link type="primary" @click="viewWorkflow(row)">查看</el-button>
              <el-button link type="primary" @click="designWorkflow(row)">设计</el-button>
              <el-button v-if="canEdit" link type="primary" @click="openEditWorkflow(row)">编辑</el-button>
              <el-button v-if="canDelete" link type="danger" @click="deleteWorkflow(row)">删除</el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 阶段与流转设计 -->
    <div v-show="activeTab === 'design'" v-loading="detailLoading">
      <!-- 版本预览 -->
      <div class="card preview-card">
        <div class="preview-head">
          <div>
            <strong>{{ detailTitle }}</strong>
            <span class="muted"> · {{ isReadonly ? '只读查看' : '可编辑草稿' }}</span>
          </div>
          <el-radio-group
            v-if="hasPublishedAndDraft"
            v-model="viewMode"
            size="small"
            @change="handleViewModeChange"
          >
            <el-radio-button value="published">
              已发布{{ currentWorkflow?.publishedVersionNo != null ? ` v${currentWorkflow.publishedVersionNo}` : '' }}
            </el-radio-button>
            <el-radio-button value="draft">
              草稿{{ currentWorkflow?.draftVersionNo != null ? ` v${currentWorkflow.draftVersionNo}` : '' }}
            </el-radio-button>
          </el-radio-group>
        </div>

        <el-alert
          v-if="isReadonly"
          class="preview-alert"
          type="info"
          :closable="false"
          show-icon
          :title="readonlyReason"
        />

        <el-steps
          v-if="sortedStages.length"
          :active="Math.max(sortedStages.length - 1, 0)"
          align-center
          class="flow-preview-steps"
        >
          <el-step
            v-for="stage in sortedStages"
            :key="stage.code"
            :title="stage.name || stage.code"
            :description="stageTypeLabel(stage.type)"
          />
        </el-steps>
        <el-empty v-else description="该版本暂无阶段" :image-size="48" />

        <ul v-if="transitions.length" class="edge-preview">
          <li v-for="(edge, index) in transitions" :key="index">
            <span>{{ stageName(edge.from) }} → {{ stageName(edge.to) }}</span>
            <el-tag size="small" effect="plain">{{ transitionTypeLabel(edge.type) }}</el-tag>
            <el-tag size="small" effect="plain">{{ triggerLabel(edge.trigger) }}</el-tag>
            <el-tag v-if="edge.approvalRequired" size="small" type="warning" effect="plain">需审批</el-tag>
            <span class="muted">{{ edgePermissionSummary(edge) }}</span>
          </li>
        </ul>

        <div v-if="isReadonly && canEdit && currentVersion" class="preview-actions">
          <el-button type="primary" plain size="small" @click="forkDraft(currentVersion)">
            基于此版本新建草稿
          </el-button>
        </div>
      </div>

      <div class="design-grid">
        <!-- 阶段编辑表 -->
        <div class="card">
          <div class="card-head">
            <span>阶段</span>
            <div v-if="!isReadonly && canEdit" class="card-head-actions">
              <el-button size="small" @click="fillSample">填入完整示例</el-button>
              <el-button size="small" @click="addStage">+ 新增阶段</el-button>
            </div>
          </div>
          <el-table :data="stages" size="small" stripe>
            <el-table-column label="序" width="70">
              <template #default="{ row }">
                <el-input-number
                  v-model="row.sortOrder"
                  :min="1"
                  :controls="false"
                  size="small"
                  style="width: 56px"
                  :disabled="isReadonly"
                />
              </template>
            </el-table-column>
            <el-table-column label="编码" width="120">
              <template #default="{ row }">
                <el-input v-model="row.code" size="small" :disabled="isReadonly" />
              </template>
            </el-table-column>
            <el-table-column label="阶段" min-width="120">
              <template #default="{ row }">
                <el-input v-model="row.name" size="small" :disabled="isReadonly" />
              </template>
            </el-table-column>
            <el-table-column label="类型" width="140">
              <template #default="{ row }">
                <el-select v-model="row.type" size="small" style="width: 100%" :disabled="isReadonly">
                  <el-option v-for="item in STAGE_TYPES" :key="item.value" :label="item.label" :value="item.value" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="允许转派" width="100">
              <template #default="{ row }">
                <el-switch v-model="row.allowReassign" size="small" :disabled="isReadonly" />
              </template>
            </el-table-column>
            <el-table-column v-if="!isReadonly" label="" width="60">
              <template #default="{ $index }">
                <el-button v-if="canEdit" link type="danger" @click="stages.splice($index, 1)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>

        <!-- 流转边编辑表 -->
        <div class="card">
          <div class="card-head">
            <span>流转边</span>
            <el-button v-if="!isReadonly && canEdit" size="small" @click="addTransition">+ 新增流转</el-button>
          </div>
          <p class="muted tight">允许角色为空则不限制；开启审批须配置审批人。</p>
          <el-table :data="transitions" size="small" stripe>
            <el-table-column label="源" width="130" fixed="left">
              <template #default="{ row }">
                <el-select v-model="row.from" size="small" filterable style="width: 100%" :disabled="isReadonly">
                  <el-option v-for="s in stages" :key="s.code" :label="stageOptionLabel(s)" :value="s.code" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="目标" width="130" fixed="left">
              <template #default="{ row }">
                <el-select v-model="row.to" size="small" filterable style="width: 100%" :disabled="isReadonly">
                  <el-option v-for="s in stages" :key="s.code" :label="stageOptionLabel(s)" :value="s.code" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="类型" width="90">
              <template #default="{ row }">
                <el-select v-model="row.type" size="small" style="width: 100%" :disabled="isReadonly">
                  <el-option v-for="item in TRANSITION_TYPES" :key="item.value" :label="item.label" :value="item.value" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="触发" width="110">
              <template #default="{ row }">
                <el-select v-model="row.trigger" size="small" style="width: 100%" :disabled="isReadonly">
                  <el-option v-for="item in TRIGGER_TYPES" :key="item.value" :label="item.label" :value="item.value" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="允许角色" min-width="180">
              <template #default="{ row }">
                <el-select
                  v-model="row.allowedRoleCodes"
                  multiple
                  collapse-tags
                  collapse-tags-tooltip
                  clearable
                  filterable
                  size="small"
                  placeholder="不限制"
                  style="width: 100%"
                  :disabled="isReadonly"
                >
                  <el-option v-for="r in roles" :key="r.code" :label="r.name" :value="r.code" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="审批" width="64">
              <template #default="{ row }">
                <el-switch v-model="row.approvalRequired" size="small" :disabled="isReadonly" />
              </template>
            </el-table-column>
            <el-table-column label="审批模式" width="100">
              <template #default="{ row }">
                <el-select
                  v-model="row.approvalMode"
                  size="small"
                  :disabled="isReadonly || !row.approvalRequired"
                  style="width: 100%"
                >
                  <el-option label="或签" value="ANY" />
                  <el-option label="会签" value="ALL" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="审批角色" min-width="160">
              <template #default="{ row }">
                <el-select
                  v-model="row.approverRoleCodes"
                  multiple
                  collapse-tags
                  collapse-tags-tooltip
                  clearable
                  filterable
                  size="small"
                  :disabled="isReadonly || !row.approvalRequired"
                  placeholder="—"
                  style="width: 100%"
                >
                  <el-option v-for="r in roles" :key="r.code" :label="r.name" :value="r.code" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="审批用户" min-width="160">
              <template #default="{ row }">
                <el-select
                  v-model="row.approverUserIds"
                  multiple
                  collapse-tags
                  collapse-tags-tooltip
                  clearable
                  filterable
                  size="small"
                  :disabled="isReadonly || !row.approvalRequired"
                  placeholder="—"
                  style="width: 100%"
                >
                  <el-option v-for="u in users" :key="u.id" :label="formatUserLabel(u)" :value="u.id" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="条件" min-width="90">
              <template #default="{ row }">
                <el-input v-model="row.condition" size="small" placeholder="—" :disabled="isReadonly" />
              </template>
            </el-table-column>
            <el-table-column label="备注" width="96">
              <template #default="{ row }">
                <el-select v-model="row.remarkRequired" size="small" style="width: 100%" :disabled="isReadonly">
                  <el-option v-for="item in REQUIREMENT_OPTIONS" :key="item" :label="requirementLabel(item)" :value="item" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="附件" width="96">
              <template #default="{ row }">
                <el-select v-model="row.attachmentRequired" size="small" style="width: 100%" :disabled="isReadonly">
                  <el-option v-for="item in REQUIREMENT_OPTIONS" :key="item" :label="requirementLabel(item)" :value="item" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column v-if="!isReadonly" label="" width="64" fixed="right">
              <template #default="{ $index }">
                <el-button v-if="canEdit" link type="danger" @click="transitions.splice($index, 1)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </div>

      <!-- 保存草稿操作栏 -->
      <div v-if="!isReadonly && canEdit" class="design-actions">
        <span class="design-actions-hint">改阶段/流转后先保存草稿，再到「版本」里发布才会生效。</span>
        <el-button type="primary" :loading="savingDraft" @click="saveDraft">保存草稿</el-button>
      </div>
    </div>

    <!-- 版本列表 -->
    <div v-show="activeTab === 'versions'" v-loading="versionsLoading" class="card">
      <el-table :data="versions" stripe>
        <el-table-column label="版本" width="90">
          <template #default="{ row }">v{{ row.versionNo }}</template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }">{{ versionStatusLabel(row.status) }}</template>
        </el-table-column>
        <el-table-column label="发布时间" min-width="160">
          <template #default="{ row }">{{ formatDateTime(row.publishedAt) }}</template>
        </el-table-column>
        <el-table-column prop="stageCount" label="阶段数" width="90" />
        <el-table-column label="操作" min-width="240">
          <template #default="{ row }">
            <div class="ops">
              <el-button link type="primary" @click="viewVersion(row)">查看</el-button>
              <el-button v-if="row.status === 'DRAFT' && canEdit" link type="primary" @click="continueEditDraft(row)">
                继续编辑
              </el-button>
              <el-button
                v-if="row.status === 'DRAFT' && canPublish"
                link
                type="primary"
                @click="publishVersion(row)"
              >
                发布
              </el-button>
              <el-button v-if="row.status !== 'DRAFT' && canEdit" link type="primary" @click="forkDraft(row)">
                基于新建草稿
              </el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 绑定规则 -->
    <div v-show="activeTab === 'rules'" v-loading="rulesLoading" class="card">
      <div class="rules-toolbar">
        <span class="muted">按工具类型 / 部门绑定</span>
        <el-button v-if="canManageRules" type="primary" @click="openCreateRule">新建绑定规则</el-button>
      </div>
      <el-table :data="bindingRules" stripe>
        <el-table-column prop="name" label="规则" min-width="140" />
        <el-table-column label="工具类型" width="140">
          <template #default="{ row }">{{ toolTypeLabel(row.toolTypeCode) }}</template>
        </el-table-column>
        <el-table-column label="部门" width="140">
          <template #default="{ row }">{{ row.orgUnitName || '（不限）' }}</template>
        </el-table-column>
        <el-table-column prop="workflowName" label="流程" min-width="140" />
        <el-table-column prop="priority" label="优先级" width="90" />
        <el-table-column label="状态" width="80">
          <template #default="{ row }">{{ row.enabled ? '启用' : '停用' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <div class="ops">
              <el-button v-if="canManageRules" link type="primary" @click="openEditRule(row)">编辑</el-button>
              <el-button v-if="canManageRules" link type="danger" @click="deleteRule(row)">删除</el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 新建/编辑流程弹窗 -->
    <el-dialog v-model="workflowDialogVisible" :title="editingWorkflow ? '编辑流程' : '新建流程'" width="480px" destroy-on-close>
      <el-form label-position="top">
        <el-form-item v-if="!editingWorkflow" label="流程编码" required>
          <el-input v-model="workflowForm.code" placeholder="如 STD_DISPOSITION" />
        </el-form-item>
        <el-form-item label="流程名称" required>
          <el-input v-model="workflowForm.name" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="workflowForm.description" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item label="启用">
          <el-switch v-model="workflowForm.enabled" />
        </el-form-item>
        <el-form-item label="设为默认流程">
          <el-switch v-model="workflowForm.isDefault" />
        </el-form-item>
        <el-form-item label="允许流转附件">
          <el-switch v-model="workflowForm.allowTransitionAttachment" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="workflowDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingWorkflow" @click="saveWorkflow">保存</el-button>
      </template>
    </el-dialog>

    <!-- 新建/编辑绑定规则弹窗 -->
    <el-dialog v-model="ruleDialogVisible" :title="editingRule ? '编辑绑定规则' : '新建绑定规则'" width="480px" destroy-on-close>
      <el-form label-position="top">
        <el-form-item label="规则名称" required>
          <el-input v-model="ruleForm.name" />
        </el-form-item>
        <el-form-item label="工具类型">
          <el-select v-model="ruleForm.toolTypeCode" clearable placeholder="不限" style="width: 100%">
            <el-option v-for="item in toolTypes" :key="item.code" :label="item.name" :value="item.code" />
          </el-select>
        </el-form-item>
        <el-form-item label="部门">
          <el-select v-model="ruleForm.orgUnitId" clearable filterable placeholder="不限" style="width: 100%">
            <el-option v-for="org in orgUnits" :key="org.id" :label="org.name" :value="org.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="流程" required>
          <el-select v-model="ruleForm.workflowId" style="width: 100%">
            <el-option v-for="wf in workflows" :key="wf.id" :label="wf.name" :value="wf.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="优先级（越小越优先）">
          <el-input-number v-model="ruleForm.priority" :min="1" :max="9999" />
        </el-form-item>
        <el-form-item label="启用">
          <el-switch v-model="ruleForm.enabled" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="ruleDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingRule" @click="saveRule">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue';
import { ElMessage, ElMessageBox } from 'element-plus';
import http from '@/api/http';
import { fetchSourceTypes } from '@/api/asset';
import { hasPerm } from '@/stores/auth';

// 阶段与流转的字典选项
const STAGE_TYPES = [
  { value: 'INITIAL', label: '初始' },
  { value: 'IN_PROGRESS', label: '处理中' },
  { value: 'TERMINAL', label: '终态' },
  { value: 'ABNORMAL_TERMINAL', label: '异常终态' },
];
const TRANSITION_TYPES = [
  { value: 'FORWARD', label: '推进' },
  { value: 'BACKWARD', label: '回退' },
  { value: 'ABNORMAL', label: '异常' },
];
const TRIGGER_TYPES = [
  { value: 'MANUAL', label: '人工' },
  { value: 'RESCAN_PASS', label: '复扫通过' },
  { value: 'RESCAN_FAIL', label: '复扫失败' },
];
const REQUIREMENT_OPTIONS = ['NONE', 'OPTIONAL', 'REQUIRED'];

const DEFAULT_STAGE_NAMES = {
  PENDING: '待确认',
  FIXING: '修复中',
  VERIFIED: '已验证',
  CLOSED: '已关闭',
  FALSE_POSITIVE: '误报',
};

// 权限点
const canCreate = computed(() => hasPerm('system.workflows.create'));
const canEdit = computed(() => hasPerm('system.workflows.edit'));
const canDelete = computed(() => hasPerm('system.workflows.delete'));
const canPublish = computed(() => hasPerm('system.workflows.publish'));
const canManageRules = computed(() => hasPerm('system.workflows.rules'));

// 流程列表与当前选中项
const activeTab = ref('flows');
const workflowsLoading = ref(false);
const workflows = ref([]);
const selectedWorkflowId = ref(null);
const currentWorkflow = computed(() => workflows.value.find((item) => item.id === selectedWorkflowId.value) || null);

// 当前查看/编辑的版本详情
const detailLoading = ref(false);
const savingDraft = ref(false);
const currentVersion = ref(null);
const viewMode = ref('published');
const pendingVersionId = ref(null);
const stages = ref([]);
const transitions = ref([]);

const isReadonly = computed(() => !canEdit.value || currentVersion.value?.status !== 'DRAFT');
const hasPublishedAndDraft = computed(() =>
  !!currentWorkflow.value?.publishedVersionId && !!currentWorkflow.value?.draftVersionId
);
const sortedStages = computed(() => [...stages.value].sort((a, b) => (a.sortOrder || 0) - (b.sortOrder || 0)));
const detailTitle = computed(() => {
  if (!currentVersion.value) return '流程详情';
  return `${versionStatusLabel(currentVersion.value.status)} v${currentVersion.value.versionNo}`;
});
const readonlyReason = computed(() => {
  if (currentVersion.value?.status === 'PUBLISHED') {
    return currentWorkflow.value?.draftVersionId
      ? '已发布版本，只读。改草稿后需重新发布。'
      : '已发布版本，只读。请新建草稿。';
  }
  if (currentVersion.value?.status === 'ARCHIVED') return '历史版本，只读。';
  return '只读。';
});

// 版本列表
const versionsLoading = ref(false);
const versions = ref([]);

// 绑定规则及下拉选项
const rulesLoading = ref(false);
const bindingRules = ref([]);
const toolTypes = ref([]);
const orgUnits = ref([]);
const roles = ref([]);
const users = ref([]);

// 流程编辑弹窗
const workflowDialogVisible = ref(false);
const savingWorkflow = ref(false);
const editingWorkflow = ref(null);
const workflowForm = reactive({
  code: '',
  name: '',
  description: '',
  enabled: true,
  isDefault: false,
  allowTransitionAttachment: true,
});

// 绑定规则弹窗
const ruleDialogVisible = ref(false);
const savingRule = ref(false);
const editingRule = ref(null);
const ruleForm = reactive({
  name: '',
  toolTypeCode: null,
  orgUnitId: undefined,
  workflowId: undefined,
  priority: 100,
  enabled: true,
});

// ---------- 文案与格式化辅助 ----------
function requirementLabel(value) {
  return value === 'REQUIRED' ? '必填' : value === 'OPTIONAL' ? '可选' : '不允许';
}

function versionStatusLabel(status) {
  return { DRAFT: '草稿', PUBLISHED: '已发布', ARCHIVED: '已归档' }[status] || status;
}

function stageTypeLabel(type) {
  return STAGE_TYPES.find((item) => item.value === type)?.label || type || '-';
}

function transitionTypeLabel(type) {
  return TRANSITION_TYPES.find((item) => item.value === type)?.label || type || '-';
}

function triggerLabel(trigger) {
  return TRIGGER_TYPES.find((item) => item.value === trigger)?.label || trigger || '-';
}

function stageOptionLabel(stage) {
  return stage.name ? `${stage.name}（${stage.code}）` : stage.code;
}

function stageName(code) {
  const stage = stages.value.find((item) => item.code === code);
  return stage ? (stage.name || stage.code) : (code || '-');
}

function toolTypeLabel(code) {
  if (!code) return '（不限）';
  return toolTypes.value.find((item) => item.code === code)?.name || code;
}

function formatUserLabel(user) {
  const displayName = (user?.displayName || '').trim();
  const username = (user?.username || '').trim();
  return (displayName && username ? `${displayName}（${username}）` : displayName || username) || `#${user?.id ?? ''}`;
}

function edgePermissionSummary(edge) {
  const allowedRoles = (edge.allowedRoleCodes || [])
    .map((code) => roles.value.find((item) => item.code === code)?.name || code)
    .filter(Boolean);
  const approverRoles = (edge.approverRoleCodes || [])
    .map((code) => roles.value.find((item) => item.code === code)?.name || code)
    .filter(Boolean);
  const approverUsers = (edge.approverUserIds || []).map((id) => {
    const user = users.value.find((item) => item.id === id);
    return user ? formatUserLabel(user) : `#${id}`;
  });

  const parts = [allowedRoles.length ? `可由 ${allowedRoles.join('、')} 推进` : '不限制推进角色'];
  if (edge.approvalRequired) {
    const approvers = [...approverRoles, ...approverUsers];
    parts.push(approvers.length ? `审批人 ${approvers.join('、')}` : '需审批（未配置审批人）');
  }
  return parts.join(' · ');
}

function formatDateTime(value) {
  if (value == null || value === '') return '—';
  const date = value instanceof Date ? value : new Date(value);
  if (Number.isNaN(date.getTime())) return String(value);
  const pad = (n) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`;
}

// 补齐后端历史数据中可能缺失的数组与审批默认字段
function normalizeTransitions(list) {
  for (const edge of list) {
    if (!Array.isArray(edge.allowedRoleCodes)) edge.allowedRoleCodes = [];
    if (!Array.isArray(edge.approverRoleCodes)) edge.approverRoleCodes = [];
    if (!Array.isArray(edge.approverUserIds)) edge.approverUserIds = [];
    if (!edge.approvalMode) edge.approvalMode = 'ANY';
    if (edge.approvalRequired == null) edge.approvalRequired = false;
  }
}

// 将英文编码形态的默认阶段名规范为中文显示名
function normalizeStageNames(list) {
  for (const stage of list) {
    const chineseName = DEFAULT_STAGE_NAMES[stage.code];
    if (!chineseName) continue;
    const currentName = (stage.name || '').trim();
    if (!currentName || /^[a-z0-9_\-\s]+$/i.test(currentName) || currentName === stage.code) {
      stage.name = chineseName;
    }
  }
}

// ---------- 数据加载 ----------
async function ensureRolesAndUsers() {
  if (roles.value.length && users.value.length) return;
  try {
    const [roleList, userList] = await Promise.all([
      http.get('/system/roles'),
      http.get('/system/users'),
    ]);
    roles.value = roleList || [];
    users.value = Array.isArray(userList) ? userList : (userList?.content || []);
  } catch (e) {
    ElMessage.error(e.message);
  }
}

async function loadWorkflows() {
  workflowsLoading.value = true;
  try {
    workflows.value = await http.get('/system/workflows') || [];
    if (selectedWorkflowId.value == null && workflows.value.length) {
      selectedWorkflowId.value = workflows.value[0].id;
    } else if (selectedWorkflowId.value != null && !workflows.value.some((item) => item.id === selectedWorkflowId.value)) {
      selectedWorkflowId.value = workflows.value[0]?.id ?? null;
    }
  } catch (e) {
    ElMessage.error(e.message);
  } finally {
    workflowsLoading.value = false;
  }
}

function applyVersionDetail(detail) {
  currentVersion.value = detail;
  stages.value = structuredClone(detail?.snapshot?.stages || []);
  transitions.value = structuredClone(detail?.snapshot?.transitions || []);
  normalizeStageNames(stages.value);
  normalizeTransitions(transitions.value);
}

async function loadDetail() {
  if (!selectedWorkflowId.value) {
    currentVersion.value = null;
    stages.value = [];
    transitions.value = [];
    return;
  }
  detailLoading.value = true;
  try {
    await ensureRolesAndUsers();
    const explicitId = pendingVersionId.value;
    pendingVersionId.value = null;

    let detail;
    if (explicitId) {
      detail = await http.get(`/system/workflows/${selectedWorkflowId.value}/versions/${explicitId}`);
    } else if (viewMode.value === 'published' && currentWorkflow.value?.publishedVersionId) {
      detail = await http.get(`/system/workflows/${selectedWorkflowId.value}/versions/${currentWorkflow.value.publishedVersionId}`);
    } else if (currentWorkflow.value?.draftVersionId) {
      detail = await http.get(`/system/workflows/${selectedWorkflowId.value}/draft`);
    } else if (currentWorkflow.value?.publishedVersionId) {
      detail = await http.get(`/system/workflows/${selectedWorkflowId.value}/versions/${currentWorkflow.value.publishedVersionId}`);
    } else {
      throw new Error('当前流程没有可查看的版本');
    }
    applyVersionDetail(detail);
  } catch (e) {
    stages.value = [];
    transitions.value = [];
    currentVersion.value = null;
    ElMessage.warning(e.message);
  } finally {
    detailLoading.value = false;
  }
}

function openDesign(versionId, mode) {
  viewMode.value = mode;
  pendingVersionId.value = versionId || null;
  if (activeTab.value === 'design') loadDetail();
  else activeTab.value = 'design';
}

function handleViewModeChange() {
  pendingVersionId.value = null;
  loadDetail();
}

function viewWorkflow(row) {
  openDesign(
    row.publishedVersionId || row.draftVersionId,
    row.publishedVersionId ? 'published' : 'draft',
  );
}

function designWorkflow(row) {
  openDesign(
    row.draftVersionId || row.publishedVersionId,
    row.draftVersionId ? 'draft' : 'published',
  );
}

function viewVersion(row) {
  openDesign(row.id, row.status === 'DRAFT' ? 'draft' : 'published');
}

function continueEditDraft(row) {
  openDesign(currentWorkflow.value?.draftVersionId || row.id, 'draft');
}

async function loadVersions() {
  if (!selectedWorkflowId.value) return;
  versionsLoading.value = true;
  try {
    versions.value = await http.get(`/system/workflows/${selectedWorkflowId.value}/versions`) || [];
  } catch (e) {
    ElMessage.error(e.message);
  } finally {
    versionsLoading.value = false;
  }
}

async function loadRules() {
  rulesLoading.value = true;
  try {
    const [ruleList, sourceTypeList, orgList] = await Promise.all([
      http.get('/system/workflow-binding-rules'),
      fetchSourceTypes(),
      http.get('/system/org-units'),
    ]);
    bindingRules.value = ruleList || [];
    toolTypes.value = Array.isArray(sourceTypeList) ? sourceTypeList : (sourceTypeList?.items || []);
    orgUnits.value = orgList || [];
  } catch (e) {
    ElMessage.error(e.message);
  } finally {
    rulesLoading.value = false;
  }
}

// ---------- 流程定义 CRUD ----------
function openCreateWorkflow() {
  editingWorkflow.value = null;
  Object.assign(workflowForm, {
    code: '',
    name: '',
    description: '',
    enabled: true,
    isDefault: false,
    allowTransitionAttachment: true,
  });
  workflowDialogVisible.value = true;
}

function openEditWorkflow(row) {
  editingWorkflow.value = row;
  Object.assign(workflowForm, {
    code: row.code,
    name: row.name,
    description: row.description || '',
    enabled: row.enabled,
    isDefault: row.isDefault,
    allowTransitionAttachment: row.allowTransitionAttachment,
  });
  workflowDialogVisible.value = true;
}

async function saveWorkflow() {
  if (!workflowForm.name.trim() || (!editingWorkflow.value && !workflowForm.code.trim())) {
    ElMessage.warning('请填写编码与名称');
    return;
  }
  savingWorkflow.value = true;
  try {
    if (editingWorkflow.value) {
      await http.put(`/system/workflows/${editingWorkflow.value.id}`, { ...workflowForm });
    } else {
      const created = await http.post('/system/workflows', { ...workflowForm });
      selectedWorkflowId.value = created.id;
    }
    ElMessage.success('已保存');
    workflowDialogVisible.value = false;
    await loadWorkflows();
  } catch (e) {
    ElMessage.error(e.message);
  } finally {
    savingWorkflow.value = false;
  }
}

function isCancelError(error) {
  return error === 'cancel' || error === 'close';
}

async function deleteWorkflow(row) {
  if (workflows.value.length <= 1) {
    ElMessage.warning('至少保留一条流程');
    return;
  }
  if (row.isDefault) {
    ElMessage.warning('请先指定其他默认流程后再删除');
    return;
  }
  try {
    await ElMessageBox.confirm(`删除流程「${row.name}」？绑定规则将一并删除。`, '删除');
    await http.delete(`/system/workflows/${row.id}`);
    ElMessage.success('已删除');
    if (selectedWorkflowId.value === row.id) selectedWorkflowId.value = null;
    await loadWorkflows();
  } catch (e) {
    if (!isCancelError(e)) ElMessage.error(e.message || '删除失败');
  }
}

// ---------- 阶段、流转与草稿/版本操作 ----------
function addStage() {
  stages.value.push({
    code: `STAGE_${stages.value.length + 1}`,
    name: '新阶段',
    sortOrder: stages.value.length + 1,
    type: 'IN_PROGRESS',
    allowReassign: true,
  });
}

function fillSample() {
  stages.value = [
    { code: 'PENDING', name: '待确认', sortOrder: 1, type: 'INITIAL', allowReassign: true },
    { code: 'FIXING', name: '修复中', sortOrder: 2, type: 'IN_PROGRESS', allowReassign: true },
    { code: 'VERIFIED', name: '已验证', sortOrder: 3, type: 'IN_PROGRESS', allowReassign: false },
    { code: 'CLOSED', name: '已关闭', sortOrder: 4, type: 'TERMINAL', allowReassign: false },
    { code: 'FALSE_POSITIVE', name: '误报', sortOrder: 5, type: 'ABNORMAL_TERMINAL', allowReassign: false },
  ];
  transitions.value = [
    {
      from: 'PENDING',
      to: 'FIXING',
      type: 'FORWARD',
      trigger: 'MANUAL',
      condition: '',
      allowedRoleCodes: ['APP_OWNER', 'PLATFORM_ADMIN'],
      approvalRequired: false,
      approvalMode: 'ANY',
      approverRoleCodes: [],
      approverUserIds: [],
      remarkRequired: 'OPTIONAL',
      attachmentRequired: 'NONE',
    },
    {
      from: 'FIXING',
      to: 'VERIFIED',
      type: 'FORWARD',
      trigger: 'MANUAL',
      condition: '',
      allowedRoleCodes: ['APP_OWNER', 'SUBSYSTEM_OWNER', 'PLATFORM_ADMIN'],
      approvalRequired: false,
      approvalMode: 'ANY',
      approverRoleCodes: [],
      approverUserIds: [],
      remarkRequired: 'OPTIONAL',
      attachmentRequired: 'OPTIONAL',
    },
    {
      from: 'VERIFIED',
      to: 'CLOSED',
      type: 'FORWARD',
      trigger: 'RESCAN_PASS',
      condition: '',
      allowedRoleCodes: [],
      approvalRequired: false,
      approvalMode: 'ANY',
      approverRoleCodes: [],
      approverUserIds: [],
      remarkRequired: 'NONE',
      attachmentRequired: 'NONE',
    },
    {
      from: 'VERIFIED',
      to: 'FIXING',
      type: 'BACKWARD',
      trigger: 'RESCAN_FAIL',
      condition: '',
      allowedRoleCodes: ['PLATFORM_ADMIN'],
      approvalRequired: true,
      approvalMode: 'ANY',
      approverRoleCodes: ['PLATFORM_ADMIN'],
      approverUserIds: [],
      remarkRequired: 'REQUIRED',
      attachmentRequired: 'REQUIRED',
    },
    {
      from: 'PENDING',
      to: 'FALSE_POSITIVE',
      type: 'ABNORMAL',
      trigger: 'MANUAL',
      condition: '',
      allowedRoleCodes: ['PLATFORM_ADMIN'],
      approvalRequired: true,
      approvalMode: 'ANY',
      approverRoleCodes: ['PLATFORM_ADMIN'],
      approverUserIds: [],
      remarkRequired: 'REQUIRED',
      attachmentRequired: 'OPTIONAL',
    },
  ];
  ElMessage.success('已填入示例');
}

function addTransition() {
  const fromCode = stages.value[0]?.code || '';
  const toCode = stages.value[1]?.code || fromCode;
  transitions.value.push({
    from: fromCode,
    to: toCode,
    type: 'FORWARD',
    trigger: 'MANUAL',
    condition: '',
    allowedRoleCodes: [],
    approvalRequired: false,
    approvalMode: 'ANY',
    approverRoleCodes: [],
    approverUserIds: [],
    remarkRequired: 'OPTIONAL',
    attachmentRequired: 'NONE',
  });
}

function validateApprovers() {
  for (const edge of transitions.value) {
    if (!edge.approvalRequired) continue;
    const hasRole = (edge.approverRoleCodes || []).length > 0;
    const hasUser = (edge.approverUserIds || []).length > 0;
    if (!hasRole && !hasUser) {
      return `流转「${edge.from} → ${edge.to}」已开启审批，请配置审批角色或审批用户`;
    }
  }
  return null;
}

async function saveDraft() {
  if (!selectedWorkflowId.value) return;
  const error = validateApprovers();
  if (error) {
    ElMessage.warning(error);
    return;
  }
  savingDraft.value = true;
  try {
    normalizeTransitions(transitions.value);
    await http.put(`/system/workflows/${selectedWorkflowId.value}/draft`, {
      snapshot: { stages: stages.value, transitions: transitions.value },
    });
    ElMessage.success('草稿已保存');
    await loadWorkflows();
  } catch (e) {
    ElMessage.error(e.message);
  } finally {
    savingDraft.value = false;
  }
}

async function publishVersion(row) {
  if (!selectedWorkflowId.value) return;
  try {
    await ElMessageBox.confirm(`确认发布 v${row.versionNo}？发布后将成为当前生效版本。`, '发布版本');
    await http.post(`/system/workflows/${selectedWorkflowId.value}/versions/${row.id}/publish`);
    ElMessage.success('已发布');
    await Promise.all([loadWorkflows(), loadVersions()]);
  } catch (e) {
    if (!isCancelError(e)) ElMessage.error(e.message);
  }
}

async function forkDraft(row) {
  if (!selectedWorkflowId.value) return;
  try {
    await http.post(`/system/workflows/${selectedWorkflowId.value}/versions/${row.id}/fork-draft`);
    ElMessage.success('已创建草稿');
    await Promise.all([loadWorkflows(), loadVersions()]);
    openDesign(currentWorkflow.value?.draftVersionId || row.id, 'draft');
  } catch (e) {
    ElMessage.error(e.message);
  }
}

// ---------- 绑定规则 CRUD ----------
function openCreateRule() {
  editingRule.value = null;
  Object.assign(ruleForm, {
    name: '',
    toolTypeCode: null,
    orgUnitId: undefined,
    workflowId: workflows.value[0]?.id,
    priority: 100,
    enabled: true,
  });
  ruleDialogVisible.value = true;
}

function openEditRule(row) {
  editingRule.value = row;
  Object.assign(ruleForm, {
    name: row.name,
    toolTypeCode: row.toolTypeCode || null,
    orgUnitId: row.orgUnitId ?? undefined,
    workflowId: row.workflowId,
    priority: row.priority,
    enabled: row.enabled,
  });
  ruleDialogVisible.value = true;
}

async function saveRule() {
  if (!ruleForm.name.trim() || !ruleForm.workflowId) {
    ElMessage.warning('请填写规则名称与流程');
    return;
  }
  savingRule.value = true;
  try {
    const payload = {
      name: ruleForm.name.trim(),
      toolTypeCode: ruleForm.toolTypeCode,
      orgUnitId: ruleForm.orgUnitId ?? null,
      workflowId: ruleForm.workflowId,
      priority: ruleForm.priority,
      enabled: ruleForm.enabled,
    };
    if (editingRule.value) {
      await http.put(`/system/workflow-binding-rules/${editingRule.value.id}`, payload);
    } else {
      await http.post('/system/workflow-binding-rules', payload);
    }
    ElMessage.success('已保存');
    ruleDialogVisible.value = false;
    loadRules();
  } catch (e) {
    ElMessage.error(e.message);
  } finally {
    savingRule.value = false;
  }
}

async function deleteRule(row) {
  try {
    await ElMessageBox.confirm(`删除规则「${row.name}」？`, '删除');
    await http.delete(`/system/workflow-binding-rules/${row.id}`);
    ElMessage.success('已删除');
    loadRules();
  } catch (e) {
    if (!isCancelError(e)) ElMessage.error(e.message || '删除失败');
  }
}

// 页签与选中流程联动加载
watch(activeTab, (tab) => {
  if (tab === 'design') loadDetail();
  else if (tab === 'versions') loadVersions();
  else if (tab === 'rules') loadRules();
});
watch(selectedWorkflowId, () => {
  if (activeTab.value === 'versions') loadVersions();
});

onMounted(loadWorkflows);
</script>

<style scoped>
.page {
  min-width: 0;
  color: var(--el-text-color-primary);
}
.page-title {
  font-size: 18px;
}
.card {
  background: var(--bg-elevated);
  border-radius: 8px;
  padding: 16px;
  color: var(--el-text-color-primary);
  margin-bottom: 16px;
  min-width: 0;
}
.wf-tabs {
  margin-bottom: 8px;
}
.ctx-line {
  margin: 0 0 12px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.design-grid {
  display: grid;
  grid-template-columns: 1fr;
  gap: 12px;
}
.preview-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 10px;
}
.preview-alert {
  margin-bottom: 12px;
}
.flow-preview-steps {
  margin: 8px 0 12px;
}
.edge-preview {
  margin: 0;
  padding: 0;
  list-style: none;
}
.edge-preview li {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  padding: 6px 0;
  border-top: 1px dashed var(--el-border-color-lighter);
  font-size: 13px;
}
.preview-actions {
  margin-top: 12px;
}
.card-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-weight: 600;
  margin-bottom: 12px;
}
.card-head-actions {
  display: flex;
  gap: 8px;
  align-items: center;
}
.design-actions {
  position: sticky;
  bottom: 0;
  z-index: 5;
  display: flex;
  justify-content: flex-end;
  align-items: center;
  gap: 12px;
  margin-top: 12px;
  padding: 10px 12px;
  background: var(--bg-elevated);
  border-radius: 8px;
  border-top: 1px solid var(--el-border-color-light);
  box-shadow: 0 -6px 12px #0000000a;
}
.design-actions-hint {
  margin-right: auto;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.ops {
  display: flex;
  flex-wrap: nowrap;
  gap: 4px;
  white-space: nowrap;
}
.rules-toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
}
.muted {
  font-size: 13px;
  color: var(--el-text-color-secondary);
}
.muted.tight {
  margin: 0 0 10px;
  font-size: 12px;
}
</style>
