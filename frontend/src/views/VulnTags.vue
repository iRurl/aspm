<template>
  <div class="page">
    <div class="page-topbar">
      <h1 class="page-title">漏洞标签</h1>
      <div class="toolbar-actions">
        <el-button type="primary" @click="openCreateDialog">新增标签</el-button>
        <el-button @click="loadTags">刷新</el-button>
      </div>
    </div>

    <div class="page-body">
      <section class="tag-card">
        <p class="hint">
          标签用于给漏洞打自定义标记，可多选。停用后不能再新打，已打上的仍然显示。仍被漏洞使用的标签不能删除。
        </p>

        <el-table v-loading="loading" :data="tags" stripe>
          <el-table-column label="名称" min-width="160">
            <template #default="{ row }">
              <span class="tag-chip" :style="getTagStyle(row.color)">{{ row.name }}</span>
            </template>
          </el-table-column>

          <el-table-column label="颜色" width="140">
            <template #default="{ row }">
              <el-color-picker :model-value="row.color" @change="(val) => handleColorChange(row, val)" />
            </template>
          </el-table-column>

          <el-table-column label="启用" width="100">
            <template #default="{ row }">
              <el-switch :model-value="row.enabled" @change="(val) => handleEnabledChange(row, val)" />
            </template>
          </el-table-column>

          <el-table-column label="操作" width="100">
            <template #default="{ row }">
              <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </section>
    </div>

    <!-- 新增标签弹窗 -->
    <el-dialog v-model="dialogVisible" title="新增标签" width="420px" destroy-on-close>
      <el-form label-width="72px" @submit.prevent>
        <el-form-item label="名称" required>
          <el-input v-model="form.name" maxlength="32" show-word-limit />
        </el-form-item>
        <el-form-item label="颜色">
          <el-color-picker v-model="form.color" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleCreate">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue';
import { ElMessage, ElMessageBox } from 'element-plus';
import { fetchVulnTags, createVulnTag, updateVulnTag, deleteVulnTag } from '@/api/vuln';
import { getTagStyle } from '@/utils/tagStyle';

const DEFAULT_COLOR = '#1B3A5F';

const tags = ref([]);
const loading = ref(false);
const dialogVisible = ref(false);
const saving = ref(false);
const form = reactive({ name: '', color: DEFAULT_COLOR });

async function loadTags() {
  loading.value = true;
  try {
    tags.value = (await fetchVulnTags(false)) || [];
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    loading.value = false;
  }
}

function openCreateDialog() {
  form.name = '';
  form.color = DEFAULT_COLOR;
  dialogVisible.value = true;
}

async function handleCreate() {
  if (!form.name.trim()) {
    ElMessage.warning('请填写标签名称');
    return;
  }
  saving.value = true;
  try {
    await createVulnTag({ name: form.name.trim(), color: form.color, catalog: true });
    ElMessage.success('已新增');
    dialogVisible.value = false;
    await loadTags();
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    saving.value = false;
  }
}

async function handleColorChange(row, color) {
  if (!color) return;
  try {
    await updateVulnTag(row.id, { color });
    row.color = color;
  } catch (err) {
    ElMessage.error(err.message);
  }
}

async function handleEnabledChange(row, enabled) {
  try {
    await updateVulnTag(row.id, { enabled });
    row.enabled = enabled;
  } catch (err) {
    ElMessage.error(err.message);
  }
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`删除标签「${row.name}」？`, '删除标签', { type: 'warning' });
  } catch {
    return; // 用户取消删除
  }
  try {
    await deleteVulnTag(row.id);
    ElMessage.success('已删除');
    await loadTags();
  } catch (err) {
    ElMessage.error(err.message);
  }
}

onMounted(loadTags);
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
  flex-wrap: wrap;
  gap: 12px;
  margin-bottom: 16px;
}

.page-title {
  margin: 0;
  font-size: 18px;
  font-weight: 600;
}

.toolbar-actions {
  display: flex;
  gap: 8px;
}

.tag-card {
  background: var(--bg-elevated);
  border-radius: 8px;
  padding: 16px;
  color: var(--el-text-color-primary);
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.06);
}

.hint {
  margin: 0 0 12px;
  color: var(--el-text-color-secondary);
  font-size: 13px;
}

.tag-chip {
  display: inline-flex;
  align-items: center;
  height: 24px;
  padding: 0 10px;
  border: 1px solid transparent;
  border-radius: 4px;
  font-size: 12px;
  line-height: 1;
}
</style>
