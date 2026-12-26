<template>
  <div class="page">
    <!-- 页面标题与操作 -->
    <div class="topbar-card">
      <h2 class="page-title">人员维护</h2>
      <div class="topbar-actions">
        <el-button v-if="hasPerm('system.users.import')" @click="openImportDialog">Excel 导入</el-button>
        <el-button v-if="hasPerm('system.users.create')" type="primary" @click="openCreate">新建人员</el-button>
      </div>
    </div>

    <div class="user-layout" :class="{ 'tree-hidden': !treeVisible }">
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

      <!-- 右侧查询与人员表格 -->
      <div class="main-panel">
        <el-card shadow="never" class="query-card">
          <el-form class="query-form" @submit.prevent="applyFilter">
            <el-form-item label="用户名">
              <el-input v-model="filterForm.username" clearable placeholder="登录名" style="width: 140px" />
            </el-form-item>
            <el-form-item label="姓名">
              <el-input v-model="filterForm.displayName" clearable placeholder="显示名" style="width: 140px" />
            </el-form-item>
            <el-form-item label="状态">
              <el-select v-model="filterForm.status" clearable placeholder="全部" style="width: 120px">
                <el-option label="启用" value="ACTIVE" />
                <el-option label="停用" value="DISABLED" />
              </el-select>
            </el-form-item>
            <el-form-item label="角色">
              <el-select v-model="filterForm.roleId" clearable placeholder="全部" style="width: 150px">
                <el-option v-for="role in roles" :key="role.id" :label="role.name" :value="role.id" />
              </el-select>
            </el-form-item>
            <el-form-item>
              <el-button type="primary" @click="applyFilter">查询</el-button>
              <el-button @click="resetFilter">重置</el-button>
            </el-form-item>
          </el-form>
        </el-card>

        <el-card shadow="never" class="table-card">
          <div v-if="selectedTreeNode" class="filter-tip">
            当前部门：{{ selectedTreeNode.label }}（含下级）· 共 {{ filteredRows.length }} 人
          </div>
          <div class="table-wrap">
            <el-table v-loading="loading" :data="pagedRows" stripe style="width: 100%">
              <el-table-column prop="id" label="ID" width="70" />
              <el-table-column prop="username" label="用户名" width="120" show-overflow-tooltip />
              <el-table-column prop="displayName" label="显示名" width="120" show-overflow-tooltip />
              <el-table-column prop="email" label="邮箱" min-width="160" show-overflow-tooltip />
              <el-table-column label="部门" min-width="120" show-overflow-tooltip>
                <template #default="{ row }">
                  <el-tooltip
                    v-if="row.orgUnitId"
                    :content="deptFullPath(row.orgUnitId)"
                    placement="top"
                    effect="dark"
                  >
                    <span class="dept-name">{{ deptName(row.orgUnitId) }}</span>
                  </el-tooltip>
                  <span v-else>-</span>
                </template>
              </el-table-column>
              <el-table-column label="角色" min-width="140">
                <template #default="{ row }">
                  <template v-if="(row.roleIds || []).length">
                    <el-tag
                      v-for="roleId in row.roleIds"
                      :key="roleId"
                      size="small"
                      class="role-chip"
                    >{{ roleName(roleId) }}</el-tag>
                  </template>
                  <span v-else class="muted">—</span>
                </template>
              </el-table-column>
              <el-table-column label="状态" width="110">
                <template #default="{ row }">
                  <el-switch
                    v-if="hasPerm('system.users.status')"
                    width="58"
                    :model-value="row.status === 'ACTIVE'"
                    inline-prompt
                    active-text="启用"
                    inactive-text="停用"
                    @change="toggleStatus(row, !!$event)"
                  />
                  <span v-else>{{ row.status === 'ACTIVE' ? '启用' : '停用' }}</span>
                </template>
              </el-table-column>
              <el-table-column label="操作" width="80" fixed="right">
                <template #default="{ row }">
                  <el-button
                    v-if="hasPerm('system.users.edit')"
                    link
                    type="primary"
                    @click="openEdit(row)"
                  >编辑</el-button>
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

    <!-- 新建 / 编辑人员抽屉 -->
    <el-drawer v-model="drawerVisible" :title="editingUser ? '编辑人员' : '新建人员'" size="420px">
      <el-form label-width="90px">
        <el-form-item label="用户名">
          <el-input v-model="form.username" :disabled="!!editingUser" />
        </el-form-item>
        <el-form-item label="显示名">
          <el-input v-model="form.displayName" />
        </el-form-item>
        <el-form-item label="邮箱">
          <el-input v-model="form.email" />
        </el-form-item>
        <el-form-item label="部门">
          <el-tree-select
            v-model="form.orgUnitId"
            :data="orgSelectTree"
            check-strictly
            filterable
            clearable
            :render-after-expand="false"
            default-expand-all
            placeholder="请选择部门"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="角色">
          <el-select v-model="form.roleIds" multiple filterable clearable placeholder="可多选" style="width: 100%">
            <el-option v-for="role in roles" :key="role.id" :label="role.name" :value="role.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio value="ACTIVE">启用</el-radio>
            <el-radio value="DISABLED">停用</el-radio>
          </el-radio-group>
        </el-form-item>

        <!-- 密码区域：新建 / 本人改密 / 管理员重置 -->
        <el-form-item v-if="!editingUser" label="登录密码">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            placeholder="默认 Vuln@2026，须符合密码策略"
          />
        </el-form-item>
        <template v-else-if="isSelf">
          <el-divider content-position="left">修改密码（可选）</el-divider>
          <el-form-item label="原密码">
            <el-input
              v-model="form.oldPassword"
              type="password"
              show-password
              placeholder="修改密码时必填"
            />
          </el-form-item>
          <el-form-item label="新密码">
            <el-input
              v-model="form.password"
              type="password"
              show-password
              :placeholder="passwordPlaceholder"
            />
          </el-form-item>
        </template>
        <template v-else-if="hasPerm('system.users.resetPassword')">
          <el-divider content-position="left">管理员重置密码（可选）</el-divider>
          <el-form-item label="新密码">
            <el-input
              v-model="form.password"
              type="password"
              show-password
              :placeholder="passwordPlaceholder"
              :disabled="form.resetToDefault"
            />
          </el-form-item>
          <el-form-item label="重置密码">
            <el-checkbox v-model="form.resetToDefault">重置为默认密码（Vuln@2026）</el-checkbox>
          </el-form-item>
        </template>

        <el-form-item>
          <el-button type="primary" :loading="saving" @click="saveUser">保存</el-button>
        </el-form-item>
      </el-form>
    </el-drawer>

    <!-- Excel 导入弹窗 -->
    <el-dialog v-model="importVisible" title="Excel 导入人员" width="520px" destroy-on-close>
      <p class="import-tip">部门编码须已存在</p>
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
import { ElMessage } from 'element-plus';
import http from '@/api/http';
import { authState, hasPerm } from '@/stores/auth';
import { buildOrgTree, collectOrgSubtreeIds } from '@/utils/org';
import { saveBlob } from '@/utils/download';

// ---------- 密码策略 ----------
const passwordMinLength = ref(8);
const passwordPolicyHint = ref('');
const passwordPlaceholder = computed(() =>
  passwordPolicyHint.value
    ? `${passwordPolicyHint.value}，不改请留空`
    : '须符合密码策略，不改请留空'
);

async function loadPasswordPolicy() {
  try {
    const policy = await http.get('/system/password-policy');
    passwordMinLength.value = policy.minLength || 8;
    passwordPolicyHint.value = policy.hint || '';
  } catch {
    // 获取失败时使用默认 8 位限制
  }
}

// ---------- 基础数据与筛选 ----------
const users = ref([]);
const orgUnits = ref([]);
const roles = ref([]);
const loading = ref(false);
const treeRef = ref();
const treeKeyword = ref('');
const treeVisible = ref(true);
const selectedOrgId = ref(null);
const selectedTreeNode = ref(null);
const currentPage = ref(1);
const pageSize = ref(20);

const defaultFilter = () => ({ username: '', displayName: '', status: '', roleId: undefined });
const filterForm = reactive(defaultFilter());
const appliedFilter = reactive(defaultFilter());

const currentUserId = computed(() => authState.me?.user?.id ?? authState.me?.id);
const orgUnitMap = computed(() => new Map(orgUnits.value.map((item) => [item.id, item])));
const roleMap = computed(() => new Map(roles.value.map((item) => [item.id, item])));

const toTreeNode = (node) => ({
  id: node.value,
  label: node.label,
  ...(node.children ? { children: node.children.map(toTreeNode) } : {})
});

const orgTreeData = computed(() => buildOrgTree(orgUnits.value).map(toTreeNode));
const orgSelectTree = computed(() => buildOrgTree(orgUnits.value));

const filteredRows = computed(() => {
  let list = users.value;
  if (selectedOrgId.value != null) {
    const subtreeIds = collectOrgSubtreeIds(orgUnits.value, selectedOrgId.value);
    list = list.filter((user) => user.orgUnitId != null && subtreeIds.has(user.orgUnitId));
  }
  const usernameKeyword = appliedFilter.username.trim().toLowerCase();
  const nameKeyword = appliedFilter.displayName.trim().toLowerCase();
  if (usernameKeyword) list = list.filter((user) => user.username.toLowerCase().includes(usernameKeyword));
  if (nameKeyword) list = list.filter((user) => user.displayName.toLowerCase().includes(nameKeyword));
  if (appliedFilter.status) list = list.filter((user) => user.status === appliedFilter.status);
  if (appliedFilter.roleId != null) {
    list = list.filter((user) => (user.roleIds || []).includes(appliedFilter.roleId));
  }
  return list;
});

const pagedRows = computed(() => {
  const start = (currentPage.value - 1) * pageSize.value;
  return filteredRows.value.slice(start, start + pageSize.value);
});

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

function roleName(roleId) {
  return roleMap.value.get(roleId)?.name || `角色#${roleId}`;
}

function deptName(orgUnitId) {
  if (!orgUnitId) return '-';
  return orgUnitMap.value.get(orgUnitId)?.name || `部门#${orgUnitId}`;
}

function deptFullPath(orgUnitId) {
  if (!orgUnitId) return '-';
  const names = [];
  const visited = new Set();
  let current = orgUnitMap.value.get(orgUnitId);
  while (current && !visited.has(current.id)) {
    visited.add(current.id);
    names.unshift(current.name);
    current = current.parentId ? orgUnitMap.value.get(current.parentId) : undefined;
  }
  return names.join(' / ') || '-';
}

function applyFilter() {
  Object.assign(appliedFilter, { ...filterForm });
  currentPage.value = 1;
}

function resetFilter() {
  Object.assign(filterForm, defaultFilter());
  Object.assign(appliedFilter, defaultFilter());
  currentPage.value = 1;
  clearTreeSelection();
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

// ---------- 数据加载与用户表单 ----------
async function loadAll() {
  loading.value = true;
  try {
    const [userList, orgList, roleList] = await Promise.all([
      http.get('/system/users'),
      http.get('/system/org-units'),
      http.get('/system/roles')
    ]);
    users.value = userList || [];
    orgUnits.value = orgList || [];
    roles.value = roleList || [];
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    loading.value = false;
  }
}

const drawerVisible = ref(false);
const saving = ref(false);
const editingUser = ref(null);

const defaultForm = () => ({
  username: '',
  displayName: '',
  email: '',
  orgUnitId: undefined,
  status: 'ACTIVE',
  roleIds: [],
  password: '',
  oldPassword: '',
  resetToDefault: false
});
const form = reactive(defaultForm());

const isSelf = computed(
  () => !!editingUser.value && currentUserId.value != null && currentUserId.value === editingUser.value.id
);

function openCreate() {
  editingUser.value = null;
  Object.assign(form, defaultForm(), {
    orgUnitId: selectedOrgId.value ?? orgUnits.value[0]?.id
  });
  drawerVisible.value = true;
}

function openEdit(row) {
  editingUser.value = row;
  Object.assign(form, {
    username: row.username,
    displayName: row.displayName,
    email: row.email || '',
    orgUnitId: row.orgUnitId,
    status: row.status === 'ACTIVE' ? 'ACTIVE' : 'DISABLED',
    roleIds: [...(row.roleIds || [])],
    password: '',
    oldPassword: '',
    resetToDefault: false
  });
  drawerVisible.value = true;
}

async function toggleStatus(row, enabled) {
  try {
    await http.put(`/system/users/${row.id}`, { status: enabled ? 'ACTIVE' : 'DISABLED' });
    row.status = enabled ? 'ACTIVE' : 'DISABLED';
    ElMessage.success(enabled ? '已启用' : '已停用');
  } catch (err) {
    ElMessage.error(err.message);
    loadAll();
  }
}

async function saveUser() {
  if (!form.displayName.trim() || (!editingUser.value && !form.username.trim())) {
    ElMessage.warning('请填写必填项');
    return;
  }
  const newPassword = form.password.trim();
  if (newPassword && newPassword.length < passwordMinLength.value) {
    ElMessage.warning(passwordPolicyHint.value || `密码至少 ${passwordMinLength.value} 位`);
    return;
  }
  if (editingUser.value && isSelf.value && newPassword && !form.oldPassword.trim()) {
    ElMessage.warning('修改本人密码需填写原密码');
    return;
  }

  saving.value = true;
  try {
    if (editingUser.value) {
      const payload = {
        displayName: form.displayName,
        email: form.email,
        orgUnitId: form.orgUnitId ?? null,
        status: form.status,
        roleIds: form.roleIds
      };
      const resetToDefault = !isSelf.value && form.resetToDefault;
      const effectivePassword = resetToDefault ? '' : newPassword;
      if (effectivePassword) {
        payload.password = effectivePassword;
        if (isSelf.value) {
          payload.oldPassword = form.oldPassword.trim();
        } else {
          payload.adminReset = true;
        }
      } else if (resetToDefault) {
        payload.adminReset = true;
      }
      await http.put(`/system/users/${editingUser.value.id}`, payload);
      ElMessage.success(
        resetToDefault
          ? '已更新（密码已重置为 Vuln@2026）'
          : newPassword
            ? '已更新（含密码）'
            : '已更新'
      );
    } else {
      await http.post('/system/users', {
        username: form.username,
        displayName: form.displayName,
        email: form.email,
        orgUnitId: form.orgUnitId,
        status: form.status,
        roleIds: form.roleIds,
        ...(newPassword ? { password: newPassword } : {})
      });
      ElMessage.success('已创建');
    }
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
    const blob = await http.get('/system/users/import-template', { responseType: 'blob' });
    saveBlob(blob, '人员导入模板.xlsx');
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
    const result = await http.post('/system/users/import', formData);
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

onMounted(() => {
  loadAll();
  loadPasswordPolicy();
});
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
.import-tip {
  margin: 0 0 12px;
  color: var(--muted);
  font-size: 13px;
  line-height: 1.5;
}
.user-layout {
  display: grid;
  grid-template-columns: minmax(200px, 240px) minmax(0, 1fr);
  gap: 12px;
  align-items: start;
  min-width: 0;
  transition: grid-template-columns 0.2s ease;
}
.user-layout.tree-hidden {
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
  color: var(--muted);
}
.dept-name {
  color: var(--accent);
  cursor: default;
  border-bottom: 1px dashed #96c6f2;
}
.role-chip {
  margin-right: 4px;
  margin-bottom: 2px;
}
.muted {
  color: #9ca3af;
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
  .user-layout,
  .user-layout.tree-hidden {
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
