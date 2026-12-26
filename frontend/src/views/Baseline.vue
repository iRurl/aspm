<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  createBaseline,
  deleteBaseline,
  fetchBaselineItems,
  fetchBaselines,
  removeBaselineItem,
  updateBaseline
} from '@/api/baseline'
import { fetchAppSubsystems, fetchAppSystems } from '@/api/asset'
import { hasPerm } from '@/stores/auth'

const PAGE_SIZE = 20
const ITEM_PAGE_SIZE = 20

const router = useRouter()
const canManage = computed(() => hasPerm('vuln.baseline.manage'))
const actionColumnWidth = computed(() => (canManage.value ? 168 : 72))

const loading = ref(false)
const baselines = ref([])
const total = ref(0)
const page = ref(0)
const appSystems = ref([])
const appSubsystems = ref([])

const filters = reactive({
  keyword: '',
  status: 'ACTIVE',
  scopeType: '',
  scopeId: undefined,
  parentSystemId: undefined
})

// 新建 / 编辑基线弹窗
const editDialogVisible = ref(false)
const editingId = ref(null)
const saving = ref(false)
const editForm = reactive({
  name: '',
  scopeType: 'APP_SYSTEM',
  scopeId: undefined,
  parentSystemId: undefined,
  status: 'ACTIVE',
  description: ''
})

const filteredEditSubsystems = computed(() =>
  editForm.parentSystemId
    ? appSubsystems.value.filter((item) => item.appSystemId === editForm.parentSystemId)
    : appSubsystems.value
)

const filteredQuerySubsystems = computed(() =>
  filters.parentSystemId
    ? appSubsystems.value.filter((item) => item.appSystemId === filters.parentSystemId)
    : appSubsystems.value
)

// 基线成员抽屉
const memberDrawerVisible = ref(false)
const currentBaseline = ref(null)
const members = ref([])
const membersLoading = ref(false)
const memberTotal = ref(0)
const memberPage = ref(0)

function formatDateTime(value) {
  if (value == null || value === '') return '—'
  const date = value instanceof Date ? value : new Date(value)
  if (Number.isNaN(date.getTime())) return String(value)
  const pad = (n) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

function scopeLabel(row) {
  const scopeTypeLabel = row.scopeType === 'APP_SYSTEM' ? '应用系统' : '系统模块'
  return `${scopeTypeLabel} · ${row.scopeName || '#' + row.scopeId}`
}

function statusLabel(status) {
  return status === 'DISABLED' ? '失效' : '生效中'
}

function handleQueryScopeTypeChange() {
  filters.scopeId = undefined
  filters.parentSystemId = undefined
}

function handleEditScopeTypeChange() {
  editForm.scopeId = undefined
  editForm.parentSystemId = undefined
}

async function loadScopeOptions() {
  try {
    const [systems, subsystems] = await Promise.all([
      fetchAppSystems(),
      fetchAppSubsystems()
    ])
    appSystems.value = systems || []
    appSubsystems.value = subsystems || []
  } catch (err) {
    ElMessage.error(err.message || '加载范围选项失败')
  }
}

async function loadBaselines() {
  loading.value = true
  try {
    const result = await fetchBaselines({
      page: page.value,
      size: PAGE_SIZE,
      keyword: filters.keyword || undefined,
      status: filters.status || undefined,
      scopeType: filters.scopeType || undefined,
      scopeId: filters.scopeId
    })
    baselines.value = result?.content || []
    total.value = result?.totalElements || 0
  } catch (err) {
    ElMessage.error(err.message || '加载基线失败')
  } finally {
    loading.value = false
  }
}

function searchBaselines() {
  page.value = 0
  loadBaselines()
}

function resetFilters() {
  filters.keyword = ''
  filters.status = 'ACTIVE'
  filters.scopeType = ''
  filters.scopeId = undefined
  filters.parentSystemId = undefined
  searchBaselines()
}

function handlePageChange(currentPage) {
  page.value = currentPage - 1
  loadBaselines()
}

function openCreateDialog() {
  editingId.value = null
  Object.assign(editForm, {
    name: '',
    scopeType: 'APP_SYSTEM',
    scopeId: undefined,
    parentSystemId: undefined,
    status: 'ACTIVE',
    description: ''
  })
  editDialogVisible.value = true
}

function openEditDialog(row) {
  editingId.value = row.id
  Object.assign(editForm, {
    name: row.name,
    scopeType: row.scopeType === 'APP_SUBSYSTEM' ? 'APP_SUBSYSTEM' : 'APP_SYSTEM',
    scopeId: row.scopeId,
    status: row.status === 'DISABLED' ? 'DISABLED' : 'ACTIVE',
    description: row.description || '',
    parentSystemId: undefined
  })
  if (editForm.scopeType === 'APP_SUBSYSTEM') {
    editForm.parentSystemId = appSubsystems.value.find(
      (item) => item.id === row.scopeId
    )?.appSystemId
  }
  editDialogVisible.value = true
}

async function saveBaseline() {
  if (!editForm.name.trim()) {
    ElMessage.warning('请填写名称')
    return
  }
  if (!editForm.scopeId) {
    ElMessage.warning(
      editForm.scopeType === 'APP_SYSTEM' ? '请选择应用系统' : '请选择系统模块'
    )
    return
  }
  saving.value = true
  try {
    if (editingId.value) {
      await updateBaseline(editingId.value, {
        name: editForm.name.trim(),
        description: editForm.description,
        scopeType: editForm.scopeType,
        scopeId: editForm.scopeId,
        status: editForm.status
      })
      ElMessage.success('已保存')
    } else {
      await createBaseline({
        name: editForm.name.trim(),
        scopeType: editForm.scopeType,
        scopeId: editForm.scopeId,
        description: editForm.description || undefined
      })
      ElMessage.success('已创建')
    }
    editDialogVisible.value = false
    loadBaselines()
  } catch (err) {
    ElMessage.error(err.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(
      `删除基线「${row.name}」及其成员关系，不可恢复。确认？`,
      '删除',
      { type: 'error' }
    )
  } catch {
    return
  }
  try {
    await deleteBaseline(row.id)
    ElMessage.success('已删除')
    loadBaselines()
  } catch (err) {
    ElMessage.error(err.message || '删除失败')
  }
}

function openMemberDrawer(row) {
  currentBaseline.value = row
  memberPage.value = 0
  memberDrawerVisible.value = true
  loadMembers()
}

async function loadMembers() {
  if (!currentBaseline.value) return
  membersLoading.value = true
  try {
    const result = await fetchBaselineItems(
      currentBaseline.value.id,
      memberPage.value,
      ITEM_PAGE_SIZE
    )
    members.value = result?.content || []
    memberTotal.value = result?.totalElements || 0
  } catch (err) {
    ElMessage.error(err.message || '加载成员失败')
  } finally {
    membersLoading.value = false
  }
}

function handleMemberPageChange(currentPage) {
  memberPage.value = currentPage - 1
  loadMembers()
}

async function handleRemoveMember(item) {
  if (!currentBaseline.value) return
  try {
    await ElMessageBox.confirm(
      `移出漏洞「${item.title || item.vulnerabilityId}」？`,
      '移出基线',
      { type: 'warning' }
    )
  } catch {
    return
  }
  try {
    await removeBaselineItem(currentBaseline.value.id, item.vulnerabilityId)
    ElMessage.success('已移出')
    loadMembers()
    loadBaselines()
  } catch (err) {
    ElMessage.error(err.message || '移出失败')
  }
}

onMounted(async () => {
  await loadScopeOptions()
  await loadBaselines()
})
</script>

<template>
  <div class="page">
    <div class="page-header">
      <div class="title-with-help">
        <h1 class="page-title">漏洞基线</h1>
        <el-popover placement="bottom-start" width="360" trigger="hover">
          <template #reference>
            <button type="button" class="help-btn" aria-label="基线说明">
              <el-icon :size="16"><QuestionFilled /></el-icon>
            </button>
          </template>
          <div class="help-pop">
            <p class="help-title">基线用途</p>
            <p>纳入基线的漏洞按专项修复计划治理，不再进入日常「待跟踪 / 待处置」清单。</p>
            <p>扫描仍会发现并保留记录，但默认不按日常处置流程催办；请维护计划修复时间并跟踪关闭进度。</p>
            <p class="help-note">状态：生效中保持待跟踪豁免；设为「失效」后取消豁免，漏洞详情不再显示「基线」标签。</p>
          </div>
        </el-popover>
      </div>
      <div class="header-actions">
        <el-button v-if="canManage" type="primary" @click="openCreateDialog">
          新建基线
        </el-button>
        <el-button @click="loadBaselines">刷新</el-button>
      </div>
    </div>

    <div class="page-card filter-card">
      <el-form inline @submit.prevent>
        <el-form-item label="关键词">
          <el-input
            v-model="filters.keyword"
            clearable
            placeholder="基线名称"
            @keyup.enter="searchBaselines"
          />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="filters.status" clearable placeholder="全部" style="width: 130px">
            <el-option label="生效中" value="ACTIVE" />
            <el-option label="失效" value="DISABLED" />
          </el-select>
        </el-form-item>
        <el-form-item label="范围类型">
          <el-select
            v-model="filters.scopeType"
            clearable
            placeholder="全部"
            style="width: 140px"
            @change="handleQueryScopeTypeChange"
          >
            <el-option label="应用系统" value="APP_SYSTEM" />
            <el-option label="系统模块" value="APP_SUBSYSTEM" />
          </el-select>
        </el-form-item>
        <template v-if="filters.scopeType === 'APP_SYSTEM'">
          <el-form-item label="应用系统">
            <el-select
              v-model="filters.scopeId"
              clearable
              filterable
              placeholder="全部"
              style="width: 200px"
            >
              <el-option
                v-for="item in appSystems"
                :key="item.id"
                :label="item.name"
                :value="item.id"
              />
            </el-select>
          </el-form-item>
        </template>
        <template v-else-if="filters.scopeType === 'APP_SUBSYSTEM'">
          <el-form-item label="应用系统">
            <el-select
              v-model="filters.parentSystemId"
              clearable
              filterable
              placeholder="筛选系统模块"
              style="width: 180px"
              @change="filters.scopeId = undefined"
            >
              <el-option
                v-for="item in appSystems"
                :key="item.id"
                :label="item.name"
                :value="item.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="系统模块">
            <el-select
              v-model="filters.scopeId"
              clearable
              filterable
              placeholder="全部"
              style="width: 200px"
            >
              <el-option
                v-for="item in filteredQuerySubsystems"
                :key="item.id"
                :label="item.name"
                :value="item.id"
              />
            </el-select>
          </el-form-item>
        </template>
        <el-form-item>
          <el-button type="primary" @click="searchBaselines">查询</el-button>
          <el-button @click="resetFilters">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <div class="page-card">
      <el-table
        v-loading="loading"
        :data="baselines"
        stripe
        border
        style="width: 100%"
      >
        <el-table-column prop="id" label="ID" width="72" />
        <el-table-column
          prop="name"
          label="名称"
          min-width="160"
          show-overflow-tooltip
        />
        <el-table-column label="范围" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">{{ scopeLabel(row) }}</template>
        </el-table-column>
        <el-table-column prop="activeItemCount" label="成员数" width="90" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">{{ statusLabel(row.status) }}</template>
        </el-table-column>
        <el-table-column label="创建人员" width="120" show-overflow-tooltip>
          <template #default="{ row }">{{ row.createdByName || '-' }}</template>
        </el-table-column>
        <el-table-column label="创建时间" width="168" show-overflow-tooltip>
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column
          label="操作"
          :width="actionColumnWidth"
          :fixed="canManage ? 'right' : false"
        >
          <template #default="{ row }">
            <el-button link type="primary" @click="openMemberDrawer(row)">成员</el-button>
            <el-button v-if="canManage" link type="primary" @click="openEditDialog(row)">
              编辑
            </el-button>
            <el-button v-if="canManage" link type="danger" @click="handleDelete(row)">
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pagination-bar">
        <el-pagination
          background
          layout="total, prev, pager, next"
          :total="total"
          :page-size="PAGE_SIZE"
          :current-page="page + 1"
          @current-change="handlePageChange"
        />
      </div>
    </div>

    <el-dialog
      v-model="editDialogVisible"
      :title="editingId ? '编辑基线' : '新建基线'"
      width="520px"
      destroy-on-close
    >
      <el-form label-width="110px">
        <el-form-item label="名称" required>
          <el-input v-model="editForm.name" placeholder="基线名称" />
        </el-form-item>
        <el-form-item label="范围类型" required>
          <el-select
            v-model="editForm.scopeType"
            style="width: 100%"
            @change="handleEditScopeTypeChange"
          >
            <el-option label="应用系统" value="APP_SYSTEM" />
            <el-option label="系统模块" value="APP_SUBSYSTEM" />
          </el-select>
        </el-form-item>
        <el-form-item
          v-if="editForm.scopeType === 'APP_SYSTEM'"
          label="应用系统"
          required
        >
          <el-select
            v-model="editForm.scopeId"
            filterable
            placeholder="请选择应用系统"
            style="width: 100%"
          >
            <el-option
              v-for="item in appSystems"
              :key="item.id"
              :label="item.name"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <template v-else>
          <el-form-item label="应用系统" required>
            <el-select
              v-model="editForm.parentSystemId"
              filterable
              clearable
              placeholder="先选系统（可筛选系统模块）"
              style="width: 100%"
              @change="editForm.scopeId = undefined"
            >
              <el-option
                v-for="item in appSystems"
                :key="item.id"
                :label="item.name"
                :value="item.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="系统模块" required>
            <el-select
              v-model="editForm.scopeId"
              filterable
              placeholder="请选择系统模块"
              style="width: 100%"
            >
              <el-option
                v-for="item in filteredEditSubsystems"
                :key="item.id"
                :label="item.name"
                :value="item.id"
              />
            </el-select>
          </el-form-item>
        </template>
        <el-form-item label="状态" required>
          <el-select v-model="editForm.status" style="width: 100%">
            <el-option label="生效中" value="ACTIVE" />
            <el-option label="失效" value="DISABLED" />
          </el-select>
        </el-form-item>
        <el-form-item label="说明">
          <el-input v-model="editForm.description" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveBaseline">
          {{ editingId ? '保存' : '创建' }}
        </el-button>
      </template>
    </el-dialog>

    <el-drawer
      v-model="memberDrawerVisible"
      :title="currentBaseline ? `基线成员 · ${currentBaseline.name}` : '成员'"
      size="720px"
    >
      <div v-if="currentBaseline" class="drawer-body">
        <p v-if="canManage && currentBaseline.status !== 'DISABLED'" class="drawer-tip">
          请在「漏洞列表」勾选后点「加入基线」，或在漏洞详情中加入；此处可查看成员并移出。
        </p>
        <p v-else-if="currentBaseline.status === 'DISABLED'" class="drawer-tip">
          当前基线已失效，成员不再享受待跟踪豁免，漏洞详情也不再显示「基线」标签。
        </p>
        <el-table
          v-loading="membersLoading"
          :data="members"
          stripe
          border
          size="small"
          max-height="520"
          style="width: 100%"
        >
          <el-table-column label="漏洞" width="88">
            <template #default="{ row }">
              <el-button
                link
                type="primary"
                @click="router.push(`/vulnerabilities/${row.vulnerabilityId}`)"
              >
                查看
              </el-button>
            </template>
          </el-table-column>
          <el-table-column
            prop="title"
            label="标题"
            min-width="180"
            show-overflow-tooltip
          />
          <el-table-column prop="planFixAt" label="计划修复" width="120" />
          <el-table-column
            prop="planNote"
            label="计划说明"
            min-width="120"
            show-overflow-tooltip
          />
          <el-table-column v-if="canManage" label="操作" width="90">
            <template #default="{ row }">
              <el-button link type="danger" @click="handleRemoveMember(row)">
                移出
              </el-button>
            </template>
          </el-table-column>
        </el-table>
        <div class="pagination-bar">
          <el-pagination
            background
            small
            layout="total, prev, pager, next"
            :total="memberTotal"
            :page-size="ITEM_PAGE_SIZE"
            :current-page="memberPage + 1"
            @current-change="handleMemberPageChange"
          />
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<style scoped>
.page {
  padding: 16px;
  color: var(--el-text-color-primary);
}

.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}

.title-with-help,
.header-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.page-title {
  margin: 0;
  font-size: 20px;
  font-weight: 600;
}

.help-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 0;
  border: none;
  background: transparent;
  color: var(--el-text-color-secondary);
  cursor: help;
  line-height: 1;
}

.help-btn:hover {
  color: var(--el-color-primary);
}

.help-pop p {
  margin: 0 0 8px;
  font-size: 13px;
  line-height: 1.55;
  color: var(--el-text-color-regular);
}

.help-pop p:last-child {
  margin-bottom: 0;
}

.help-title {
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.help-note {
  color: var(--el-text-color-secondary);
  font-size: 12px;
}

.page-card {
  background: var(--bg-elevated);
  border-radius: 8px;
  padding: 16px;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.06);
}

.filter-card {
  margin-bottom: 12px;
  padding-bottom: 0;
}

.drawer-tip {
  margin: 0 0 12px;
  font-size: 13px;
  color: var(--el-text-color-secondary);
  line-height: 1.5;
}

.pagination-bar {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}
</style>
