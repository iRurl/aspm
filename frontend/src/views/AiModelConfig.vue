<template>
  <div class="page">
    <div class="page-topbar">
      <h1 class="page-title">大模型配置</h1>
    </div>

    <div v-loading="pageLoading" class="page-body">
      <!-- 接口与鉴权卡片 -->
      <section class="config-card">
        <div class="card-head">
          <span class="card-title">接口与鉴权</span>
          <div v-if="canEdit" class="head-actions">
            <el-button :loading="testing" @click="handleTest">测试连通</el-button>
            <el-button type="primary" :loading="saving" @click="handleSave">保存</el-button>
          </div>
        </div>

        <el-alert
          type="info"
          :closable="false"
          show-icon
          title="对接网上大模型或内部 API 网关（OpenAI Chat Completions 兼容）。开启后，漏洞详情「AI解读」和监管漏洞「通报提取」才会对使用者出现；写入仍需人工确认。"
          class="tip-alert"
        />

        <el-form label-width="120px" class="conn-form">
          <el-form-item label="启用">
            <el-switch v-model="form.enabled" :disabled="!canEdit" />
            <el-tag
              :type="savedConfig?.ready ? 'success' : 'info'"
              size="small"
              class="status-tag"
            >
              {{ savedConfig?.ready ? '已接通' : '未接通' }}
            </el-tag>
          </el-form-item>

          <el-form-item label="接口地址" required>
            <el-input
              v-model="form.baseUrl"
              :disabled="!canEdit"
              placeholder="https://api.openai.com/v1 或网关根地址 / 完整 /chat/completions"
            />
          </el-form-item>

          <el-form-item v-if="savedConfig?.resolvedEndpoint" label="实际请求">
            <span class="endpoint">{{ savedConfig.resolvedEndpoint }}</span>
          </el-form-item>

          <el-form-item label="模型">
            <el-input
              v-model="form.model"
              :disabled="!canEdit"
              placeholder="gpt-4o-mini / deepseek-chat / qwen-plus"
            />
          </el-form-item>

          <el-form-item label="鉴权方式">
            <el-radio-group v-model="form.authType" :disabled="!canEdit">
              <el-radio-button value="BEARER">Bearer Token</el-radio-button>
              <el-radio-button value="API_KEY">api-key 头（Azure 等）</el-radio-button>
            </el-radio-group>
          </el-form-item>

          <el-form-item label="API Key">
            <el-input
              v-model="form.apiKey"
              :disabled="!canEdit"
              type="password"
              show-password
              :placeholder="savedConfig?.apiKeyConfigured ? '已配置，留空则不修改' : '网关或模型厂商密钥'"
            />
          </el-form-item>

          <el-form-item label="额外请求头">
            <el-input
              v-model="form.extraHeaders"
              :disabled="!canEdit"
              type="textarea"
              :rows="3"
              placeholder='网关需要时填写 JSON，例如 {"X-Gateway-Key":"..."}'
            />
          </el-form-item>
        </el-form>

        <p class="hint">
          也可用环境变量 VULN_AI_BASE_URL / VULN_AI_API_KEY / VULN_AI_MODEL / VULN_AI_AUTH_TYPE。 当前掩码：{{ savedConfig?.apiKeyMasked || '未配置' }}
          <span v-if="testResultText"> · 最近测试：{{ testResultText }}</span>
        </p>
        <p v-if="!canEdit" class="hint">当前账号无修改权限，仅可查看。</p>
      </section>

      <!-- 提示词卡片 -->
      <section class="config-card">
        <div class="card-head">
          <span class="card-title">提示词</span>
          <el-button
            v-if="canEdit"
            type="primary"
            :disabled="!canCreatePrompt"
            @click="openCreateDialog"
          >
            新增条目
          </el-button>
        </div>

        <el-alert
          type="info"
          :closable="false"
          show-icon
          title="每条提示词对应一种用途，AI解读还可按漏洞类型单独添加。未单独配置的类型沿用「漏洞AI解读」通用默认。点击条目可修改。"
          class="tip-alert"
        />

        <el-table
          :data="promptItems"
          stripe
          highlight-current-row
          class="prompt-table"
          empty-text="暂无提示词"
          @row-click="openEditDialog"
        >
          <el-table-column prop="name" label="名称" min-width="200" />
          <el-table-column prop="purposeName" label="用途" width="140" />
          <el-table-column label="适用类型" width="140">
            <template #default="{ row }">
              {{ row.builtin ? '通用默认' : row.sourceTypeName }}
            </template>
          </el-table-column>
          <el-table-column label="状态" width="160">
            <template #default="{ row }">
              <el-tag v-if="row.builtin" size="small" effect="plain">预置</el-tag>
              <el-tag v-else size="small" type="success" effect="plain">类型专用</el-tag>
              <el-tag
                v-if="row.customized"
                size="small"
                type="warning"
                effect="plain"
                class="tag-gap"
              >
                已改
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column v-if="canEdit" label="操作" width="180" fixed="right">
            <template #default="{ row }">
              <el-button type="primary" link @click.stop="openEditDialog(row)">修改</el-button>
              <el-button
                type="primary"
                link
                :loading="resettingId === row.id"
                @click.stop="handleReset(row)"
              >
                恢复默认
              </el-button>
              <el-button
                v-if="!row.builtin"
                type="danger"
                link
                :loading="deletingId === row.id"
                @click.stop="handleDelete(row)"
              >
                删除
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </section>
    </div>

    <!-- 提示词编辑 / 新增弹窗 -->
    <el-dialog
      v-model="promptDialogVisible"
      :title="editingPrompt?.id ? '修改提示词' : '新增提示词条目'"
      width="760px"
      destroy-on-close
      class="prompt-dialog"
    >
      <el-form label-width="110px">
        <template v-if="!editingPrompt?.id">
          <el-form-item label="用途" required>
            <el-select v-model="newPrompt.purposeCode" class="full-width" @change="onPurposeChange">
              <el-option
                v-for="item in sourceTypePurposes"
                :key="item.code"
                :label="item.name"
                :value="item.code"
              />
            </el-select>
          </el-form-item>

          <el-form-item label="适用类型" required>
            <el-select v-model="newPrompt.sourceTypeId" class="full-width" @change="fillDefaultTemplate">
              <el-option
                v-for="item in availableSourceTypes"
                :key="item.id"
                :label="item.name"
                :value="item.id"
              />
            </el-select>
            <p v-if="!availableSourceTypes.length" class="hint">
              当前用途下已有类型均已配置，可先修改已有条目。
            </p>
          </el-form-item>
        </template>

        <el-form-item v-else label="条目">
          <span>{{ editingPrompt.name }}</span>
        </el-form-item>

        <el-form-item label="系统提示词">
          <el-input
            v-model="promptForm.systemPrompt"
            type="textarea"
            :rows="8"
            :disabled="!canEdit"
            placeholder="角色、输出格式、约束"
          />
        </el-form-item>

        <el-form-item label="用户提示词">
          <el-input
            v-model="promptForm.userTemplate"
            type="textarea"
            :rows="8"
            :disabled="!canEdit"
            placeholder="发给模型的用户侧内容，可用下方占位符，调用时替换成实际数据"
          />
          <el-button
            v-if="canEdit && recommendedPrompt.user"
            link
            type="primary"
            @click="fillRecommendedPrompt"
          >
            填入推荐内容
          </el-button>
        </el-form-item>

        <el-form-item label="可用占位符">
          <div class="placeholder-row">
            <el-tag
              v-for="item in currentPlaceholders"
              :key="item.key"
              size="small"
              class="placeholder-tag"
              @click="insertPlaceholder(item.key)"
            >
              {{ item.label }} · {{ formatPlaceholder(item.key) }}
            </el-tag>
          </div>
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="promptDialogVisible = false">取消</el-button>
        <el-button
          v-if="canEdit"
          type="primary"
          :loading="promptSaving"
          :disabled="!promptFormValid"
          @click="handleSavePrompt"
        >
          保存
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue';
import { ElMessage, ElMessageBox } from 'element-plus';
import { hasPerm } from '@/stores/auth';
import {
  fetchAiConfig,
  fetchAiPrompts,
  updateAiConfig,
  testAiConfig,
  updateAiPrompt,
  createAiPrompt,
  resetAiPrompt,
  deleteAiPrompt,
} from '@/api/ai';

// 是否具备修改权限（大模型配置编辑权限或系统产品编辑权限）
const canEdit = computed(
  () => hasPerm('system.ai-config.edit') || hasPerm('system.config.editProduct'),
);

// ---------- 接口与鉴权表单状态 ----------
const pageLoading = ref(false);
const saving = ref(false);
const testing = ref(false);
const savedConfig = ref(null);
const testResultText = ref('');

const form = reactive({
  enabled: false,
  baseUrl: '',
  model: 'gpt-4o-mini',
  authType: 'BEARER',
  apiKey: '',
  extraHeaders: '',
});

/** 用后端配置对象回填表单（apiKey 不回填明文，仅留空表示不修改） */
function applyConfig(config) {
  savedConfig.value = config;
  form.enabled = !!config.enabled;
  form.baseUrl = config.baseUrl || '';
  form.model = config.model || 'gpt-4o-mini';
  form.authType = config.authType === 'API_KEY' ? 'API_KEY' : 'BEARER';
  form.apiKey = '';
  form.extraHeaders = config.extraHeaders || '';
}

/** 构造保存 / 测试请求体（apiKey 非空才携带） */
function buildConfigPayload() {
  const payload = {
    enabled: form.enabled,
    baseUrl: form.baseUrl.trim(),
    model: form.model.trim() || 'gpt-4o-mini',
    authType: form.authType,
    extraHeaders: form.extraHeaders.trim(),
  };
  if (form.apiKey.trim()) {
    payload.apiKey = form.apiKey.trim();
  }
  return payload;
}

async function loadAll() {
  pageLoading.value = true;
  try {
    const [config, promptData] = await Promise.all([fetchAiConfig(), fetchAiPrompts()]);
    applyConfig(config);
    applyPromptData(promptData || { items: [], purposes: [], sourceTypes: [] });
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    pageLoading.value = false;
  }
}

async function handleSave() {
  if (form.enabled && !form.baseUrl.trim()) {
    ElMessage.warning('启用时请填写接口地址');
    return;
  }
  saving.value = true;
  try {
    const saved = await updateAiConfig(buildConfigPayload());
    applyConfig(saved);
    ElMessage.success(
      saved.enabled
        ? saved.ready
          ? '已保存，大模型已接通'
          : '已保存，请补全接口与密钥后才能使用AI解读'
        : '已保存，大模型功能已关闭',
    );
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    saving.value = false;
  }
}

async function handleTest() {
  if (!form.baseUrl.trim() || !form.model.trim()) {
    ElMessage.warning('请填写接口地址和模型');
    return;
  }
  if (!form.apiKey.trim() && !savedConfig.value?.apiKeyConfigured) {
    ElMessage.warning('请填写 API Key');
    return;
  }
  testing.value = true;
  testResultText.value = '';
  try {
    const res = await testAiConfig(buildConfigPayload());
    testResultText.value = `${res.ok ? '成功' : '失败'}（${res.latencyMs ?? '-'} ms）${res.message ? ' · ' + res.message : ''}`;
    if (res.ok) {
      ElMessage.success(res.message || '已连通');
    } else {
      ElMessage.error(res.message || '连通失败');
    }
  } catch (err) {
    testResultText.value = err.message;
    ElMessage.error(err.message);
  } finally {
    testing.value = false;
  }
}

// ---------- 提示词列表与弹窗状态 ----------
const promptItems = ref([]);
const purposeOptions = ref([]);
const sourceTypes = ref([]);

const promptDialogVisible = ref(false);
const editingPrompt = ref(null);
const promptSaving = ref(false);
const resettingId = ref('');
const deletingId = ref('');

const newPrompt = reactive({ purposeCode: 'INTERPRET', sourceTypeId: undefined });
const promptForm = reactive({ systemPrompt: '', userTemplate: '' });

/** 支持按来源类型细分提示词的用途列表 */
const sourceTypePurposes = computed(() =>
  purposeOptions.value.filter((item) => item.supportsSourceTypes),
);

/** 当前用途下尚未配置专用提示词的来源类型 */
const availableSourceTypes = computed(() =>
  getAvailableSourceTypes(newPrompt.purposeCode),
);

const canCreatePrompt = computed(() =>
  sourceTypePurposes.value.some((item) => getAvailableSourceTypes(item.code).length > 0),
);

/** 保存按钮可用条件：提示词非空，且属于已有条目或已选好用途+类型 */
const promptFormValid = computed(() => {
  if (!promptForm.systemPrompt.trim() || !promptForm.userTemplate.trim()) return false;
  if (editingPrompt.value?.id) return true;
  return !!newPrompt.purposeCode && newPrompt.sourceTypeId != null;
});

/** 当前提示词可用的占位符列表 */
const currentPlaceholders = computed(() => {
  if (editingPrompt.value) return editingPrompt.value.placeholders || [];
  const currentType = getCurrentSourceType();
  if (currentType?.placeholders?.length) return currentType.placeholders;
  const builtin = getBuiltinPrompt(newPrompt.purposeCode);
  return builtin?.placeholders || [];
});

/** 推荐默认提示词内容（优先取来源类型推荐值，其次内置推荐值） */
const recommendedPrompt = computed(() => {
  if (editingPrompt.value) {
    return {
      system: editingPrompt.value.recommendedSystemPrompt || '',
      user: editingPrompt.value.recommendedUserTemplate || '',
    };
  }
  const currentType = getCurrentSourceType();
  const builtin = getBuiltinPrompt(newPrompt.purposeCode);
  return {
    system: currentType?.recommendedSystemPrompt || builtin?.recommendedSystemPrompt || '',
    user: currentType?.recommendedUserTemplate || builtin?.recommendedUserTemplate || '',
  };
});

function applyPromptData(data) {
  promptItems.value = data.items || [];
  purposeOptions.value = data.purposes || [];
  sourceTypes.value = data.sourceTypes || [];
}

/** 计算某用途下还未添加过专用提示词的来源类型 */
function getAvailableSourceTypes(purposeCode) {
  const configuredIds = new Set(
    promptItems.value
      .filter((item) => item.purposeCode === purposeCode && item.sourceTypeId != null)
      .map((item) => item.sourceTypeId),
  );
  return sourceTypes.value.filter((item) => !configuredIds.has(item.id));
}

function getCurrentSourceType() {
  return sourceTypes.value.find((item) => item.id === newPrompt.sourceTypeId);
}

function getBuiltinPrompt(purposeCode) {
  return promptItems.value.find(
    (item) => item.purposeCode === purposeCode && item.builtin,
  );
}

function formatPlaceholder(key) {
  return `{{${key}}}`;
}

/** 点击占位符标签时追加到用户提示词末尾 */
function insertPlaceholder(key) {
  if (!canEdit.value) return;
  const token = `{{${key}}}`;
  promptForm.userTemplate = promptForm.userTemplate
    ? `${promptForm.userTemplate.trimEnd()}\n${token}`
    : token;
}

/** 一键填入推荐提示词 */
function fillRecommendedPrompt() {
  const rec = recommendedPrompt.value;
  if (rec.system) promptForm.systemPrompt = rec.system;
  if (rec.user) promptForm.userTemplate = rec.user;
}

/** 按当前用途与来源类型预填默认模板 */
function fillDefaultTemplate() {
  const rec = recommendedPrompt.value;
  const builtin = getBuiltinPrompt(newPrompt.purposeCode);
  promptForm.systemPrompt = rec.system || builtin?.systemPrompt || '';
  promptForm.userTemplate = rec.user || builtin?.userTemplate || '';
}

function onPurposeChange() {
  newPrompt.sourceTypeId = availableSourceTypes.value[0]?.id;
  fillDefaultTemplate();
}

function openCreateDialog() {
  editingPrompt.value = null;
  newPrompt.purposeCode = sourceTypePurposes.value[0]?.code || 'INTERPRET';
  newPrompt.sourceTypeId = availableSourceTypes.value[0]?.id;
  promptForm.systemPrompt = '';
  promptForm.userTemplate = '';
  fillDefaultTemplate();
  promptDialogVisible.value = true;
}

function openEditDialog(row) {
  editingPrompt.value = row;
  promptForm.systemPrompt = row.systemPrompt || '';
  promptForm.userTemplate = row.userTemplate || '';
  promptDialogVisible.value = true;
}

async function handleSavePrompt() {
  if (!promptFormValid.value) {
    ElMessage.warning('请填写完整后再保存');
    return;
  }
  promptSaving.value = true;
  try {
    if (editingPrompt.value?.id) {
      const data = await updateAiPrompt(
        editingPrompt.value.purposeCode,
        {
          systemPrompt: promptForm.systemPrompt,
          userTemplate: promptForm.userTemplate,
        },
        editingPrompt.value.sourceTypeId ?? null,
      );
      applyPromptData(data);
      ElMessage.success('已保存');
    } else if (newPrompt.sourceTypeId != null) {
      const data = await createAiPrompt({
        purposeCode: newPrompt.purposeCode,
        sourceTypeId: newPrompt.sourceTypeId,
        systemPrompt: promptForm.systemPrompt,
        userTemplate: promptForm.userTemplate,
      });
      applyPromptData(data);
      ElMessage.success('已新增条目');
    }
    promptDialogVisible.value = false;
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    promptSaving.value = false;
  }
}

async function handleReset(row) {
  try {
    await ElMessageBox.confirm(`将「${row.name}」恢复为推荐默认内容？`, '恢复默认', {
      type: 'warning',
    });
  } catch {
    return; // 用户取消
  }
  resettingId.value = row.id;
  try {
    const data = await resetAiPrompt(row.purposeCode, row.sourceTypeId ?? null);
    applyPromptData(data);
    ElMessage.success('已恢复默认');
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    resettingId.value = '';
  }
}

async function handleDelete(row) {
  if (row.builtin || row.sourceTypeId == null) return;
  try {
    await ElMessageBox.confirm(
      `删除「${row.name}」后，该类型将重新沿用通用默认。`,
      '删除条目',
      { type: 'warning' },
    );
  } catch {
    return; // 用户取消
  }
  deletingId.value = row.id;
  try {
    const data = await deleteAiPrompt(row.purposeCode, row.sourceTypeId);
    applyPromptData(data);
    ElMessage.success('已删除');
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    deletingId.value = '';
  }
}

onMounted(loadAll);
</script>

<style scoped>
.page {
  padding: 16px;
  color: var(--el-text-color-primary);
}

.page-topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}

.page-title {
  margin: 0;
  font-size: 18px;
  font-weight: 600;
}

.page-body {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.config-card {
  background: var(--bg-elevated);
  border-radius: 8px;
  padding: 16px;
  color: var(--el-text-color-primary);
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.06);
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 12px;
}

.card-title {
  font-weight: 600;
}

.head-actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.tip-alert {
  margin-bottom: 12px;
}

.conn-form {
  max-width: 880px;
}

.status-tag {
  margin-left: 8px;
}

.endpoint {
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12px;
  word-break: break-all;
  color: var(--el-text-color-regular);
}

.hint {
  margin: 8px 0 0;
  color: #6b7280;
  font-size: 13px;
  line-height: 1.5;
}

.full-width {
  width: 100%;
}

.tag-gap {
  margin-left: 4px;
}

.prompt-table {
  cursor: pointer;
  width: 100%;
}

.placeholder-row {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.placeholder-tag {
  cursor: pointer;
}
</style>
