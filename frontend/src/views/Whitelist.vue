<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  createWhitelist,
  deleteWhitelistAttachment,
  downloadWhitelistAttachment,
  fetchWhitelist,
  fetchWhitelists,
  revokeWhitelist,
  updateWhitelist,
  uploadWhitelistAttachment
} from '@/api/whitelist'
import { fetchVulnerability, fetchVulnerabilities } from '@/api/vuln'
import { fetchAppSubsystems, fetchAppSystems } from '@/api/asset'
import { severityLabel } from '@/utils/severity'
import { hasPerm } from '@/stores/auth'

const PAGE_SIZE = 20
const canManage = computed(() => hasPerm('vuln.whitelist.manage'))

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const page = ref(0)
const filters = reactive({ keyword: '', status: 'ACTIVE' })

const appSystems = ref([])
const appSubsystems = ref([])

// 新建规则
const createDialogVisible = ref(false)
const saving = ref(false)
const createFiles = ref([])
const createForm = reactive({
  matchType: 'SINGLE_VULN',
  matchVulnerabilityIds: [],
  matchCve: '',
  matchVendorVulnId: '',
  scopeType: 'APP_SUBSYSTEM',
  scopeAppSystemIds: [],
  scopeAppSubsystemIds: [],
  parentSystemId: undefined,
  expiresAt: '',
  reason: ''
})

// 候选漏洞与已选漏洞缓存
const candidateLoading = ref(false)
const candidates = ref([])
const vulnCache = reactive({})

const filteredSubsystems = computed(() =>
  createForm.parentSystemId
    ? appSubsystems.value.filter((item) => item.appSystemId === createForm.parentSystemId)
    : appSubsystems.value
)

const hasScope = computed(() =>
  createForm.scopeType === 'APP_SYSTEM'
    ? createForm.scopeAppSystemIds.length > 0
    : createForm.scopeAppSubsystemIds.length > 0
)

const selectedVulns = computed(() =>
  createForm.matchVulnerabilityIds.map((id) => vulnCache[id]).filter(Boolean)
)

const mergedCandidateOptions = computed(() => {
  const map = new Map()
  for (const item of candidates.value) map.set(item.id, item)
  for (const item of selectedVulns.value) map.set(item.id, item)
  return [...map.values()]
})

// 修改规则与证明材料弹窗
const editDialogVisible = ref(false)
const currentRule = ref(null)
const editForm = reactive({ expiresAt: '', reason: '' })
const editAttachments = ref([])

const attachDialogVisible = ref(false)
const attachRuleId = ref(null)
const attachList = ref([])

function formatDateTime(value) {
  if (value == null || value === '') return '—'
  const date = value instanceof Date ? value : new Date(value)
  if (Number.isNaN(date.getTime())) return String(value)
  const pad = (n) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

function matchTypeLabel(type) {
  if (type === 'SINGLE_VULN') return '单条漏洞'
  if (type === 'CVE') return 'CVE'
  if (type === 'VENDOR_VULN_ID') return '厂商编号'
  return type || '-'
}

function statusLabel(status) {
  if (status === 'ACTIVE') return '生效中'
  if (status === 'EXPIRED') return '已过期'
  if (status === 'REVOKED') return '已撤销'
  return status || '-'
}

function dispositionLabel(status) {
  const labels = {
    PENDING: '未处置',
    IN_PROGRESS: '处置中',
    FIXED: '已修复',
    CLOSED: '已关闭',
    FALSE_POSITIVE: '误报',
    ACCEPTED: '已接受'
  }
  return labels[status] || status || '-'
}

function scopeSummary(row) {
  const scopeLabel =
    row.scopeType === 'APP_SYSTEM'
      ? '应用系统'
      : row.scopeType === 'APP_SUBSYSTEM'
        ? '系统模块'
        : row.scopeType || '范围'
  const scopeName = row.scopeName || '-'
  return row.matchType === 'SINGLE_VULN'
    ? `单条 · ${scopeLabel} · ${scopeName}`
    : `${scopeLabel} · ${scopeName}`
}

function matchSummary(row) {
  if (row.matchType === 'SINGLE_VULN') {
    const vuln = row.matchVuln
    if (vuln) {
      return [
        `#${vuln.id}`,
        vuln.title,
        vuln.vendorVulnId || vuln.cveId,
        vuln.severityLevel ? severityLabel(vuln.severityLevel) : ''
      ]
        .filter(Boolean)
        .join(' · ')
    }
    return row.matchVulnerabilityId ? `漏洞#${row.matchVulnerabilityId}` : '-'
  }
  if (row.matchType === 'CVE') return row.matchCve || '-'
  if (row.matchType === 'VENDOR_VULN_ID') return row.matchVendorVulnId || '-'
  return row.title || '-'
}

function vulnOptionLabel(item) {
  return [
    `#${item.id}`,
    item.title || '',
    item.vendorVulnId || item.cveId || '',
    severityLabel(item.severityLevel)
  ]
    .filter(Boolean)
    .join(' · ')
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

async function loadWhitelists() {
  loading.value = true
  try {
    const result = await fetchWhitelists({
      page: page.value,
      size: PAGE_SIZE,
      keyword: filters.keyword || undefined,
      status: filters.status || undefined
    })
    rows.value = result?.content || []
    total.value = result?.totalElements || 0
  } catch (err) {
    ElMessage.error(err.message || '加载白名单失败')
  } finally {
    loading.value = false
  }
}

function searchWhitelists() {
  page.value = 0
  loadWhitelists()
}

function resetFilters() {
  filters.keyword = ''
  filters.status = 'ACTIVE'
  searchWhitelists()
}

function handlePageChange(currentPage) {
  page.value = currentPage - 1
  loadWhitelists()
}

function clearSelectedVulns() {
  createForm.matchVulnerabilityIds = []
  candidates.value = []
  for (const key of Object.keys(vulnCache)) delete vulnCache[key]
}

function handleMatchTypeChange() {
  createForm.matchVulnerabilityIds = []
  createForm.matchCve = ''
  createForm.matchVendorVulnId = ''
  clearSelectedVulns()
}

function handleScopeTypeChange() {
  createForm.scopeAppSystemIds = []
  createForm.scopeAppSubsystemIds = []
  createForm.parentSystemId = undefined
  clearSelectedVulns()
}

function handleParentSystemChange() {
  createForm.scopeAppSubsystemIds = []
  clearSelectedVulns()
}

function handleScopeChange() {
  clearSelectedVulns()
  if (createForm.matchType === 'SINGLE_VULN' && hasScope.value) {
    searchVulnCandidates('')
  }
}

function cacheVulns(list) {
  for (const item of list || []) vulnCache[item.id] = item
}

async function searchVulnCandidates(keyword) {
  if (!hasScope.value) {
    candidates.value = []
    return
  }
  candidateLoading.value = true
  try {
    const kw = keyword?.trim() || undefined
    const requests =
      createForm.scopeType === 'APP_SYSTEM'
        ? createForm.scopeAppSystemIds.map((id) =>
            fetchVulnerabilities({
              page: 0,
              size: 30,
              keyword: kw,
              appSystemId: id,
              excludeTrackExempted: false
            })
          )
        : createForm.scopeAppSubsystemIds.map((id) =>
            fetchVulnerabilities({
              page: 0,
              size: 30,
              keyword: kw,
              appSubsystemId: id,
              excludeTrackExempted: false
            })
          )
    const results = await Promise.all(requests)
    const map = new Map()
    for (const result of results) {
      for (const item of result?.content || []) map.set(item.id, item)
    }
    candidates.value = [...map.values()]
    cacheVulns(candidates.value)
  } catch (err) {
    candidates.value = []
    ElMessage.error(err.message || '搜索漏洞失败')
  } finally {
    candidateLoading.value = false
  }
}

// 选中漏洞时补拉详情缓存，保证切换搜索词后已选概要仍能展示
function handleVulnIdsChange(ids) {
  const missingIds = (ids || []).filter((id) => !vulnCache[id])
  if (!missingIds.length) return
  Promise.all(missingIds.map((id) => fetchVulnerability(id)))
    .then((list) => cacheVulns(list))
    .catch((err) => ElMessage.error(err.message || '加载漏洞详情失败'))
}

function openCreateDialog() {
  Object.assign(createForm, {
    matchType: 'SINGLE_VULN',
    matchVulnerabilityIds: [],
    matchCve: '',
    matchVendorVulnId: '',
    scopeType: 'APP_SUBSYSTEM',
    scopeAppSystemIds: [],
    scopeAppSubsystemIds: [],
    parentSystemId: undefined,
    expiresAt: '',
    reason: ''
  })
  createFiles.value = []
  clearSelectedVulns()
  createDialogVisible.value = true
}

function handleCreateFilesChange(event) {
  createFiles.value = event.target.files ? Array.from(event.target.files) : []
}

function createdRuleIds(result) {
  if (result?.items?.length) return result.items.map((item) => item.id)
  return result?.id ? [result.id] : []
}

async function uploadAttachmentsForRules(ruleIds, files) {
  for (const ruleId of ruleIds) {
    for (const file of files) {
      await uploadWhitelistAttachment(ruleId, file)
    }
  }
}

async function submitCreate() {
  if (!createForm.reason.trim()) {
    ElMessage.warning('请填写原因')
    return
  }
  const payload = {
    matchType: createForm.matchType,
    reason: createForm.reason.trim(),
    expiresAt: createForm.expiresAt || null,
    scopeType: createForm.scopeType
  }
  if (createForm.scopeType === 'APP_SYSTEM') {
    if (!createForm.scopeAppSystemIds.length) {
      ElMessage.warning('请至少选择一个应用系统')
      return
    }
    payload.scopeAppSystemIds = createForm.scopeAppSystemIds
  } else if (createForm.scopeAppSubsystemIds.length) {
    payload.scopeAppSubsystemIds = createForm.scopeAppSubsystemIds
  } else {
    ElMessage.warning('请至少选择一个系统模块')
    return
  }

  if (createForm.matchType === 'SINGLE_VULN') {
    if (!createForm.matchVulnerabilityIds.length) {
      ElMessage.warning('请至少选择一个漏洞')
      return
    }
    payload.matchVulnerabilityIds = createForm.matchVulnerabilityIds
  } else if (createForm.matchType === 'CVE') {
    if (!createForm.matchCve.trim()) {
      ElMessage.warning('请填写 CVE')
      return
    }
    payload.matchCve = createForm.matchCve.trim()
  } else if (createForm.matchType === 'VENDOR_VULN_ID') {
    if (!createForm.matchVendorVulnId.trim()) {
      ElMessage.warning('请填写厂商编号')
      return
    }
    payload.matchVendorVulnId = createForm.matchVendorVulnId.trim()
  }

  saving.value = true
  try {
    const result = await createWhitelist(payload)
    const createdCount = result?.created || 1
    const ruleIds = createdRuleIds(result)
    if (createFiles.value.length && ruleIds.length) {
      try {
        await uploadAttachmentsForRules(ruleIds, createFiles.value)
      } catch (uploadErr) {
        ElMessage.warning(
          `规则已创建。证明材料没传上：${uploadErr.message}。可在修改里补传。`
        )
        createDialogVisible.value = false
        loadWhitelists()
        return
      }
    }
    ElMessage.success(createdCount > 1 ? `已创建 ${createdCount} 条规则` : '已创建')
    createDialogVisible.value = false
    loadWhitelists()
  } catch (err) {
    ElMessage.error(err.message || '创建失败')
  } finally {
    saving.value = false
  }
}

async function openEditDialog(row) {
  currentRule.value = row
  editForm.expiresAt = row.expiresAt ? formatDateTime(row.expiresAt) : ''
  editForm.reason = row.reason || ''
  editAttachments.value = row.attachments || []
  editDialogVisible.value = true
  try {
    const detail = await fetchWhitelist(row.id)
    currentRule.value = detail
    editAttachments.value = detail?.attachments || []
  } catch (err) {
    ElMessage.error(err.message || '加载白名单详情失败')
  }
}

async function handleEditFileUpload(event) {
  const input = event.target
  const file = input.files?.[0]
  input.value = ''
  if (!file || !currentRule.value) return
  try {
    await uploadWhitelistAttachment(currentRule.value.id, file)
    const detail = await fetchWhitelist(currentRule.value.id)
    editAttachments.value = detail?.attachments || []
    ElMessage.success('已上传')
    loadWhitelists()
  } catch (err) {
    ElMessage.error(err.message || '上传失败')
  }
}

async function openAttachmentDialog(row) {
  attachRuleId.value = row.id
  attachList.value = row.attachments || []
  attachDialogVisible.value = true
  try {
    const detail = await fetchWhitelist(row.id)
    attachList.value = detail?.attachments || []
  } catch (err) {
    ElMessage.error(err.message || '加载证明材料失败')
  }
}

async function handleDownloadAttachment(ruleId, attachment) {
  try {
    await downloadWhitelistAttachment(ruleId, attachment)
  } catch (err) {
    ElMessage.error(err.message || '下载失败')
  }
}

async function handleDeleteAttachment(attachment) {
  if (!currentRule.value) return
  try {
    await deleteWhitelistAttachment(currentRule.value.id, attachment.id)
    editAttachments.value = editAttachments.value.filter(
      (item) => item.id !== attachment.id
    )
    ElMessage.success('已删除')
    loadWhitelists()
  } catch (err) {
    ElMessage.error(err.message || '删除失败')
  }
}

async function submitEdit() {
  if (!currentRule.value) return
  if (!editForm.reason.trim()) {
    ElMessage.warning('请填写原因')
    return
  }
  saving.value = true
  try {
    await updateWhitelist(currentRule.value.id, {
      expiresAt: editForm.expiresAt || null,
      reason: editForm.reason.trim()
    })
    ElMessage.success('已保存')
    editDialogVisible.value = false
    loadWhitelists()
  } catch (err) {
    ElMessage.error(err.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function handleRevoke(row) {
  try {
    await ElMessageBox.confirm(`撤销规则 ${row.ruleNo}？`, '撤销', {
      type: 'warning'
    })
  } catch {
    return
  }
  try {
    await revokeWhitelist(row.id)
    ElMessage.success('已撤销')
    loadWhitelists()
  } catch (err) {
    ElMessage.error(err.message || '撤销失败')
  }
}

onMounted(async () => {
  await loadScopeOptions()
  await loadWhitelists()
})
</script>

<template>
  <div class="page">
    <div class="page-header">
      <h1 class="page-title">漏洞白名单</h1>
      <div class="header-actions">
        <el-button v-if="canManage" type="primary" @click="openCreateDialog">
          新建规则
        </el-button>
        <el-button @click="loadWhitelists">刷新</el-button>
      </div>
    </div>

    <div class="page-card filter-card">
      <el-form inline @submit.prevent>
        <el-form-item label="关键词">
          <el-input
            v-model="filters.keyword"
            clearable
            placeholder="规则号/CVE/厂商编号/原因"
            @keyup.enter="searchWhitelists"
          />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="filters.status" clearable placeholder="全部" style="width: 120px">
            <el-option label="生效中" value="ACTIVE" />
            <el-option label="已过期" value="EXPIRED" />
            <el-option label="已撤销" value="REVOKED" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="searchWhitelists">查询</el-button>
          <el-button @click="resetFilters">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <div class="page-card">
      <el-table
        v-loading="loading"
        :data="rows"
        stripe
        border
        style="width: 100%"
      >
        <el-table-column
          prop="ruleNo"
          label="规则编号"
          min-width="150"
          show-overflow-tooltip
        />
        <el-table-column label="匹配" width="110">
          <template #default="{ row }">{{ matchTypeLabel(row.matchType) }}</template>
        </el-table-column>
        <el-table-column label="漏洞概要" min-width="240" show-overflow-tooltip>
          <template #default="{ row }">{{ matchSummary(row) }}</template>
        </el-table-column>
        <el-table-column label="加白范围" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ scopeSummary(row) }}</template>
        </el-table-column>
        <el-table-column label="到期时间" width="168">
          <template #default="{ row }">
            {{ row.expiresAt ? formatDateTime(row.expiresAt) : '永久' }}
          </template>
        </el-table-column>
        <el-table-column
          prop="reason"
          label="原因"
          min-width="140"
          show-overflow-tooltip
        />
        <el-table-column label="证明材料" width="90">
          <template #default="{ row }">
            <el-button
              v-if="row.attachmentCount"
              link
              type="primary"
              @click="openAttachmentDialog(row)"
            >
              {{ row.attachmentCount }}
            </el-button>
            <span v-else>0</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">{{ statusLabel(row.status) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <template v-if="canManage && row.status === 'ACTIVE'">
              <el-button link type="primary" @click="openEditDialog(row)">
                修改
              </el-button>
              <el-button link type="danger" @click="handleRevoke(row)">
                撤销
              </el-button>
            </template>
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
      v-model="createDialogVisible"
      title="新建白名单规则"
      width="600px"
      destroy-on-close
    >
      <el-form label-width="110px">
        <el-form-item label="匹配方式" required>
          <el-select
            v-model="createForm.matchType"
            style="width: 100%"
            @change="handleMatchTypeChange"
          >
            <el-option label="单条漏洞" value="SINGLE_VULN" />
            <el-option label="CVE" value="CVE" />
            <el-option label="厂商编号" value="VENDOR_VULN_ID" />
          </el-select>
        </el-form-item>

        <el-form-item label="范围类型" required>
          <el-select
            v-model="createForm.scopeType"
            style="width: 100%"
            @change="handleScopeTypeChange"
          >
            <el-option label="应用系统" value="APP_SYSTEM" />
            <el-option label="系统模块" value="APP_SUBSYSTEM" />
          </el-select>
        </el-form-item>

        <el-form-item
          v-if="createForm.scopeType === 'APP_SYSTEM'"
          label="应用系统"
          required
        >
          <el-select
            v-model="createForm.scopeAppSystemIds"
            multiple
            filterable
            collapse-tags
            collapse-tags-tooltip
            placeholder="可多选应用系统"
            style="width: 100%"
            @change="handleScopeChange"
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
          <el-form-item label="应用系统">
            <el-select
              v-model="createForm.parentSystemId"
              filterable
              clearable
              placeholder="先选系统（筛选系统模块）"
              style="width: 100%"
              @change="handleParentSystemChange"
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
              v-model="createForm.scopeAppSubsystemIds"
              multiple
              filterable
              collapse-tags
              collapse-tags-tooltip
              placeholder="可多选系统模块"
              style="width: 100%"
              @change="handleScopeChange"
            >
              <el-option
                v-for="item in filteredSubsystems"
                :key="item.id"
                :label="item.name"
                :value="item.id"
              />
            </el-select>
          </el-form-item>
        </template>

        <template v-if="createForm.matchType === 'SINGLE_VULN'">
          <el-form-item label="选择漏洞" required>
            <el-select
              v-model="createForm.matchVulnerabilityIds"
              multiple
              filterable
              remote
              clearable
              collapse-tags
              collapse-tags-tooltip
              :remote-method="searchVulnCandidates"
              :loading="candidateLoading"
              :disabled="!hasScope"
              placeholder="输入标题 / 第三方编号 / CVE 搜索，可多选"
              style="width: 100%"
              @change="handleVulnIdsChange"
              @visible-change="(visible) => visible && hasScope && searchVulnCandidates('')"
            />
            <p v-if="!hasScope" class="field-hint">请先选范围</p>
          </el-form-item>
          <el-form-item v-if="selectedVulns.length" label="已选概要">
            <div class="vuln-preview-list">
              <div
                v-for="item in selectedVulns"
                :key="item.id"
                class="vuln-preview"
              >
                <div><strong>#{{ item.id }}</strong> {{ item.title || '-' }}</div>
                <div class="vuln-preview-meta">
                  级别 {{ severityLabel(item.severityLevel) }} ·
                  {{ dispositionLabel(item.dispositionStatus) }}
                  <span v-if="item.vendorVulnId"> · {{ item.vendorVulnId }}</span>
                  <span v-if="item.cveId"> · {{ item.cveId }}</span>
                </div>
              </div>
            </div>
          </el-form-item>
        </template>

        <el-form-item v-if="createForm.matchType === 'CVE'" label="CVE" required>
          <el-input v-model="createForm.matchCve" placeholder="CVE-xxxx-xxxxx" />
        </el-form-item>
        <el-form-item
          v-if="createForm.matchType === 'VENDOR_VULN_ID'"
          label="厂商编号"
          required
        >
          <el-input v-model="createForm.matchVendorVulnId" />
        </el-form-item>

        <el-form-item label="到期时间">
          <el-date-picker
            v-model="createForm.expiresAt"
            type="datetime"
            value-format="YYYY-MM-DD HH:mm:ss"
            placeholder="留空=永久（需权限）"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="原因" required>
          <el-input v-model="createForm.reason" type="textarea" :rows="3" />
        </el-form-item>
        <el-form-item label="证明材料">
          <input type="file" multiple @change="handleCreateFilesChange" />
          <p class="field-hint">可不传。单个不超过 20MB。一次建出多条规则时，每条各存一份。</p>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitCreate">
          创建
        </el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="editDialogVisible"
      title="修改白名单规则"
      width="520px"
      destroy-on-close
    >
      <el-form v-if="currentRule" label-width="110px">
        <el-form-item label="规则编号">{{ currentRule.ruleNo }}</el-form-item>
        <el-form-item label="匹配">
          {{ matchTypeLabel(currentRule.matchType) }} · {{ matchSummary(currentRule) }}
        </el-form-item>
        <el-form-item label="加白范围">{{ scopeSummary(currentRule) }}</el-form-item>
        <el-form-item label="到期时间">
          <el-date-picker
            v-model="editForm.expiresAt"
            type="datetime"
            value-format="YYYY-MM-DD HH:mm:ss"
            placeholder="留空=永久（需权限）"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="原因" required>
          <el-input v-model="editForm.reason" type="textarea" :rows="3" />
        </el-form-item>
        <el-form-item label="证明材料">
          <div class="attachment-section">
            <div
              v-for="item in editAttachments"
              :key="item.id"
              class="attach-row"
            >
              <el-button
                link
                type="primary"
                @click="handleDownloadAttachment(currentRule.id, item)"
              >
                {{ item.fileName }}
              </el-button>
              <el-button link type="danger" @click="handleDeleteAttachment(item)">
                删除
              </el-button>
            </div>
            <input type="file" @change="handleEditFileUpload" />
            <p class="field-hint">可不传。单个不超过 20MB。</p>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitEdit">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="attachDialogVisible" title="证明材料" width="480px">
      <div
        v-for="item in attachList"
        :key="item.id"
        class="attach-row"
      >
        <el-button
          link
          type="primary"
          @click="handleDownloadAttachment(attachRuleId, item)"
        >
          {{ item.fileName }}
        </el-button>
      </div>
      <p v-if="!attachList.length" class="field-hint">没有证明材料</p>
    </el-dialog>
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

.page-title {
  margin: 0;
  font-size: 20px;
  font-weight: 600;
}

.header-actions {
  display: flex;
  gap: 8px;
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

.pagination-bar {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}

.vuln-preview-list {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-height: 220px;
  overflow: auto;
}

.vuln-preview {
  width: 100%;
  padding: 8px 10px;
  border-radius: 6px;
  background: var(--el-fill-color-light);
  font-size: 13px;
  line-height: 1.5;
}

.vuln-preview-meta {
  margin-top: 4px;
  color: var(--el-text-color-secondary);
  font-size: 12px;
}

.attachment-section {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.attach-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.field-hint {
  margin: 6px 0 0;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
</style>
