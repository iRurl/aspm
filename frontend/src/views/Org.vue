<template>
  <div class="page">
    <!-- 页面标题与操作 -->
    <div class="topbar-card">
      <h2 class="page-title">组织架构</h2>
      <div class="topbar-actions">
        <el-button v-if="hasPerm('system.org.import')" @click="importVisible = true">Excel 导入</el-button>
        <el-button v-if="hasPerm('system.org.create')" type="primary" @click="openCreate">新建部门</el-button>
      </div>
    </div>

    <div class="org-layout" :class="{ 'tree-hidden': !treeVisible }">
      <!-- 左侧组织树 -->
      <el-card v-if="treeVisible" shadow="never" class="tree-panel">
        <template #header>
          <div class="panel-head">
            <span>组织树</span>
            <div class="panel-actions">
              <el-button link type="primary" @click="clearTreeSelection">全部</el-button>
              <el-button link type="primary" @click="treeVisible = false">隐藏组织树</el-button>
            </div>
          </div>
        </template>
        <el-input v-model="treeKeyword" clearable placeholder="筛选树节点" style="margin-bottom: 8px" />
        <el-tree
          ref="treeRef"
          :data="orgTreeData"
          node-key="id"
          highlight-current
          default-expand-all
          :expand-on-click-node="false"
          :filter-node-method="filterTreeNode"
          :props="{ label: 'label', children: 'children' }"
          @node-click="handleNodeClick"
        />
      </el-card>
      <button
        v-else
        type="button"
        class="tree-reopen"
        title="展开组织树"
        aria-label="展开组织树"
        @click="treeVisible = true"
      >
        <el-icon class="reopen-icon"><Expand /></el-icon>
        <span class="reopen-text"><span>组</span><span>织</span><span>树</span></span>
      </button>

      <!-- 右侧查询与部门表格 -->
      <div class="main-panel">
        <el-card shadow="never" class="query-card">
          <el-form class="query-form" @submit.prevent="applyFilter">
            <el-form-item label="编码">
              <el-input v-model="filterForm.code" clearable placeholder="部门编码" style="width: 140px" />
            </el-form-item>
            <el-form-item label="名称">
              <el-input v-model="filterForm.name" clearable placeholder="部门名称" style="width: 160px" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" @click="applyFilter">查询</el-button>
              <el-button @click="resetFilter">重置</el-button>
            </el-form-item>
          </el-form>
        </el-card>

        <el-card shadow="never" class="table-card">
          <div v-if="selectedTreeNode" class="filter-tip">
            当前筛选：{{ selectedTreeNode.label }}（含下级）· 共 {{ filteredRows.length }} 条
          </div>
          <div class="table-wrap">
            <el-table v-loading="loading" :data="pagedRows" stripe style="width: 100%">
              <el-table-column prop="id" label="ID" width="70" />
              <el-table-column prop="code" label="编码" width="140" show-overflow-tooltip />
              <el-table-column prop="name" label="名称" min-width="140" show-overflow-tooltip />
              <el-table-column label="上级部门" min-width="140" show-overflow-tooltip>
                <template #default="{ row }">
                  <el-tooltip
                    v-if="row.parentId"
                    :content="deptFullPath(row.parentId)"
                    placement="top"
                    effect="dark"
                  >
                    <span class="dept-name">{{ parentDeptName(row.parentId) }}</span>
                  </el-tooltip>
                  <span v-else class="muted">（根节点）</span>
                </template>
              </el-table-column>
              <el-table-column label="操作" width="140" fixed="right">
                <template #default="{ row }">
                  <el-button
                    v-if="hasPerm('system.org.edit')"
                    link
                    type="primary"
                    @click="openEdit(row)"
                  >编辑</el-button>
                  <el-button
                    v-if="hasPerm('system.org.delete')"
                    link
                    type="danger"
                    @click="handleDelete(row)"
                  >删除</el-button>
                </template>
              </el-table-column>
            </el-table>
          </div>
          <div class="pager-bar">
            <el-pagination
              v-model:current-page="currentPage"
              v-model:page-size="pageSize"
              background
              layout="total, sizes, prev, pager, next, jumper"
              :total="filteredRows.length"
              :page-sizes="[10, 20, 50]"
            />
          </div>
        </el-card>
      </div>
    </div>

    <!-- 新建 / 编辑部门抽屉 -->
    <el-drawer v-model="drawerVisible" :title="editingDept ? '编辑部门' : '新建部门'" size="420px">
      <el-form label-width="90px">
        <el-form-item label="编码">
          <el-input v-model="form.code" :disabled="!!editingDept" />
        </el-form-item>
        <el-form-item label="名称">
          <el-input v-model="form.name" />
        </el-form-item>
        <el-form-item label="上级部门">
          <el-tree-select
            v-model="form.parentId"
            :data="parentTreeOptions"
            check-strictly
            filterable
            clearable
            default-expand-all
            placeholder="请选择上级部门（可空为根）"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="saving" @click="saveDept">保存</el-button>
        </el-form-item>
      </el-form>
    </el-drawer>

    <!-- Excel 导入弹窗 -->
    <el-dialog v-model="importVisible" title="Excel 导入组织架构" width="520px" destroy-on-close>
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
import { computed, onMounted, reactive, ref, watch } from 'vue';
import { ElMessage, ElMessageBox } from 'element-plus';
import http from '@/api/http';
import { hasPerm } from '@/stores/auth';
import { buildOrgTree, collectOrgSubtreeIds } from '@/utils/org';
import { saveBlob } from '@/utils/download';

// ---------- 基础数据与树状态 ----------
const loading = ref(false);
const orgUnits = ref([]);
const treeRef = ref();
const treeKeyword = ref('');
const treeVisible = ref(true);
const selectedOrgId = ref(null);
const selectedTreeNode = ref(null);
const currentPage = ref(1);
const pageSize = ref(20);

const defaultFilter = () => ({ code: '', name: '' });
const filterForm = reactive(defaultFilter());
const appliedFilter = reactive(defaultFilter());

const orgUnitMap = computed(() => new Map(orgUnits.value.map((item) => [item.id, item])));

// el-tree 使用 id/label 结构
const orgTreeData = computed(() =>
  buildOrgTree(orgUnits.value).map(function toTreeNode(node) {
    return {
      id: node.value,
      label: node.label,
      ...(node.children ? { children: node.children.map(toTreeNode) } : {})
    };
  })
);

// 上级部门下拉：排除当前编辑节点自身及其子孙，避免循环挂载
const parentTreeOptions = computed(() => {
  const excludeIds = editingDept.value
    ? collectOrgSubtreeIds(orgUnits.value, editingDept.value.id)
    : new Set();
  const filtered = orgUnits.value.filter((item) => !excludeIds.has(item.id));
  return buildOrgTree(filtered);
});

const filteredRows = computed(() => {
  let list = orgUnits.value;
  if (selectedOrgId.value != null) {
    const subtreeIds = collectOrgSubtreeIds(orgUnits.value, selectedOrgId.value);
    list = list.filter((item) => subtreeIds.has(item.id));
  }
  const codeKeyword = appliedFilter.code.trim().toLowerCase();
  const nameKeyword = appliedFilter.name.trim().toLowerCase();
  if (codeKeyword) list = list.filter((item) => item.code.toLowerCase().includes(codeKeyword));
  if (nameKeyword) list = list.filter((item) => item.name.toLowerCase().includes(nameKeyword));
  return list;
});

const pagedRows = computed(() => {
  const start = (currentPage.value - 1) * pageSize.value;
  return filteredRows.value.slice(start, start + pageSize.value);
});

// 过滤结果或每页条数变化时，校正当前页码
watch(filteredRows, (list) => {
  const maxPage = Math.max(1, Math.ceil(list.length / pageSize.value) || 1);
  if (currentPage.value > maxPage) currentPage.value = maxPage;
});
watch(pageSize, () => {
  currentPage.value = 1;
});
watch(treeKeyword, (val) => {
  treeRef.value?.filter(val);
});

function filterTreeNode(query, nodeData) {
  return query ? nodeData.label.toLowerCase().includes(query.toLowerCase()) : true;
}

function parentDeptName(deptId) {
  if (!deptId) return '-';
  return orgUnitMap.value.get(deptId)?.name || `部门#${deptId}`;
}

function deptFullPath(deptId) {
  if (!deptId) return '-';
  const names = [];
  const visited = new Set();
  let current = orgUnitMap.value.get(deptId);
  while (current && !visited.has(current.id)) {
    visited.add(current.id);
    names.unshift(current.name);
    current = current.parentId ? orgUnitMap.value.get(current.parentId) : undefined;
  }
  return names.join(' / ') || '-';
}

function handleNodeClick(nodeData) {
  selectedOrgId.value = nodeData.id;
  selectedTreeNode.value = nodeData;
  currentPage.value = 1;
}

function clearTreeSelection() {
  selectedOrgId.value = null;
  selectedTreeNode.value = null;
  treeRef.value?.setCurrentKey(undefined);
}

function applyFilter() {
  appliedFilter.code = filterForm.code;
  appliedFilter.name = filterForm.name;
  currentPage.value = 1;
}

function resetFilter() {
  Object.assign(filterForm, defaultFilter());
  Object.assign(appliedFilter, defaultFilter());
  currentPage.value = 1;
  clearTreeSelection();
}

// ---------- 数据加载与增删改 ----------
async function loadOrgUnits() {
  loading.value = true;
  try {
    orgUnits.value = await http.get('/system/org-units');
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    loading.value = false;
  }
}

const drawerVisible = ref(false);
const saving = ref(false);
const editingDept = ref(null);
const form = reactive({ code: '', name: '', parentId: undefined });

function openCreate() {
  editingDept.value = null;
  Object.assign(form, {
    code: '',
    name: '',
    parentId: selectedOrgId.value ?? orgUnits.value.find((item) => !item.parentId)?.id
  });
  drawerVisible.value = true;
}

function openEdit(row) {
  editingDept.value = row;
  Object.assign(form, { code: row.code, name: row.name, parentId: row.parentId });
  drawerVisible.value = true;
}

async function saveDept() {
  if (!form.name.trim() || (!editingDept.value && !form.code.trim())) {
    ElMessage.warning('请填写编码和名称');
    return;
  }
  saving.value = true;
  try {
    if (editingDept.value) {
      await http.put(`/system/org-units/${editingDept.value.id}`, {
        name: form.name,
        parentId: form.parentId ?? null
      });
      ElMessage.success('已更新');
    } else {
      await http.post('/system/org-units', {
        code: form.code,
        name: form.name,
        parentId: form.parentId
      });
      ElMessage.success('已创建');
    }
    drawerVisible.value = false;
    loadOrgUnits();
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    saving.value = false;
  }
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确认删除部门「${row.name}」？有子部门或人员时不可删。`, '删除确认', {
      type: 'warning'
    });
    await http.delete(`/system/org-units/${row.id}`);
    ElMessage.success('已删除');
    if (selectedOrgId.value === row.id) clearTreeSelection();
    loadOrgUnits();
  } catch (err) {
    if (err === 'cancel' || err === 'close') return;
    ElMessage.error(err.message);
  }
}

// ---------- Excel 导入 ----------
const importVisible = ref(false);
const importing = ref(false);
const importResult = ref(null);

async function downloadTemplate() {
  try {
    const blob = await http.get('/system/org-units/import-template', { responseType: 'blob' });
    saveBlob(blob, '组织架构导入模板.xlsx');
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
    const formData = new FormData();
    formData.append('file', rawFile);
    const result = await http.post('/system/org-units/import', formData);
    importResult.value = result;
    if (result.success > 0) {
      ElMessage.success(`成功导入 ${result.success} 条`);
      loadOrgUnits();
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

onMounted(loadOrgUnits);
</script>

<style scoped>
.page {
  min-width: 0;
  overflow-x: hidden;
  color: var(--el-text-color-primary);
}
.topbar-card {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
  background: var(--bg-elevated);
  border-radius: 8px;
  padding: 14px 20px;
  margin-bottom: 12px;
}
.page-title {
  margin: 0;
  font-size: 18px;
  font-weight: 600;
}
.topbar-actions {
  display: flex;
  gap: 8px;
  align-items: center;
}
.org-layout {
  display: grid;
  grid-template-columns: minmax(200px, 240px) minmax(0, 1fr);
  gap: 12px;
  align-items: start;
  min-width: 0;
  transition: grid-template-columns 0.2s ease;
}
.org-layout.tree-hidden {
  grid-template-columns: 38px minmax(0, 1fr);
}
.tree-reopen {
  position: sticky;
  top: 12px;
  width: 38px;
  min-height: 176px;
  padding: 12px 0;
  border: 1px solid var(--border);
  border-radius: 8px;
  background: var(--bg-elevated);
  color: var(--accent);
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: flex-start;
  gap: 10px;
  cursor: pointer;
  transition: background 0.15s, border-color 0.15s, box-shadow 0.15s;
}
.tree-reopen:hover {
  background: var(--accent-soft);
  border-color: var(--accent);
  box-shadow: var(--shadow);
}
.reopen-icon {
  font-size: 16px;
}
.reopen-text {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  font-size: 13px;
  font-weight: 600;
  line-height: 1.2;
}
.reopen-text > span {
  display: block;
}
.tree-panel {
  position: sticky;
  top: 12px;
  max-height: calc(100vh - 140px);
  overflow: auto;
  min-width: 0;
  background: var(--bg-elevated);
  border-radius: 8px;
}
.tree-panel :deep(.el-tree-node__label) {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.main-panel {
  min-width: 0;
  overflow: hidden;
}
.query-card,
.table-card {
  background: var(--bg-elevated);
  border-radius: 8px;
}
.query-card {
  margin-bottom: 12px;
}
.query-form {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 8px;
  align-items: flex-end;
}
.query-form :deep(.el-form-item) {
  margin-bottom: 8px;
  margin-right: 0;
}
.table-card {
  min-width: 0;
}
.table-wrap {
  width: 100%;
  overflow-x: auto;
}
.pager-bar {
  margin-top: 14px;
  display: flex;
  justify-content: flex-end;
  flex-wrap: wrap;
}
.panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.panel-actions {
  display: flex;
  align-items: center;
  gap: 2px;
}
.filter-tip {
  margin-bottom: 10px;
  font-size: 13px;
  color: #6b7280;
}
.dept-name {
  color: #0969da;
  cursor: default;
  border-bottom: 1px dashed #96c6f2;
}
.muted {
  color: #656d76;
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
@media (max-width: 960px) {
  .org-layout,
  .org-layout.tree-hidden {
    grid-template-columns: 1fr;
  }
  .tree-panel {
    position: static;
    max-height: 240px;
  }
  .tree-reopen {
    position: static;
    width: 100%;
    min-height: 40px;
    flex-direction: row;
    justify-content: center;
    padding: 8px 12px;
  }
  .reopen-text {
    flex-direction: row;
    gap: 0;
  }
}
</style>
