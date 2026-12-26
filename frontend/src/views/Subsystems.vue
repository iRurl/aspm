<template>
  <div class="page">
    <!-- 页面标题与操作按钮 -->
    <div class="page-header">
      <h2 class="page-title">系统模块</h2>
      <div class="toolbar-actions">
        <el-button v-if="hasPerm('asset.app-subsystems.import')" @click="openImportDialog">Excel 导入</el-button>
        <el-button v-if="hasPerm('asset.app-subsystems.create')" type="primary" @click="openCreate">新增系统模块</el-button>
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
            style="width: 200px"
            @keyup.enter="applyFilter"
          />
        </el-form-item>
        <el-form-item label="所属系统">
          <el-select
            v-model="filterForm.appSystemId"
            clearable
            filterable
            placeholder="全部"
            style="width: 200px"
          >
            <el-option v-for="s in appSystems" :key="s.id" :label="`${s.name} (${s.code})`" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="业务部门">
          <el-tree-select
            v-model="filterForm.bizDeptId"
            :data="orgTree"
            check-strictly
            filterable
            clearable
            default-expand-all
            :render-after-expand="false"
            :filter-node-method="filterOrgTreeNode"
            placeholder="全部"
            style="width: 180px"
          />
        </el-form-item>
        <el-form-item label="开发部门">
          <el-tree-select
            v-model="filterForm.devDeptId"
            :data="orgTree"
            check-strictly
            filterable
            clearable
            default-expand-all
            :render-after-expand="false"
            :filter-node-method="filterOrgTreeNode"
            placeholder="全部"
            style="width: 180px"
          />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="filterForm.status" clearable placeholder="全部" style="width: 120px">
            <el-option v-for="item in STATUS_OPTIONS" :key="item" :label="item" :value="item" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="applyFilter">查询</el-button>
          <el-button @click="resetFilter">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 系统模块列表 -->
    <el-card shadow="never" class="table-card">
      <el-table v-loading="loading" :data="pagedRows" stripe table-layout="fixed">
        <el-table-column prop="code" label="编码" width="150" show-overflow-tooltip />
        <el-table-column prop="name" label="系统模块名称" min-width="150" show-overflow-tooltip />
        <el-table-column label="版本" width="110" show-overflow-tooltip>
          <template #default="{ row }">
            <AssetVersionPopover :latest-version="row.latestVersion" :versions="row.versions" />
          </template>
        </el-table-column>
        <el-table-column label="所属应用系统" min-width="140" show-overflow-tooltip>
          <template #default="{ row }">{{ row.appSystemName || row.appSystemId }}</template>
        </el-table-column>
        <el-table-column label="业务部门" min-width="120" show-overflow-tooltip>
          <template #default="{ row }">{{ row.bizDeptName || row.deptName || '—' }}</template>
        </el-table-column>
        <el-table-column label="开发部门" min-width="120" show-overflow-tooltip>
          <template #default="{ row }">{{ row.devDeptName || '—' }}</template>
        </el-table-column>
        <el-table-column label="类型" width="110" show-overflow-tooltip>
          <template #default="{ row }">{{ row.subsystemType || '—' }}</template>
        </el-table-column>
        <el-table-column label="互联网暴露" width="120">
          <template #default="{ row }">{{ internetFacingLabel(row) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90" show-overflow-tooltip>
          <template #default="{ row }">{{ row.status || '—' }}</template>
        </el-table-column>
        <el-table-column label="负责人" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ row.ownerName || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="290" fixed="right">
          <template #default="{ row }">
            <div class="ops">
              <el-button
                v-if="hasPerm('asset.app-subsystems.edit')"
                link
                type="primary"
                @click="openEdit(row)"
              >编辑</el-button>
              <el-button link type="primary" @click="openVersionDrawer(row)">版本</el-button>
              <el-button
                v-if="canManageAsset(row)"
                link
                type="primary"
                @click="openRepoDrawer(row)"
              >仓库</el-button>
              <el-button
                v-if="hasPerm('profile.security')"
                link
                type="primary"
                @click="router.push(`/profiles/security?scopeType=APP_SUBSYSTEM&scopeId=${row.id}`)"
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

    <!-- 新增 / 编辑系统模块抽屉 -->
    <el-drawer
      v-model="drawerVisible"
      :title="editingRow ? `编辑系统模块 · ${form.name || form.code}` : '新增系统模块'"
      size="640px"
    >
      <el-form label-position="top">
        <div class="form-section">
          <div class="form-section-title">基础信息</div>
          <div class="form-grid">
            <el-form-item label="所属应用系统" required>
              <el-select v-model="form.appSystemId" filterable style="width: 100%">
                <el-option v-for="s in appSystems" :key="s.id" :label="`${s.name} (${s.code})`" :value="s.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="系统模块编码" required>
              <el-input v-model="form.code" :disabled="!!editingRow" placeholder="创建后不可修改" />
            </el-form-item>
            <el-form-item label="系统模块名称" required>
              <el-input v-model="form.name" />
            </el-form-item>
            <el-form-item label="类型">
              <el-select v-model="form.subsystemType" clearable style="width: 100%">
                <el-option v-for="item in TYPE_OPTIONS" :key="item" :label="item" :value="item" />
              </el-select>
            </el-form-item>
            <el-form-item label="状态">
              <el-select v-model="form.status" style="width: 100%">
                <el-option v-for="item in STATUS_OPTIONS" :key="item" :label="item" :value="item" />
              </el-select>
            </el-form-item>
            <el-form-item label="互联网暴露">
              <el-select
                v-model="form.internetFacing"
                clearable
                style="width: 100%"
                placeholder="跟随所属应用系统"
              >
                <el-option label="是" :value="true" />
                <el-option label="否" :value="false" />
              </el-select>
            </el-form-item>
          </div>
          <el-form-item label="别名（扫描映射）">
            <el-input
              v-model="form.aliasNames"
              placeholder="多个别名用逗号分隔，如 transfer-api, mobile-bank-transfer"
            />
          </el-form-item>
        </div>

        <div class="form-section">
          <div class="form-section-title">组织与负责人</div>
          <div class="form-grid">
            <el-form-item label="业务部门">
              <el-tree-select
                v-model="form.bizDeptId"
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
            <el-form-item label="开发部门">
              <el-tree-select
                v-model="form.devDeptId"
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
            <el-form-item label="负责人">
              <el-select v-model="form.ownerUserId" clearable filterable style="width: 100%">
                <el-option v-for="u in userOptions" :key="u.id" :label="formatUserLabel(u)" :value="u.id" />
              </el-select>
            </el-form-item>
          </div>
        </div>

        <el-form-item>
          <el-button type="primary" :loading="saving" @click="saveForm">保存</el-button>
          <el-button @click="drawerVisible = false">取消</el-button>
        </el-form-item>
      </el-form>
    </el-drawer>

    <!-- Excel 导入弹窗 -->
    <el-dialog v-model="importVisible" title="Excel 导入系统模块" width="520px" destroy-on-close>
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

    <!-- 版本维护与仓库维护抽屉 -->
    <AssetVersionManager
      v-model="versionVisible"
      kind="subsystem"
      :asset-id="versionAssetId"
      :asset-name="versionAssetName"
      :readonly="!versionCanManage"
      @changed="loadAll"
    />
    <AssetRepoManager
      v-model="repoVisible"
      kind="subsystem"
      :asset-id="repoAssetId"
      :asset-name="repoAssetName"
    />
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue';
import { useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import {
  fetchAppSubsystems,
  createAppSubsystem,
  updateAppSubsystem,
  fetchAppSystems,
  downloadAppSubsystemImportTemplate,
  importAppSubsystems
} from '@/api/asset';
import http from '@/api/http';
import { authState, hasPerm } from '@/stores/auth';
import { buildOrgTree, filterOrgTreeNode, isOrgInSelectedScope } from '@/utils/org';
import AssetVersionPopover, { AssetVersionManager, AssetRepoManager } from '@/components/AssetVersionPopover.vue';

const router = useRouter();

const TYPE_OPTIONS = ['后端 API', '微服务', '前端', '批处理'];
const STATUS_OPTIONS = ['活跃', '下线'];

// ---------- 列表、筛选与分页 ----------
const subsystems = ref([]);
const appSystems = ref([]);
const userOptions = ref([]);
const orgUnits = ref([]);
const loading = ref(false);

const defaultFilter = () => ({
  keyword: '',
  status: '',
  appSystemId: undefined,
  bizDeptId: undefined,
  devDeptId: undefined
});
const filterForm = reactive(defaultFilter());
const appliedFilter = reactive(defaultFilter());
const currentPage = ref(1);
const pageSize = ref(20);

const orgTree = computed(() => buildOrgTree(orgUnits.value));

const filteredRows = computed(() => {
  const keyword = appliedFilter.keyword.trim().toLowerCase();
  return subsystems.value.filter((row) => {
    if (appliedFilter.status && row.status !== appliedFilter.status) return false;
    if (appliedFilter.appSystemId != null && row.appSystemId !== appliedFilter.appSystemId) return false;
    const bizDeptId = row.bizDeptId ?? row.deptId;
    if (!isOrgInSelectedScope(orgUnits.value, appliedFilter.bizDeptId, bizDeptId)) return false;
    if (!isOrgInSelectedScope(orgUnits.value, appliedFilter.devDeptId, row.devDeptId)) return false;
    if (keyword && !`${row.code || ''} ${row.name || ''}`.toLowerCase().includes(keyword)) return false;
    return true;
  });
});

const pagedRows = computed(() => {
  const start = (currentPage.value - 1) * pageSize.value;
  return filteredRows.value.slice(start, start + pageSize.value);
});

function applyFilter() {
  Object.assign(appliedFilter, { ...filterForm });
  currentPage.value = 1;
}

function resetFilter() {
  Object.assign(filterForm, defaultFilter());
  applyFilter();
}

// ---------- 权限与展示辅助 ----------
const currentUserId = computed(() => authState.me?.user?.id ?? authState.me?.id);

function canManageAsset(row) {
  const parentSystem = appSystems.value.find((s) => s.id === row.appSystemId);
  return (
    authState.roles.includes('PLATFORM_ADMIN') ||
    (currentUserId.value != null &&
      (row.ownerUserId === currentUserId.value || parentSystem?.ownerUserId === currentUserId.value))
  );
}

function formatUserLabel(user) {
  const displayName = (user?.displayName || '').trim();
  const username = (user?.username || '').trim();
  return displayName && username ? `${displayName}（${username}）` : displayName || username || '';
}

function internetFacingLabel(row) {
  if (row.internetFacing === true) return '是';
  if (row.internetFacing === false) return '否';
  if (row.parentInternetFacing === true) return '跟随系统（是）';
  if (row.parentInternetFacing === false) return '跟随系统（否）';
  return '跟随系统';
}

// ---------- 新增 / 编辑表单 ----------
const drawerVisible = ref(false);
const saving = ref(false);
const editingRow = ref(null);

const defaultForm = () => ({
  code: '',
  name: '',
  appSystemId: undefined,
  subsystemType: null,
  status: '活跃',
  bizDeptId: undefined,
  devDeptId: undefined,
  ownerUserId: undefined,
  aliasNames: '',
  internetFacing: undefined
});
const form = reactive(defaultForm());

function parentDeptFields(system) {
  return {
    bizDeptId: system?.bizDeptId ?? system?.deptId ?? undefined,
    devDeptId: system?.devDeptId ?? undefined
  };
}

// 新增模式下切换所属系统时，自动带出该系统的业务/开发部门
watch(
  () => form.appSystemId,
  (systemId) => {
    if (editingRow.value || !systemId) return;
    const system = appSystems.value.find((s) => s.id === systemId);
    Object.assign(form, parentDeptFields(system));
  }
);

async function loadAll() {
  loading.value = true;
  try {
    const [subsystemList, systemList, userList, orgList] = await Promise.all([
      fetchAppSubsystems(),
      fetchAppSystems(),
      http.get('/system/users'),
      http.get('/system/org-units')
    ]);
    subsystems.value = subsystemList || [];
    appSystems.value = systemList || [];
    userOptions.value = userList || [];
    orgUnits.value = orgList || [];
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    loading.value = false;
  }
}

function openCreate() {
  editingRow.value = null;
  const firstSystem = appSystems.value[0];
  Object.assign(form, defaultForm(), {
    appSystemId: firstSystem?.id,
    ...parentDeptFields(firstSystem)
  });
  drawerVisible.value = true;
}

function openEdit(row) {
  editingRow.value = row;
  Object.assign(form, {
    code: row.code,
    name: row.name,
    appSystemId: row.appSystemId,
    subsystemType: row.subsystemType || null,
    status: row.status || '活跃',
    bizDeptId: row.bizDeptId ?? row.deptId ?? undefined,
    devDeptId: row.devDeptId ?? undefined,
    ownerUserId: row.ownerUserId ?? undefined,
    aliasNames: row.aliasNames || '',
    internetFacing: row.internetFacing ?? undefined
  });
  drawerVisible.value = true;
}

async function saveForm() {
  if (!form.appSystemId) {
    ElMessage.warning('请选择所属系统');
    return;
  }
  if (!form.code?.trim() || !form.name?.trim()) {
    ElMessage.warning('请填写系统模块编码与名称');
    return;
  }
  saving.value = true;
  try {
    const payload = {
      code: form.code.trim(),
      name: form.name.trim(),
      appSystemId: form.appSystemId,
      subsystemType: form.subsystemType,
      status: form.status,
      bizDeptId: form.bizDeptId ?? null,
      devDeptId: form.devDeptId ?? null,
      deptId: form.bizDeptId ?? null,
      ownerUserId: form.ownerUserId ?? null,
      aliasNames: form.aliasNames || null,
      internetFacing: form.internetFacing ?? null
    };
    if (editingRow.value) {
      await updateAppSubsystem(editingRow.value.id, payload);
    } else {
      await createAppSubsystem(payload);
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

// ---------- 版本与仓库抽屉 ----------
const versionVisible = ref(false);
const versionAssetId = ref(0);
const versionAssetName = ref('');
const versionCanManage = ref(false);
const repoVisible = ref(false);
const repoAssetId = ref(0);
const repoAssetName = ref('');

function openVersionDrawer(row) {
  versionAssetId.value = row.id;
  versionAssetName.value = row.name || row.code;
  versionCanManage.value = canManageAsset(row);
  versionVisible.value = true;
}

function openRepoDrawer(row) {
  repoAssetId.value = row.id;
  repoAssetName.value = row.name || row.code;
  repoVisible.value = true;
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
    await downloadAppSubsystemImportTemplate();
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
    const result = await importAppSubsystems(rawFile);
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
  margin-bottom: 8px;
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
