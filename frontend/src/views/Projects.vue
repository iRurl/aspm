<template>
  <div class="page">
    <!-- 页面标题与操作按钮 -->
    <div class="page-header">
      <h2 class="page-title">项目资产</h2>
      <div class="toolbar-actions">
        <el-button v-if="hasPerm('asset.projects.import')" @click="openImportDialog">Excel 导入</el-button>
        <el-button v-if="hasPerm('asset.projects.create')" type="primary" @click="openCreate">新增</el-button>
      </div>
    </div>

    <!-- 筛选条件 -->
    <el-card shadow="never" class="filter-card">
      <el-form inline @submit.prevent="applyFilter">
        <el-form-item label="关键词">
          <el-input
            v-model="filterForm.keyword"
            clearable
            placeholder="编码 / 名称"
            style="width: 180px"
            @keyup.enter="applyFilter"
          />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="filterForm.status" clearable placeholder="全部" style="width: 120px">
            <el-option v-for="item in STATUS_OPTIONS" :key="item" :label="item" :value="item" />
          </el-select>
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="filterForm.category" clearable placeholder="全部" style="width: 110px">
            <el-option v-for="item in CATEGORY_OPTIONS" :key="item" :label="item" :value="item" />
          </el-select>
        </el-form-item>
        <el-form-item label="业主部门">
          <el-tree-select
            v-model="filterForm.ownerDeptId"
            :data="orgTree"
            check-strictly
            filterable
            clearable
            default-expand-all
            :render-after-expand="false"
            :filter-node-method="filterOrgTreeNode"
            placeholder="全部"
            style="width: 160px"
          />
        </el-form-item>
        <el-form-item label="项目周期">
          <el-date-picker
            v-model="filterForm.dateRange"
            type="daterange"
            value-format="YYYY-MM-DD"
            range-separator="至"
            start-placeholder="开始"
            end-placeholder="结束"
            style="width: 260px"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="applyFilter">查询</el-button>
          <el-button @click="resetFilter">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 项目列表 -->
    <el-card shadow="never" class="table-card">
      <el-table v-loading="loading" :data="pagedRows" stripe table-layout="fixed">
        <el-table-column type="index" label="序号" width="64" :index="rowIndex" />
        <el-table-column prop="code" label="项目编号" width="150" show-overflow-tooltip />
        <el-table-column prop="name" label="项目名称" min-width="160" show-overflow-tooltip />
        <el-table-column prop="category" label="项目类型" width="90" show-overflow-tooltip />
        <el-table-column prop="status" label="项目状态" width="100" show-overflow-tooltip />
        <el-table-column label="业主部门" min-width="120" show-overflow-tooltip>
          <template #default="{ row }">{{ row.ownerDeptName || '—' }}</template>
        </el-table-column>
        <el-table-column label="开始时间" width="120">
          <template #default="{ row }">{{ row.startDate || '—' }}</template>
        </el-table-column>
        <el-table-column label="结束时间" width="120">
          <template #default="{ row }">{{ row.endDate || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <div class="ops">
              <el-button
                v-if="hasPerm('asset.projects.edit')"
                link
                type="primary"
                @click="openEdit(row)"
              >编辑</el-button>
              <el-button
                v-if="hasPerm('profile.security')"
                link
                type="primary"
                @click="router.push(`/profiles/security?scopeType=PROJECT&scopeId=${row.id}`)"
              >漏洞画像</el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination
          v-model:current-page="currentPage"
          v-model:page-size="pageSize"
          :total="filteredRows.length"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next"
          background
        />
      </div>
    </el-card>

    <!-- 新增 / 编辑项目抽屉 -->
    <el-drawer v-model="drawerVisible" :title="editingRow ? `编辑项目 · ${form.name || form.code}` : '新增项目'" size="640px">
      <el-form label-position="top" class="asset-form">
        <div class="form-section">
          <div class="form-section-title">基础信息</div>
          <div class="form-grid">
            <el-form-item label="项目编号" required>
              <el-input v-model="form.code" :disabled="!!editingRow" placeholder="创建后不可修改" />
            </el-form-item>
            <el-form-item label="项目名称" required>
              <el-input v-model="form.name" />
            </el-form-item>
            <el-form-item label="项目类型">
              <el-select v-model="form.category" clearable style="width: 100%">
                <el-option v-for="item in CATEGORY_OPTIONS" :key="item" :label="item" :value="item" />
              </el-select>
            </el-form-item>
            <el-form-item label="项目状态" required>
              <el-select v-model="form.status" style="width: 100%">
                <el-option v-for="item in STATUS_OPTIONS" :key="item" :label="item" :value="item" />
              </el-select>
            </el-form-item>
            <el-form-item label="项目阶段">
              <el-select v-model="form.phase" clearable style="width: 100%">
                <el-option v-for="item in PHASE_OPTIONS" :key="item" :label="item" :value="item" />
              </el-select>
            </el-form-item>
            <el-form-item label="建设方式">
              <el-select v-model="form.buildMethod" clearable style="width: 100%">
                <el-option v-for="item in BUILD_METHOD_OPTIONS" :key="item" :label="item" :value="item" />
              </el-select>
            </el-form-item>
            <el-form-item label="开始时间">
              <el-date-picker
                v-model="form.startDate"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="选择开始日期"
                style="width: 100%"
              />
            </el-form-item>
            <el-form-item label="结束时间">
              <el-date-picker
                v-model="form.endDate"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="选择结束日期"
                style="width: 100%"
              />
            </el-form-item>
          </div>
          <el-form-item label="项目说明">
            <el-input v-model="form.description" type="textarea" :rows="3" placeholder="项目背景、范围与目标" />
          </el-form-item>
        </div>

        <div class="form-section">
          <div class="form-section-title">组织与负责人</div>
          <div class="form-grid">
            <el-form-item label="业主部门">
              <el-tree-select
                v-model="form.ownerDeptId"
                :data="orgTree"
                check-strictly
                filterable
                clearable
                default-expand-all
                :render-after-expand="false"
                :filter-node-method="filterOrgTreeNode"
                placeholder="请选择部门"
                style="width: 100%"
              />
            </el-form-item>
            <el-form-item label="项目经理">
              <el-select v-model="form.pmUserId" clearable filterable style="width: 100%">
                <el-option v-for="u in userOptions" :key="u.id" :label="formatUserLabel(u)" :value="u.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="技术经理">
              <el-select v-model="form.techManagerUserId" clearable filterable style="width: 100%">
                <el-option v-for="u in userOptions" :key="u.id" :label="formatUserLabel(u)" :value="u.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="业务经理">
              <el-select v-model="form.bizManagerUserId" clearable filterable style="width: 100%">
                <el-option v-for="u in userOptions" :key="u.id" :label="formatUserLabel(u)" :value="u.id" />
              </el-select>
            </el-form-item>
          </div>
        </div>

        <div class="form-section">
          <div class="form-section-title">关联应用</div>
          <p class="form-hint">本项目关联的应用系统；漏洞分派与整改范围可挂载到应用层级。</p>
          <el-form-item label="应用系统">
            <el-select
              v-model="form.appSystemIds"
              multiple
              filterable
              clearable
              style="width: 100%"
              placeholder="选择关联应用系统"
            >
              <el-option v-for="s in appSystems" :key="s.id" :label="`${s.name} (${s.code})`" :value="s.id" />
            </el-select>
          </el-form-item>
        </div>

        <el-form-item>
          <el-button type="primary" :loading="saving" @click="saveForm">保存</el-button>
          <el-button @click="drawerVisible = false">取消</el-button>
        </el-form-item>
      </el-form>
    </el-drawer>

    <!-- Excel 导入弹窗 -->
    <el-dialog v-model="importVisible" title="Excel 导入项目资产" width="520px" destroy-on-close>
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
import { useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import {
  fetchProjects,
  createProject,
  updateProject,
  fetchAppSystems,
  downloadProjectImportTemplate,
  importProjects
} from '@/api/asset';
import http from '@/api/http';
import { hasPerm } from '@/stores/auth';
import { buildOrgTree, filterOrgTreeNode, isOrgInSelectedScope } from '@/utils/org';

const router = useRouter();

const CATEGORY_OPTIONS = ['甲类', '乙类'];
const STATUS_OPTIONS = ['进行中', '已结束', '已关闭', '已暂停', '已取消'];
const PHASE_OPTIONS = ['立项', '建设', '测试', '上线', '运维', '收尾'];
const BUILD_METHOD_OPTIONS = ['自建', '外采', '合作建设'];

// ---------- 列表、筛选与分页 ----------
const projects = ref([]);
const appSystems = ref([]);
const orgUnits = ref([]);
const userOptions = ref([]);
const loading = ref(false);

const defaultFilter = () => ({ keyword: '', status: '', category: '', ownerDeptId: undefined, dateRange: null });
const filterForm = reactive(defaultFilter());
const appliedFilter = reactive(defaultFilter());
const currentPage = ref(1);
const pageSize = ref(20);

const orgTree = computed(() => buildOrgTree(orgUnits.value));

const filteredRows = computed(() => {
  const keyword = appliedFilter.keyword.trim().toLowerCase();
  const [rangeStart, rangeEnd] = appliedFilter.dateRange || [];
  return projects.value.filter((row) => {
    if (appliedFilter.status && row.status !== appliedFilter.status) return false;
    if (appliedFilter.category && row.category !== appliedFilter.category) return false;
    if (!isOrgInSelectedScope(orgUnits.value, appliedFilter.ownerDeptId, row.ownerDeptId)) return false;
    if (keyword && !`${row.code || ''} ${row.name || ''}`.toLowerCase().includes(keyword)) return false;
    if (rangeStart || rangeEnd) {
      if (!row.startDate && !row.endDate) return false;
      const minStart = rangeStart || '0000-01-01';
      const maxEnd = rangeEnd || '9999-12-31';
      const itemStart = row.startDate || '0000-01-01';
      if ((row.endDate || '9999-12-31') < minStart || itemStart > maxEnd) return false;
    }
    return true;
  });
});

const pagedRows = computed(() => {
  const start = (currentPage.value - 1) * pageSize.value;
  return filteredRows.value.slice(start, start + pageSize.value);
});

function applyFilter() {
  Object.assign(appliedFilter, {
    keyword: filterForm.keyword,
    status: filterForm.status,
    category: filterForm.category,
    ownerDeptId: filterForm.ownerDeptId,
    dateRange: filterForm.dateRange ? [...filterForm.dateRange] : null
  });
  currentPage.value = 1;
}

function resetFilter() {
  Object.assign(filterForm, defaultFilter());
  applyFilter();
}

function rowIndex(index) {
  return (currentPage.value - 1) * pageSize.value + index + 1;
}

// ---------- 新增 / 编辑表单 ----------
const drawerVisible = ref(false);
const saving = ref(false);
const editingRow = ref(null);

const defaultForm = () => ({
  code: '',
  name: '',
  category: '甲类',
  status: '进行中',
  phase: null,
  buildMethod: null,
  startDate: null,
  endDate: null,
  description: '',
  ownerDeptId: undefined,
  pmUserId: undefined,
  techManagerUserId: undefined,
  bizManagerUserId: undefined,
  appSystemIds: []
});
const form = reactive(defaultForm());

function formatUserLabel(user) {
  const displayName = (user?.displayName || '').trim();
  const username = (user?.username || '').trim();
  return displayName && username ? `${displayName}（${username}）` : displayName || username || '';
}

async function loadAll() {
  loading.value = true;
  try {
    const [projectList, systemList, orgList, userList] = await Promise.all([
      fetchProjects(),
      fetchAppSystems(),
      http.get('/system/org-units'),
      http.get('/system/users')
    ]);
    projects.value = projectList || [];
    appSystems.value = systemList || [];
    orgUnits.value = orgList || [];
    userOptions.value = userList || [];
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    loading.value = false;
  }
}

function openCreate() {
  editingRow.value = null;
  Object.assign(form, defaultForm());
  drawerVisible.value = true;
}

function openEdit(row) {
  editingRow.value = row;
  Object.assign(form, {
    code: row.code,
    name: row.name,
    category: row.category || null,
    status: row.status || '进行中',
    phase: row.phase || null,
    buildMethod: row.buildMethod || null,
    startDate: row.startDate || null,
    endDate: row.endDate || null,
    description: row.description || '',
    ownerDeptId: row.ownerDeptId ?? undefined,
    pmUserId: row.pmUserId ?? undefined,
    techManagerUserId: row.techManagerUserId ?? undefined,
    bizManagerUserId: row.bizManagerUserId ?? undefined,
    appSystemIds: [...(row.appSystemIds || [])]
  });
  drawerVisible.value = true;
}

async function saveForm() {
  if (!form.code?.trim() || !form.name?.trim()) {
    ElMessage.warning('请填写项目编号与名称');
    return;
  }
  if (!form.status) {
    ElMessage.warning('请选择项目状态');
    return;
  }
  if (form.startDate && form.endDate && form.endDate < form.startDate) {
    ElMessage.warning('结束时间不能早于开始时间');
    return;
  }
  saving.value = true;
  try {
    const payload = {
      code: form.code.trim(),
      name: form.name.trim(),
      category: form.category,
      status: form.status,
      phase: form.phase,
      buildMethod: form.buildMethod,
      startDate: form.startDate || null,
      endDate: form.endDate || null,
      description: form.description || null,
      ownerDeptId: form.ownerDeptId ?? null,
      pmUserId: form.pmUserId ?? null,
      techManagerUserId: form.techManagerUserId ?? null,
      bizManagerUserId: form.bizManagerUserId ?? null,
      appSystemIds: form.appSystemIds
    };
    if (editingRow.value) {
      await updateProject(editingRow.value.id, payload);
    } else {
      await createProject(payload);
    }
    ElMessage.success('已保存');
    drawerVisible.value = false;
    loadAll();
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    saving.value = false;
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
    await downloadProjectImportTemplate();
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
    const result = await importProjects(rawFile);
    importResult.value = result;
    if (result.success > 0) {
      ElMessage.success(`成功导入 ${result.success} 条`);
      loadAll();
    } else if (result.failed === 0 && result.skipped > 0) {
      ElMessage.info(`全部跳过（已存在）${result.skipped} 条`);
    } else {
      ElMessage.warning('导入完成，请查看失败明细');
    }
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    importing.value = false;
  }
}

onMounted(loadAll);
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
.ops {
  display: flex;
  flex-wrap: nowrap;
  align-items: center;
  white-space: nowrap;
  gap: 4px;
}
.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}
.form-section {
  margin-bottom: 20px;
  padding-bottom: 8px;
  border-bottom: 1px solid #eef2f7;
}
.form-section:last-of-type {
  border-bottom: none;
}
.form-section-title {
  font-weight: 600;
  font-size: 14px;
  color: var(--el-text-color-primary);
  margin-bottom: 12px;
}
.form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0 16px;
}
.form-hint {
  margin: 0 0 10px;
  font-size: 12px;
  color: #6b7280;
  line-height: 1.5;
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
  color: var(--text-secondary);
}
.import-errors {
  margin: 8px 0 0;
  padding-left: 18px;
  color: #b42318;
  max-height: 180px;
  overflow: auto;
}
</style>
