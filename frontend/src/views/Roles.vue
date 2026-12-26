<template>
  <div class="page">
    <!-- 页面标题 -->
    <div class="topbar-card">
      <h2 class="page-title">角色权限</h2>
    </div>

    <div v-loading="loading" class="role-layout">
      <!-- 左侧角色列表 -->
      <el-card shadow="never" class="role-list-card">
        <template #header>
          <div class="card-head">
            <span>角色列表</span>
            <el-button
              v-if="hasPerm('system.roles.create')"
              type="primary"
              link
              @click="openCreateRole"
            >+ 自定义角色</el-button>
          </div>
        </template>
        <div
          v-for="role in roles"
          :key="role.id"
          class="role-item"
          :class="{ selected: selectedRoleId === role.id }"
          @click="selectRole(role.id)"
        >
          <div class="role-item-main">
            <div class="role-item-name">{{ role.name }}</div>
            <div class="role-item-meta">{{ role.memberCount || 0 }} 人</div>
          </div>
          <div v-if="selectedRoleId === role.id" class="role-item-actions" @click.stop>
            <el-tooltip v-if="hasPerm('system.roles.edit')" content="修改" placement="top">
              <el-button link type="primary" :icon="Edit" @click="openEditRole(role)" />
            </el-tooltip>
            <el-tooltip
              v-if="hasPerm('system.roles.delete') && role.code !== 'PLATFORM_ADMIN'"
              content="删除"
              placement="top"
            >
              <el-button link type="danger" :icon="Delete" @click="handleDeleteRole(role)" />
            </el-tooltip>
          </div>
        </div>
        <el-empty v-if="!roles.length" description="暂无角色" :image-size="64" />
      </el-card>

      <!-- 右侧角色配置详情 -->
      <el-card v-if="selectedRoleId" shadow="never" class="role-detail-card">
        <div class="detail-title">
          <span>{{ roleDetail?.name || '角色配置' }}</span>
        </div>
        <el-tabs v-model="activeTab">
          <!-- 菜单范围 -->
          <el-tab-pane label="菜单范围" name="menu">
            <div class="tab-grid">
              <div>
                <div class="section-label">功能菜单（模块 → 页面 → 按钮）</div>
                <el-tree
                  ref="menuTreeRef"
                  :data="menuTree"
                  node-key="code"
                  show-checkbox
                  check-strictly
                  default-expand-all
                  :props="{ label: 'label', children: 'children' }"
                  class="perm-tree"
                  @check="handleMenuCheck"
                >
                  <template #default="{ data }">
                    <span class="tree-node">
                      <span>{{ data.label }}</span>
                      <el-tag v-if="data.type === 'button'" size="small" type="info" effect="plain">按钮</el-tag>
                      <el-tag v-else-if="data.type === 'page'" size="small" effect="plain">页面</el-tag>
                    </span>
                  </template>
                </el-tree>
              </div>
              <div class="hint-box">
                <div class="section-label">说明</div>
                <p>可勾选到具体页面与按钮。未勾选页面侧栏不可见；未勾选按钮在页面上隐藏。保存后刷新会话即可生效。</p>
                <p style="margin-top: 8px">
                  勾选上级自动带上下级；<strong>取消下级按钮不影响上级页面</strong>，可单独给页面权限而不给按钮权限。
                </p>
                <p style="margin-top: 8px">
                  「行内改状态 / 改状态」控制无工单时的直接改状态；有活跃工单时须走工单流程（流程边「允许角色」）。「强制改状态」可绕过工单。「删除漏洞」控制逻辑删除。
                </p>
              </div>
            </div>
          </el-tab-pane>

          <!-- 数据权限 -->
          <el-tab-pane label="数据权限" name="data">
            <div class="tab-grid">
              <div>
                <div class="section-label">漏洞 / 资产数据范围</div>
                <el-radio-group v-model="scopeForm.scopeMode" class="scope-mode">
                  <el-radio value="ALL">全量可见</el-radio>
                  <el-radio value="LIMITED">限定范围</el-radio>
                </el-radio-group>

                <div v-if="scopeForm.scopeMode === 'LIMITED'" class="scope-dims">
                  <div class="section-label">限定维度（可多选，取并集）</div>
                  <el-form label-position="top">
                    <el-form-item label="部门">
                      <el-radio-group v-model="scopeForm.orgScopeMode" class="org-scope-mode">
                        <el-radio value="TREE">指定部门及全部下级</el-radio>
                        <el-radio value="EXACT">仅指定部门（勾选联动，下级可再取消）</el-radio>
                        <el-radio value="SELF_TREE">本人部门及下级（按登录人所属部门动态计算，无需勾选）</el-radio>
                        <el-radio value="SELF">仅本人部门（按登录人所属部门，无需勾选）</el-radio>
                      </el-radio-group>
                      <el-tree-select
                        v-if="scopeForm.orgScopeMode === 'TREE' || scopeForm.orgScopeMode === 'EXACT'"
                        v-model="scopeForm.orgUnitIds"
                        :data="orgSelectTree"
                        multiple
                        :check-strictly="scopeForm.orgScopeMode === 'TREE'"
                        filterable
                        clearable
                        show-checkbox
                        default-expand-all
                        collapse-tags
                        collapse-tags-tooltip
                        :placeholder="scopeForm.orgScopeMode === 'TREE'
                          ? '选择部门（只需勾选管辖根节点）'
                          : '选择部门（勾选上级联动下级，下级可单独取消）'"
                        style="width: 100%; margin-top: 8px"
                      />
                      <p v-if="scopeForm.orgScopeMode === 'TREE' || scopeForm.orgScopeMode === 'EXACT'" class="org-self-hint">
                        勾选后，该角色成员无论挂在哪个部门，都只看这些指定部门（及下级，若选了「及全部下级」）下的数据。
                      </p>
                      <p v-else class="org-self-hint">
                        不指定具体部门。用户登录后按其人员档案里的所属部门自动计算范围；调岗后无需改角色配置。
                      </p>
                    </el-form-item>

                    <el-form-item label="漏洞类型">
                      <el-checkbox-group v-model="scopeForm.sourceTypeIds" class="source-type-group">
                        <el-checkbox v-for="item in sourceTypes" :key="item.id" :value="item.id">
                          {{ item.name }}
                        </el-checkbox>
                      </el-checkbox-group>
                      <p class="org-self-hint">默认勾选已启用类型；与部门/项目等资产范围同时生效（漏洞类型取交集）。</p>
                    </el-form-item>

                    <el-form-item label="项目">
                      <el-select
                        v-model="scopeForm.projectIds"
                        multiple
                        filterable
                        clearable
                        placeholder="选择项目"
                        style="width: 100%"
                      >
                        <el-option
                          v-for="p in projects"
                          :key="p.id"
                          :label="`${p.name} (${p.code})`"
                          :value="p.id"
                        />
                      </el-select>
                    </el-form-item>

                    <el-form-item label="应用系统">
                      <el-select
                        v-model="scopeForm.appSystemIds"
                        multiple
                        filterable
                        clearable
                        placeholder="选择应用系统"
                        style="width: 100%"
                      >
                        <el-option
                          v-for="s in appSystems"
                          :key="s.id"
                          :label="`${s.name} (${s.code})`"
                          :value="s.id"
                        />
                      </el-select>
                      <p class="org-self-hint">勾选应用系统后，自动包含其下全部系统模块权限，无需再逐个勾选系统模块。</p>
                    </el-form-item>

                    <el-form-item label="系统模块">
                      <el-select
                        v-model="scopeForm.appSubsystemIds"
                        multiple
                        filterable
                        clearable
                        placeholder="选择系统模块"
                        style="width: 100%"
                      >
                        <el-option
                          v-for="s in subsystems"
                          :key="s.id"
                          :label="`${s.name} (${s.code})`"
                          :value="s.id"
                        />
                      </el-select>
                    </el-form-item>
                  </el-form>
                </div>
              </div>

              <div class="hint-box">
                <div class="section-label">当前登录数据范围</div>
                <pre class="scope-json">{{ currentScopeJson }}</pre>
                <p class="muted-note">
                  保存后按新范围过滤。需要固定看某些部门时选「指定部门」并勾选部门树；人员轮换、调岗仍跟角色走同一批部门。领导按所在部门动态看数时再用「本人部门及下级」。
                </p>
              </div>
            </div>
          </el-tab-pane>

          <!-- 成员 -->
          <el-tab-pane label="成员" name="members">
            <div class="members-toolbar">
              <span class="muted">当前角色共 <strong>{{ scopeForm.memberIds.length }}</strong> 人</span>
              <el-button type="primary" @click="openAddMemberDialog">+ 添加成员</el-button>
            </div>
            <el-table :data="selectedMembers" stripe size="small">
              <el-table-column label="人员" min-width="200">
                <template #default="{ row }">{{ formatUserLabel(row) }}</template>
              </el-table-column>
              <el-table-column label="部门" min-width="140">
                <template #default="{ row }">{{ orgDeptName(row.orgUnitId) }}</template>
              </el-table-column>
              <el-table-column label="其他角色" min-width="180">
                <template #default="{ row }">
                  <template v-if="otherRoleNames(row).length">
                    <el-tag
                      v-for="name in otherRoleNames(row)"
                      :key="name"
                      size="small"
                      class="role-chip"
                    >{{ name }}</el-tag>
                  </template>
                  <span v-else class="muted">—</span>
                </template>
              </el-table-column>
              <el-table-column label="操作" width="90" fixed="right">
                <template #default="{ row }">
                  <el-button link type="danger" @click="removeMember(row.id)">移除</el-button>
                </template>
              </el-table-column>
            </el-table>
          </el-tab-pane>
        </el-tabs>

        <div class="save-bar">
          <el-button
            v-if="hasPerm('system.roles.config')"
            type="primary"
            :loading="saving"
            @click="saveRoleConfig"
          >保存角色配置</el-button>
        </div>
      </el-card>
      <el-empty v-else description="请选择左侧角色" />
    </div>

    <!-- 新建 / 修改角色弹窗 -->
    <el-dialog v-model="roleDialogVisible" :title="editingRoleId ? '修改角色' : '自定义角色'" width="420px">
      <el-form label-width="80px">
        <el-form-item label="编码" required>
          <el-input v-model="roleForm.code" placeholder="如 LINE_SEC_OWNER" :disabled="!!editingRoleId" />
        </el-form-item>
        <el-form-item label="名称" required>
          <el-input v-model="roleForm.name" placeholder="如 条线安全负责人" />
        </el-form-item>
        <el-form-item label="说明">
          <el-input v-model="roleForm.description" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="roleDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="roleDialogSaving" @click="submitRoleForm">
          {{ editingRoleId ? '保存' : '创建' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- 添加成员弹窗 -->
    <el-dialog v-model="memberDialogVisible" title="添加成员" width="480px">
      <p class="muted-note">可多选；已拥有本角色的用户不会重复出现。</p>
      <el-checkbox-group v-model="pickedMemberIds" class="member-pick">
        <div v-for="user in candidateMembers" :key="user.id" class="check-line">
          <el-checkbox :value="user.id">{{ formatUserLabel(user) }}（{{ orgDeptName(user.orgUnitId) }}）</el-checkbox>
        </div>
      </el-checkbox-group>
      <el-empty v-if="!candidateMembers.length" description="没有可添加的用户" :image-size="48" />
      <template #footer>
        <el-button @click="memberDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="confirmAddMembers">添加</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue';
import { ElMessage, ElMessageBox } from 'element-plus';
import { Edit, Delete } from '@element-plus/icons-vue';
import http from '@/api/http';
import { authState, fetchMe, hasPerm } from '@/stores/auth';
import { fetchProjects, fetchAppSystems, fetchAppSubsystems, fetchSourceTypes } from '@/api/asset';
import { buildOrgTree } from '@/utils/org';

const DEFAULT_SOURCE_CODES = ['SAST', 'IAST', 'SCA', 'PENTEST', 'DAST'];
const IGNORED_PERM_CODE = 'system.config.license';

// ---------- 基础数据与选中状态 ----------
const roles = ref([]);
const users = ref([]);
const orgUnits = ref([]);
const menuTree = ref([]);
const projects = ref([]);
const appSystems = ref([]);
const subsystems = ref([]);
const sourceTypes = ref([]);

const menuTreeRef = ref();
const loading = ref(false);
const saving = ref(false);
const selectedRoleId = ref(null);
const roleDetail = ref(null);
const activeTab = ref('menu');

const scopeForm = reactive({
  scopeMode: 'LIMITED',
  orgScopeMode: 'TREE',
  projectIds: [],
  appSystemIds: [],
  appSubsystemIds: [],
  orgUnitIds: [],
  sourceTypeIds: [],
  memberIds: []
});

function defaultSourceTypeIds() {
  const matched = sourceTypes.value.filter((item) => DEFAULT_SOURCE_CODES.includes(item.code)).map((item) => item.id);
  return matched.length ? matched : sourceTypes.value.map((item) => item.id);
}

// 忽略已下线的授权管理权限节点
function filterMenuCatalog(nodes) {
  return (nodes || [])
    .filter((node) => node.code !== IGNORED_PERM_CODE)
    .map((node) => ({
      ...node,
      ...(node.children ? { children: filterMenuCatalog(node.children) } : {})
    }));
}

const orgMap = computed(() => new Map(orgUnits.value.map((item) => [item.id, item])));
const roleMap = computed(() => new Map(roles.value.map((item) => [item.id, item])));
const userMap = computed(() => new Map(users.value.map((item) => [item.id, item])));
const orgSelectTree = computed(() => buildOrgTree(orgUnits.value));

const selectedMembers = computed(() =>
  scopeForm.memberIds.map((id) => userMap.value.get(id)).filter(Boolean)
);
const candidateMembers = computed(() =>
  users.value.filter((user) => !scopeForm.memberIds.includes(user.id))
);
const currentScopeJson = computed(() => JSON.stringify(authState.me?.dataScope || {}, null, 2));

function formatUserLabel(user) {
  if (!user) return '';
  const displayName = (user.displayName || '').trim();
  const username = (user.username || '').trim();
  return displayName && username ? `${displayName}（${username}）` : displayName || username || '';
}

function orgDeptName(orgUnitId) {
  if (!orgUnitId) return '-';
  return orgMap.value.get(orgUnitId)?.name || `部门#${orgUnitId}`;
}

function otherRoleNames(user) {
  return (user.roleIds || [])
    .filter((roleId) => roleId !== selectedRoleId.value)
    .map((roleId) => roleMap.value.get(roleId)?.name || `角色#${roleId}`);
}

// ---------- 菜单权限树勾选联动（check-strictly 模式下手动同步下级） ----------
function getCheckedMenuCodes() {
  const keys = menuTreeRef.value?.getCheckedKeys(false) || [];
  return [...new Set(keys)].filter(
    (code) => !String(code).startsWith('mod.') && code !== IGNORED_PERM_CODE
  );
}

function handleMenuCheck(nodeData, { checkedKeys }) {
  const tree = menuTreeRef.value;
  if (!tree || !nodeData) return;
  const checked = (checkedKeys || []).map(String).includes(String(nodeData.code));
  const syncChildren = (node) => {
    for (const child of node.children || []) {
      tree.setChecked(child.code, checked, false);
      syncChildren(child);
    }
  };
  syncChildren(nodeData);
}

async function applyCheckedMenus(codes = []) {
  await nextTick();
  const tree = menuTreeRef.value;
  if (!tree) return;
  const cleanCodes = codes.filter((code) => String(code) !== IGNORED_PERM_CODE);
  tree.setCheckedKeys([], false);
  tree.setCheckedKeys(cleanCodes, false);
  const codeSet = new Set(cleanCodes.map(String));
  const hasCheckedDescendant = (node) =>
    (node.children || []).some((child) => codeSet.has(String(child.code)) || hasCheckedDescendant(child));
  // 勾选了子级时，把所属顶层模块节点也标记为勾选（仅展示用，保存时过滤 mod. 前缀）
  for (const moduleNode of menuTree.value) {
    if (hasCheckedDescendant(moduleNode)) {
      tree.setChecked(moduleNode.code, true, false);
    }
  }
}

// ---------- 初始化与角色详情加载 ----------
async function loadOptions() {
  loading.value = true;
  try {
    const [roleList, userList, orgList, catalog, projectList, systemList, subsystemList, sourceList] =
      await Promise.all([
        http.get('/system/roles'),
        http.get('/system/users'),
        http.get('/system/org-units'),
        http.get('/system/menu-catalog'),
        fetchProjects(),
        fetchAppSystems(),
        fetchAppSubsystems(),
        fetchSourceTypes()
      ]);
    roles.value = roleList || [];
    users.value = userList || [];
    orgUnits.value = orgList || [];
    menuTree.value = filterMenuCatalog(catalog || []);
    projects.value = projectList || [];
    appSystems.value = systemList || [];
    subsystems.value = subsystemList || [];
    sourceTypes.value = Array.isArray(sourceList) ? sourceList : [];
    if (!scopeForm.sourceTypeIds.length) {
      scopeForm.sourceTypeIds = defaultSourceTypeIds();
    }
    if (!authState.me) await fetchMe();
    if (!selectedRoleId.value && roles.value.length) {
      await selectRole(roles.value[0].id);
    }
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    loading.value = false;
  }
}

async function selectRole(roleId) {
  selectedRoleId.value = roleId;
  try {
    const detail = await http.get(`/system/roles/${roleId}`);
    roleDetail.value = detail;
    scopeForm.memberIds = [...(detail.memberIds || [])];
    const scopes = detail.scopes || [];
    scopeForm.scopeMode = scopes.some((item) => item.scopeType === 'ALL') ? 'ALL' : 'LIMITED';
    const idsByType = (type) =>
      scopes.filter((item) => item.scopeType === type && item.scopeId != null).map((item) => item.scopeId);
    scopeForm.projectIds = idsByType('PROJECT');
    scopeForm.appSystemIds = idsByType('APP_SYSTEM');
    scopeForm.appSubsystemIds = idsByType('APP_SUBSYSTEM');
    const sourceIds = idsByType('SOURCE_TYPE');
    scopeForm.sourceTypeIds = sourceIds.length ? sourceIds : defaultSourceTypeIds();

    const hasSelfTree = scopes.some((item) => item.scopeType === 'ORG_SELF_TREE');
    const hasSelf = scopes.some((item) => item.scopeType === 'ORG_SELF');
    const orgTreeIds = idsByType('ORG_UNIT_TREE');
    const orgExactIds = idsByType('ORG_UNIT');
    if (hasSelfTree) {
      scopeForm.orgScopeMode = 'SELF_TREE';
      scopeForm.orgUnitIds = [];
    } else if (hasSelf) {
      scopeForm.orgScopeMode = 'SELF';
      scopeForm.orgUnitIds = [];
    } else if (orgTreeIds.length) {
      scopeForm.orgScopeMode = 'TREE';
      scopeForm.orgUnitIds = orgTreeIds;
    } else {
      scopeForm.orgScopeMode = orgExactIds.length ? 'EXACT' : 'TREE';
      scopeForm.orgUnitIds = orgExactIds;
    }

    await applyCheckedMenus(detail.menus || []);
  } catch (err) {
    ElMessage.error(err.message);
  }
}

watch(
  () => scopeForm.scopeMode,
  (mode) => {
    if (mode === 'LIMITED' && !scopeForm.sourceTypeIds.length) {
      scopeForm.sourceTypeIds = defaultSourceTypeIds();
    }
  }
);

// ---------- 角色增删改 ----------
const roleDialogVisible = ref(false);
const roleDialogSaving = ref(false);
const editingRoleId = ref(null);
const roleForm = reactive({ code: '', name: '', description: '' });

function openCreateRole() {
  editingRoleId.value = null;
  Object.assign(roleForm, { code: '', name: '', description: '' });
  roleDialogVisible.value = true;
}

function openEditRole(role) {
  if (!hasPerm('system.roles.edit')) {
    ElMessage.warning('无修改角色权限');
    return;
  }
  editingRoleId.value = role.id;
  Object.assign(roleForm, {
    code: role.code,
    name: role.name,
    description: role.description || ''
  });
  roleDialogVisible.value = true;
}

async function submitRoleForm() {
  if (editingRoleId.value) {
    if (!hasPerm('system.roles.edit')) {
      ElMessage.warning('无修改角色权限');
      return;
    }
    if (!roleForm.name.trim()) {
      ElMessage.warning('请填写名称');
      return;
    }
    roleDialogSaving.value = true;
    try {
      await http.put(`/system/roles/${editingRoleId.value}`, {
        name: roleForm.name,
        description: roleForm.description
      });
      ElMessage.success('已保存');
      roleDialogVisible.value = false;
      const roleId = editingRoleId.value;
      await loadOptions();
      await selectRole(roleId);
    } catch (err) {
      ElMessage.error(err.message);
    } finally {
      roleDialogSaving.value = false;
    }
    return;
  }

  if (!hasPerm('system.roles.create')) {
    ElMessage.warning('无新建角色权限');
    return;
  }
  if (!roleForm.code.trim() || !roleForm.name.trim()) {
    ElMessage.warning('请填写编码和名称');
    return;
  }
  roleDialogSaving.value = true;
  try {
    const created = await http.post('/system/roles', {
      code: roleForm.code,
      name: roleForm.name,
      description: roleForm.description
    });
    ElMessage.success('已创建');
    roleDialogVisible.value = false;
    await loadOptions();
    await selectRole(created.id);
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    roleDialogSaving.value = false;
  }
}

async function handleDeleteRole(role) {
  if (!hasPerm('system.roles.delete')) {
    ElMessage.warning('无删除角色权限');
    return;
  }
  if (role.code === 'PLATFORM_ADMIN') {
    ElMessage.warning('系统内置管理员角色不可删除');
    return;
  }
  try {
    await ElMessageBox.confirm(
      `删除角色「${role.name}」？其成员绑定、菜单与数据权限将一并清除。`,
      '确认删除',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' }
    );
  } catch {
    return;
  }
  try {
    await http.delete(`/system/roles/${role.id}`);
    ElMessage.success('已删除');
    const wasSelected = selectedRoleId.value === role.id;
    await loadOptions();
    if (wasSelected) {
      selectedRoleId.value = roles.value[0]?.id ?? null;
      if (selectedRoleId.value) {
        await selectRole(selectedRoleId.value);
      } else {
        roleDetail.value = null;
      }
    }
  } catch (err) {
    ElMessage.error(err.message);
  }
}

// ---------- 成员管理 ----------
const memberDialogVisible = ref(false);
const pickedMemberIds = ref([]);

function openAddMemberDialog() {
  pickedMemberIds.value = [];
  memberDialogVisible.value = true;
}

function removeMember(userId) {
  scopeForm.memberIds = scopeForm.memberIds.filter((id) => id !== userId);
}

function confirmAddMembers() {
  const merged = new Set(scopeForm.memberIds);
  for (const id of pickedMemberIds.value) merged.add(id);
  scopeForm.memberIds = [...merged];
  pickedMemberIds.value = [];
  memberDialogVisible.value = false;
}

// ---------- 数据范围组装与保存 ----------
function buildScopePayload() {
  if (scopeForm.scopeMode === 'ALL') return [{ scopeType: 'ALL', scopeId: null }];
  const scopes = [];
  if (scopeForm.orgScopeMode === 'SELF_TREE') {
    scopes.push({ scopeType: 'ORG_SELF_TREE', scopeId: null });
  } else if (scopeForm.orgScopeMode === 'SELF') {
    scopes.push({ scopeType: 'ORG_SELF', scopeId: null });
  } else {
    const scopeType = scopeForm.orgScopeMode === 'TREE' ? 'ORG_UNIT_TREE' : 'ORG_UNIT';
    for (const id of scopeForm.orgUnitIds) scopes.push({ scopeType, scopeId: id });
  }
  for (const id of scopeForm.projectIds) scopes.push({ scopeType: 'PROJECT', scopeId: id });
  for (const id of scopeForm.appSystemIds) scopes.push({ scopeType: 'APP_SYSTEM', scopeId: id });
  for (const id of scopeForm.appSubsystemIds) scopes.push({ scopeType: 'APP_SUBSYSTEM', scopeId: id });
  for (const id of scopeForm.sourceTypeIds) scopes.push({ scopeType: 'SOURCE_TYPE', scopeId: id });
  return scopes;
}

async function saveRoleConfig() {
  if (!selectedRoleId.value) return;
  if (!hasPerm('system.roles.config')) {
    ElMessage.warning('无保存配置权限');
    return;
  }
  if (scopeForm.scopeMode === 'LIMITED') {
    if (!buildScopePayload().length) {
      ElMessage.warning('限定范围时请至少选择部门模式或项目/系统/系统模块');
      return;
    }
    if (!scopeForm.sourceTypeIds.length) {
      ElMessage.warning('请至少勾选一种扫描工具类型');
      return;
    }
    if (
      (scopeForm.orgScopeMode === 'TREE' || scopeForm.orgScopeMode === 'EXACT') &&
      !scopeForm.orgUnitIds.length &&
      !scopeForm.projectIds.length &&
      !scopeForm.appSystemIds.length &&
      !scopeForm.appSubsystemIds.length
    ) {
      ElMessage.warning('请勾选部门，或选择项目/系统/系统模块');
      return;
    }
  }

  saving.value = true;
  try {
    await http.put(`/system/roles/${selectedRoleId.value}/config`, {
      menus: getCheckedMenuCodes(),
      scopes: buildScopePayload(),
      memberIds: scopeForm.memberIds
    });
    ElMessage.success('已保存');
    roles.value = await http.get('/system/roles');
    users.value = await http.get('/system/users');
    await selectRole(selectedRoleId.value);
    await fetchMe(true);
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    saving.value = false;
  }
}

onMounted(loadOptions);
</script>

<style scoped>
.page {
  color: var(--el-text-color-primary);
}
.topbar-card {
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
.role-layout {
  display: grid;
  grid-template-columns: 260px minmax(0, 1fr);
  gap: 12px;
  align-items: start;
}
.role-list-card,
.role-detail-card {
  background: var(--bg-elevated);
  border-radius: 8px;
}
.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.role-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 10px 12px;
  border-radius: 6px;
  cursor: pointer;
  margin-bottom: 4px;
}
.role-item-main {
  min-width: 0;
  flex: 1;
}
.role-item-actions {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 2px;
}
.role-item-actions .el-button {
  padding: 4px;
  min-width: 24px;
  height: 24px;
}
.role-item-actions .el-icon {
  font-size: 14px;
}
.role-item:hover {
  background: var(--el-color-primary-light-9);
}
.role-item.selected {
  background: var(--el-color-primary-light-8);
  color: var(--el-color-primary);
  font-weight: 600;
}
.role-item-name {
  font-size: 14px;
}
.role-item-meta {
  font-size: 12px;
  color: #6b7280;
  font-weight: 400;
  margin-top: 2px;
}
.detail-title {
  display: flex;
  align-items: baseline;
  gap: 10px;
  margin-bottom: 8px;
  font-size: 16px;
  font-weight: 600;
}
.tab-grid {
  display: grid;
  grid-template-columns: 1.2fr 0.8fr;
  gap: 16px;
}
.section-label {
  font-size: 13px;
  font-weight: 600;
  margin-bottom: 8px;
  color: var(--el-text-color-regular);
}
.check-line {
  margin-bottom: 4px;
}
.perm-tree {
  max-height: 520px;
  overflow: auto;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
  padding: 8px;
}
.tree-node {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}
.hint-box {
  background: #f4f7fb;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
  padding: 12px 14px;
  height: fit-content;
}
.hint-box p {
  margin: 0;
  font-size: 13px;
  color: var(--el-text-color-secondary);
  line-height: 1.6;
}
.scope-mode {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 6px;
  margin-bottom: 12px;
}
.org-scope-mode {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 6px;
  margin-bottom: 4px;
}
.scope-mode :deep(.el-radio),
.org-scope-mode :deep(.el-radio) {
  height: auto;
  white-space: normal;
  margin-right: 0;
  align-items: flex-start;
}
.org-self-hint {
  margin: 8px 0 0;
  font-size: 13px;
  color: #6b7280;
  line-height: 1.5;
}
.source-type-group {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 12px;
}
.scope-dims {
  margin-top: 8px;
}
.scope-json {
  margin: 0 0 8px;
  font-size: 12px;
  white-space: pre-wrap;
  word-break: break-all;
  max-height: 220px;
  overflow: auto;
}
.members-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}
.role-chip {
  margin-right: 4px;
}
.save-bar {
  margin-top: 16px;
  padding-top: 12px;
  border-top: 1px solid var(--border);
}
.muted,
.muted-note {
  color: #6b7280;
  font-size: 13px;
  font-weight: 400;
}
.member-pick {
  display: flex;
  flex-direction: column;
  max-height: 320px;
  overflow: auto;
}
@media (max-width: 960px) {
  .role-layout,
  .tab-grid {
    grid-template-columns: 1fr;
  }
}
</style>
