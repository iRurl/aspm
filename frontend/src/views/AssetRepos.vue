<template>
  <div class="page">
    <!-- 页面标题与操作按钮 -->
    <div class="page-header">
      <h2 class="page-title">仓库地址管理</h2>
      <div class="toolbar-actions">
        <el-button v-if="hasPerm('asset.repos.import')" @click="openImportDialog">Excel 导入</el-button>
      </div>
    </div>

    <!-- 筛选条件（后端过滤） -->
    <el-card shadow="never" class="filter-card">
      <el-form inline @submit.prevent="loadList">
        <el-form-item label="关键词">
          <el-input
            v-model="filterForm.keyword"
            clearable
            placeholder="系统 / 编码 / 地址 / 分支 / 账号"
            style="width: 260px"
            @keyup.enter="loadList"
          />
        </el-form-item>
        <el-form-item label="归属">
          <el-select v-model="filterForm.scopeType" clearable placeholder="全部" style="width: 140px">
            <el-option label="应用系统" value="APP_SYSTEM" />
            <el-option label="系统模块" value="APP_SUBSYSTEM" />
          </el-select>
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="filterForm.repoType" clearable placeholder="全部" style="width: 120px">
            <el-option label="Git" value="GIT" />
            <el-option label="SVN" value="SVN" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="loadList">查询</el-button>
          <el-button @click="resetFilter">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 仓库列表 -->
    <el-card shadow="never" class="table-card">
      <p class="hint">仅平台管理员可查询、编辑和导入全部仓库。列表不显示密码，编辑时留空则不修改原密码。</p>
      <el-table v-loading="loading" :data="pagedRows" stripe border size="small">
        <el-table-column label="归属" width="100">
          <template #default="{ row }">{{ row.scopeType === 'APP_SUBSYSTEM' ? '系统模块' : '应用系统' }}</template>
        </el-table-column>
        <el-table-column label="应用系统" min-width="120" show-overflow-tooltip>
          <template #default="{ row }">{{ row.appSystemName || '—' }}</template>
        </el-table-column>
        <el-table-column label="名称" min-width="140" show-overflow-tooltip>
          <template #default="{ row }">{{ row.scopeName || '—' }}</template>
        </el-table-column>
        <el-table-column label="编码" min-width="140" show-overflow-tooltip>
          <template #default="{ row }">{{ row.scopeCode || '—' }}</template>
        </el-table-column>
        <el-table-column label="类型" width="72">
          <template #default="{ row }">{{ row.repoType === 'SVN' ? 'SVN' : 'Git' }}</template>
        </el-table-column>
        <el-table-column prop="repoUrl" label="地址" min-width="220" show-overflow-tooltip />
        <el-table-column label="分支" width="110" show-overflow-tooltip>
          <template #default="{ row }">{{ row.branch || '—' }}</template>
        </el-table-column>
        <el-table-column label="账号" width="110" show-overflow-tooltip>
          <template #default="{ row }">{{ row.username || '—' }}</template>
        </el-table-column>
        <el-table-column label="密码" width="88" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.passwordSet" size="small" type="success">已设置</el-tag>
            <span v-else>未设置</span>
          </template>
        </el-table-column>
        <el-table-column label="备注" min-width="120" show-overflow-tooltip>
          <template #default="{ row }">{{ row.remark || '—' }}</template>
        </el-table-column>
        <el-table-column label="更新时间" width="168" show-overflow-tooltip>
          <template #default="{ row }">{{ formatDateTime(row.updatedAt) }}</template>
        </el-table-column>
        <el-table-column v-if="canEditRepo" label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <div class="ops">
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination
          v-model:current-page="currentPage"
          v-model:page-size="pageSize"
          :total="rows.length"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next"
          background
        />
      </div>
    </el-card>

    <!-- 编辑仓库弹窗 -->
    <el-dialog v-model="editVisible" title="编辑仓库" width="520px" append-to-body destroy-on-close>
      <el-form label-width="90px">
        <el-form-item label="归属">
          <el-input :model-value="scopeLabel" disabled />
        </el-form-item>
        <el-form-item label="类型" required>
          <el-select v-model="form.repoType" style="width: 100%">
            <el-option label="Git" value="GIT" />
            <el-option label="SVN" value="SVN" />
          </el-select>
        </el-form-item>
        <el-form-item label="仓库地址" required>
          <el-input v-model="form.repoUrl" maxlength="1024" />
        </el-form-item>
        <el-form-item label="分支">
          <el-input v-model="form.branch" maxlength="256" placeholder="Git 分支，或 SVN 路径，可空" />
        </el-form-item>
        <el-form-item label="用户名">
          <el-input v-model="form.username" maxlength="256" autocomplete="off" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            maxlength="512"
            autocomplete="new-password"
            :placeholder="editingRepo?.passwordSet ? '已设置，留空则不修改' : '可选'"
          />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" maxlength="512" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveRepo">保存</el-button>
      </template>
    </el-dialog>

    <!-- Excel 导入弹窗 -->
    <el-dialog v-model="importVisible" title="Excel 导入仓库地址" width="520px" destroy-on-close>
      <div class="import-actions">
        <el-button @click="downloadTemplate">下载模板与示例</el-button>
        <el-upload :show-file-list="false" :auto-upload="false" accept=".xlsx" :on-change="handleImportFile">
          <el-button type="primary" :loading="importing">选择文件并导入</el-button>
        </el-upload>
      </div>
      <div v-if="importResult" class="import-result">
        <p>
          成功 <strong>{{ importResult.success }}</strong>， 跳过
          <strong>{{ importResult.skipped }}</strong>， 失败 <strong>{{ importResult.failed }}</strong>
        </p>
        <ul v-if="importResult.errors?.length" class="import-errors">
          <li v-for="(msg, idx) in importResult.errors.slice(0, 20)" :key="idx">{{ msg }}</li>
          <li v-if="importResult.errors.length > 20">…其余 {{ importResult.errors.length - 20 }} 条略</li>
        </ul>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue';
import { ElMessage, ElMessageBox } from 'element-plus';
import {
  fetchRepos,
  updateAppSystemRepo,
  updateAppSubsystemRepo,
  deleteAppSystemRepo,
  deleteAppSubsystemRepo,
  downloadRepoImportTemplate,
  importRepos
} from '@/api/asset';
import { authState, hasPerm } from '@/stores/auth';

const canEditRepo = computed(
  () => authState.roles.includes('PLATFORM_ADMIN') || hasPerm('asset.repos.edit')
);

// ---------- 列表查询与分页 ----------
const rows = ref([]);
const loading = ref(false);
const currentPage = ref(1);
const pageSize = ref(10);
const filterForm = reactive({ keyword: '', scopeType: '', repoType: '' });

const pagedRows = computed(() => {
  const start = (currentPage.value - 1) * pageSize.value;
  return rows.value.slice(start, start + pageSize.value);
});

function formatDateTime(value) {
  if (!value) return '—';
  const date = value instanceof Date ? value : new Date(value);
  if (Number.isNaN(date.getTime())) return String(value);
  const pad = (n) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`;
}

async function loadList() {
  loading.value = true;
  try {
    rows.value = await fetchRepos({
      keyword: filterForm.keyword.trim() || undefined,
      scopeType: filterForm.scopeType || undefined,
      repoType: filterForm.repoType || undefined
    });
    currentPage.value = 1;
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    loading.value = false;
  }
}

function resetFilter() {
  Object.assign(filterForm, { keyword: '', scopeType: '', repoType: '' });
  loadList();
}

// ---------- 编辑与删除 ----------
const editVisible = ref(false);
const saving = ref(false);
const editingRepo = ref(null);
const form = reactive({
  repoType: 'GIT',
  repoUrl: '',
  branch: '',
  username: '',
  password: '',
  remark: ''
});

const scopeLabel = computed(() => {
  const repo = editingRepo.value;
  if (!repo) return '';
  return `${repo.scopeType === 'APP_SUBSYSTEM' ? '系统模块' : '应用系统'} · ${repo.scopeName || repo.scopeCode || ''}`;
});

function openEdit(row) {
  editingRepo.value = row;
  Object.assign(form, {
    repoType: row.repoType || 'GIT',
    repoUrl: row.repoUrl || '',
    branch: row.branch || '',
    username: row.username || '',
    password: '',
    remark: row.remark || ''
  });
  editVisible.value = true;
}

async function saveRepo() {
  const repo = editingRepo.value;
  if (!repo) return;
  if (!form.repoUrl.trim()) {
    ElMessage.warning('请填写仓库地址');
    return;
  }
  saving.value = true;
  try {
    const payload = {
      repoType: form.repoType,
      repoUrl: form.repoUrl.trim(),
      branch: form.branch.trim() || null,
      username: form.username.trim() || null,
      password: form.password,
      remark: form.remark.trim() || null
    };
    if (repo.scopeType === 'APP_SUBSYSTEM') {
      await updateAppSubsystemRepo(repo.scopeId, repo.id, payload);
    } else {
      await updateAppSystemRepo(repo.scopeId, repo.id, payload);
    }
    ElMessage.success('已保存');
    editVisible.value = false;
    await loadList();
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    saving.value = false;
  }
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`删除仓库「${row.repoUrl}」？`, '确认删除', { type: 'warning' });
  } catch {
    return; // 用户取消删除
  }
  try {
    if (row.scopeType === 'APP_SUBSYSTEM') {
      await deleteAppSubsystemRepo(row.scopeId, row.id);
    } else {
      await deleteAppSystemRepo(row.scopeId, row.id);
    }
    ElMessage.success('已删除');
    await loadList();
  } catch (err) {
    ElMessage.error(err.message);
  }
}

// ---------- Excel 导入 ----------
const importVisible = ref(false);
const importing = ref(false);
const importResult = ref(null);

function openImportDialog() {
  importResult.value = null;
  importVisible.value = true;
}

async function downloadTemplate() {
  try {
    await downloadRepoImportTemplate();
    ElMessage.success('模板已下载');
  } catch (err) {
    ElMessage.error(err.message);
  }
}

async function handleImportFile(uploadFile) {
  const rawFile = uploadFile.raw;
  if (!rawFile) return;
  importing.value = true;
  importResult.value = null;
  try {
    const result = await importRepos(rawFile);
    importResult.value = result;
    if (result.success > 0) {
      ElMessage.success(`成功导入 ${result.success} 条`);
      loadList();
    } else {
      ElMessage.warning('导入完成，请查看失败明细');
    }
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    importing.value = false;
  }
}

onMounted(loadList);
</script>

<style scoped>
.page {
  color: var(--el-text-color-primary);
}
.page-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 14px;
  flex-wrap: wrap;
  gap: 12px;
}
.page-title {
  font-size: 18px;
  font-weight: 600;
  margin: 0;
}
.toolbar-actions {
  display: flex;
  gap: 8px;
  align-items: center;
}
.filter-card,
.table-card {
  background: var(--bg-elevated);
  border-radius: 8px;
  margin-bottom: 12px;
}
.hint {
  margin: 0 0 12px;
  color: var(--el-text-color-secondary);
  font-size: 13px;
}
.ops {
  display: inline-flex;
  flex-wrap: nowrap;
  gap: 4px;
  white-space: nowrap;
}
.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}
.import-actions {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  align-items: center;
}
.import-result {
  margin-top: 14px;
  font-size: 13px;
}
.import-errors {
  margin: 8px 0 0;
  padding-left: 18px;
  max-height: 180px;
  overflow: auto;
}
</style>
