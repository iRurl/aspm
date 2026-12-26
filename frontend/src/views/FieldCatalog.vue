<template>
  <div class="page">
    <div class="page-topbar">
      <h1 class="page-title">漏洞字段目录</h1>
      <el-button v-if="canEdit && activeTab === 'ext'" type="primary" @click="openCreateDialog">
        新增字段
      </el-button>
    </div>

    <div v-loading="loading" class="page-body">
      <section class="catalog-card">
        <el-tabs v-model="activeTab">
          <el-tab-pane label="扩展字段" name="ext">
            <el-table :data="extFields" stripe>
              <el-table-column prop="fieldKey" label="标识" width="150" />
              <el-table-column prop="label" label="显示名" min-width="140" />
              <el-table-column label="类型" width="100">
                <template #default="{ row }">{{ fieldTypeLabel(row.fieldType) }}</template>
              </el-table-column>
              <el-table-column label="适用来源" min-width="180">
                <template #default="{ row }">{{ appliesToText(row.appliesTo) }}</template>
              </el-table-column>
              <el-table-column label="必填" width="70" align="center">
                <template #default="{ row }">{{ row.required ? '是' : '—' }}</template>
              </el-table-column>
              <el-table-column label="列表" width="70" align="center">
                <template #default="{ row }">{{ row.listVisible ? '是' : '—' }}</template>
              </el-table-column>
              <el-table-column label="筛选" width="70" align="center">
                <template #default="{ row }">{{ row.filterable ? '是' : '—' }}</template>
              </el-table-column>
              <el-table-column label="启用" width="80">
                <template #default="{ row }">
                  <el-tag :type="row.enabled ? 'success' : 'info'" size="small" effect="plain">
                    {{ row.enabled ? '启用' : '停用' }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column label="预置" width="70" align="center">
                <template #default="{ row }">{{ row.builtin ? '是' : '—' }}</template>
              </el-table-column>
              <el-table-column label="操作" width="140" fixed="right">
                <template #default="{ row }">
                  <el-button v-if="canEdit" link type="primary" @click="openEditDialog(row)">
                    编辑
                  </el-button>
                  <el-button
                    v-if="canEdit && !row.builtin"
                    link
                    type="danger"
                    @click="handleDelete(row)"
                  >
                    删除
                  </el-button>
                </template>
              </el-table-column>
            </el-table>
          </el-tab-pane>

          <el-tab-pane label="核心字段" name="core">
            <el-table :data="coreFields" stripe>
              <el-table-column prop="code" label="标识" width="180" />
              <el-table-column prop="label" label="显示名" width="150" />
              <el-table-column prop="storage" label="存储" width="160" />
              <el-table-column prop="hint" label="说明" min-width="280" />
            </el-table>
          </el-tab-pane>
        </el-tabs>
      </section>
    </div>

    <!-- 字段编辑 / 新增弹窗 -->
    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑字段' : '新增字段'" width="520px">
      <el-form label-width="100px" @submit.prevent>
        <el-form-item label="标识" required>
          <el-input
            v-model="form.fieldKey"
            :disabled="!!form.builtin"
            placeholder="字母开头，如 RB、requestUrl"
          />
        </el-form-item>
        <el-form-item label="显示名" required>
          <el-input v-model="form.label" />
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="form.fieldType" class="full-width">
            <el-option label="单行文本" value="TEXT" />
            <el-option label="多行文本" value="TEXTAREA" />
            <el-option label="数字" value="NUMBER" />
            <el-option label="枚举" value="ENUM" />
            <el-option label="URL" value="URL" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="form.fieldType === 'ENUM'" label="选项" required>
          <el-select
            v-model="form.options"
            multiple
            filterable
            allow-create
            default-first-option
            class="full-width"
          />
        </el-form-item>
        <el-form-item label="适用来源">
          <el-select v-model="form.appliesTo" multiple clearable class="full-width">
            <el-option label="全部来源" value="*" />
            <el-option
              v-for="item in sourceTypes"
              :key="item.code"
              :label="item.name"
              :value="item.code"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="说明">
          <el-input v-model="form.description" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sortOrder" :min="0" :max="9999" />
        </el-form-item>
        <el-form-item label="必填">
          <el-switch v-model="form.required" />
        </el-form-item>
        <el-form-item label="启用">
          <el-switch v-model="form.enabled" />
        </el-form-item>
        <el-form-item label="列表显示">
          <el-switch v-model="form.listVisible" />
        </el-form-item>
        <el-form-item label="可筛选">
          <el-switch v-model="form.filterable" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue';
import { ElMessage, ElMessageBox } from 'element-plus';
import http from '@/api/http';
import { hasPerm } from '@/stores/auth';

const FIELD_KEY_PATTERN = /^[A-Za-z][A-Za-z0-9_]{0,63}$/;
const FIELD_TYPE_LABELS = {
  TEXT: '文本',
  TEXTAREA: '多行',
  NUMBER: '数字',
  ENUM: '枚举',
  URL: 'URL',
};

const canEdit = computed(() => hasPerm('system.field-catalog.edit'));

const loading = ref(false);
const saving = ref(false);
const extFields = ref([]);
const coreFields = ref([]);
const activeTab = ref('ext');
const sourceTypes = ref([]);
const dialogVisible = ref(false);

function createEmptyForm() {
  return {
    id: undefined,
    fieldKey: '',
    label: '',
    fieldType: 'TEXT',
    options: [],
    appliesTo: ['*'],
    required: false,
    listVisible: true,
    filterable: false,
    enabled: true,
    builtin: false,
    sortOrder: 200,
    description: '',
  };
}

const form = reactive(createEmptyForm());

function fieldTypeLabel(type) {
  return FIELD_TYPE_LABELS[type || ''] || type || '-';
}

/** 将适用来源编码列表转换为可读名称 */
function appliesToText(codes) {
  if (!codes?.length || codes.includes('*')) return '全部';
  const nameMap = Object.fromEntries(sourceTypes.value.map((item) => [item.code, item.name]));
  return codes.map((code) => nameMap[code] || code).join('、');
}

async function loadCatalog() {
  loading.value = true;
  try {
    // 管理端字段目录返回 { coreFields, fields }；/source-types 返回启用来源类型数组
    const [fieldCatalog, enabledSources] = await Promise.all([
      http.get('/system/vuln-fields'),
      http.get('/source-types'),
    ]);
    coreFields.value = fieldCatalog?.coreFields || [];
    extFields.value = fieldCatalog?.fields || [];
    sourceTypes.value = enabledSources || [];
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    loading.value = false;
  }
}

function openCreateDialog() {
  Object.assign(form, createEmptyForm());
  dialogVisible.value = true;
}

function openEditDialog(row) {
  Object.assign(form, createEmptyForm(), {
    ...row,
    options: [...(row.options || [])],
    appliesTo: [...(row.appliesTo || ['*'])],
  });
  dialogVisible.value = true;
}

async function handleSave() {
  if (!form.fieldKey || !form.label) {
    ElMessage.warning('请填写标识和显示名');
    return;
  }
  if (!form.builtin && !FIELD_KEY_PATTERN.test(form.fieldKey)) {
    ElMessage.warning('标识须以字母开头，可含字母、数字、下划线，如 RB、requestUrl');
    return;
  }
  saving.value = true;
  try {
    const payload = {
      fieldKey: form.fieldKey,
      label: form.label,
      fieldType: form.fieldType,
      options: form.options,
      appliesTo: form.appliesTo?.length ? form.appliesTo : ['*'],
      required: form.required,
      listVisible: form.listVisible,
      filterable: form.filterable,
      enabled: form.enabled,
      sortOrder: form.sortOrder,
      description: form.description,
    };
    if (form.id) {
      await http.put(`/system/vuln-fields/${form.id}`, payload);
    } else {
      await http.post('/system/vuln-fields', payload);
    }
    ElMessage.success('已保存');
    dialogVisible.value = false;
    await loadCatalog();
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    saving.value = false;
  }
}

async function handleDelete(row) {
  if (!row.id) return;
  try {
    await ElMessageBox.confirm(
      `删除字段「${row.label}」？已有数据不会删，仅不再作为目录字段。`,
      '删除',
      { type: 'warning' },
    );
  } catch {
    return; // 用户取消删除
  }
  try {
    await http.delete(`/system/vuln-fields/${row.id}`);
    ElMessage.success('已删除');
    await loadCatalog();
  } catch (err) {
    ElMessage.error(err.message);
  }
}

onMounted(loadCatalog);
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

.catalog-card {
  background: var(--bg-elevated);
  border-radius: 8px;
  padding: 16px;
  color: var(--el-text-color-primary);
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.06);
}

.catalog-card :deep(.el-tabs__header) {
  margin-bottom: 12px;
}

.full-width {
  width: 100%;
}
</style>
