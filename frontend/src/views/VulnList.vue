<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '@/api/http'
import {
  batchUpdateDisposition,
  deleteVulnerability,
  downloadVulnImportTemplate,
  fetchVulnerabilities,
  fetchVulnFields,
  fetchVulnTags,
  importVulnerabilities,
  launchBatchWorkOrders,
  previewBatchLaunchWorkOrders,
  recalculateVpt,
  updateVulnerabilityDisposition
} from '@/api/vuln'
import { fetchAppSubsystems, fetchAppSystems } from '@/api/asset'
import { addBaselineItemsBatch, fetchBaselines } from '@/api/baseline'
import { fetchToolInstances } from '@/api/discovery'
import { fetchRegulatoryOptions } from '@/api/regulatory'
import { downloadReport, exportVulnListReport } from '@/api/report'
import VulnEditDialog from '@/components/VulnEditDialog.vue'
import ExportFormatField from '@/components/ExportFormatField.vue'
import { SEVERITY_OPTIONS, severityLabel, severityTagType } from '@/utils/severity'
import { getTagStyle } from '@/utils/tagStyle'
import { hasPerm } from '@/stores/auth'

const PAGE_SIZE = 20
const COLUMN_PREF_KEY = 'vuln.list.columns'

const DISPOSITION_OPTIONS = [
  { value: 'PENDING', label: '未处置' },
  { value: 'OPEN', label: '未关闭' },
  { value: 'IN_PROGRESS', label: '处置中' },
  { value: 'FIXED', label: '已修复' },
  { value: 'CLOSED', label: '已关闭' },
  { value: 'FALSE_POSITIVE', label: '误报标记' },
  { value: 'ACCEPTED', label: '风险接受标记' }
]

const CORE_COLUMNS = [
  { key: 'id', label: '漏洞编号', kind: 'core', width: 210 },
  { key: 'title', label: '标题', kind: 'core', required: true, minWidth: 200, tooltip: true },
  { key: 'appSystemName', label: '应用系统', kind: 'core', minWidth: 140, tooltip: true },
  { key: 'appSubsystemName', label: '所属模块', kind: 'core', minWidth: 140, tooltip: true },
  { key: 'scanRepoUrl', label: '扫描地址', kind: 'core', minWidth: 220, tooltip: true },
  { key: 'scanRepoBranch', label: '分支', kind: 'core', width: 120, tooltip: true },
  { key: 'projectName', label: '所属项目', kind: 'core', minWidth: 140, tooltip: true },
  { key: 'severityLevel', label: '级别', kind: 'core', width: 100 },
  { key: 'vptLevel', label: '处置优先级', kind: 'core', width: 120 },
  { key: 'slaDueAt', label: '处置时限', kind: 'core', width: 140 },
  { key: 'dispositionStatus', label: '处置状态', kind: 'core', width: 220 },
  { key: 'vendorVulnId', label: '第三方编号', kind: 'core', minWidth: 140, tooltip: true },
  { key: 'updatedAt', label: '更新时间', kind: 'core', width: 170, tooltip: true }
]

const LEGACY_INSERT_KEYS = [
  'appSystemName',
  'appSubsystemName',
  'scanRepoUrl',
  'scanRepoBranch',
  'projectName'
]

const OP_LABELS = {
  contains: '包含',
  not_contains: '不包含',
  in: '属于',
  not_in: '不属于',
  gt: '大于',
  lt: '小于',
  eq: '等于',
  gte: '大于等于',
  lte: '小于等于'
}

const FALLBACK_FIELD_LABELS = {
  projectAssetId: '项目资产',
  stockExempt: '存量豁免',
  createdAt: '创建时间',
  title: '标题'
}

const route = useRoute()
const router = useRouter()

// ---------- 列表与筛选状态 ----------
const rows = ref([])
const total = ref(0)
const page = ref(0)
const loading = ref(false)
const keyword = ref('')
const conditions = ref([])
const activeConditionId = ref(null)
const fieldPickerVisible = ref(false)
const fieldSearchText = ref('')
const selectedIds = ref([])
const selectedRows = ref([])

// ---------- 下拉与筛选选项数据 ----------
const appSystems = ref([])
const appSubsystems = ref([])
const toolInstances = ref([])
const regulatorySources = ref([])
const vulnTags = ref([])

// ---------- 列配置与用户偏好 ----------
const catalogFields = ref([])
const hasSavedColumnPref = ref(false)
const savedColumnKeys = ref(undefined)
const columnDialogVisible = ref(false)
const columnSaving = ref(false)
const columnDraft = ref([])

// ---------- 各类弹窗状态 ----------
const editDialogVisible = ref(false)
const editingVulnId = ref(null)

const batchDialogVisible = ref(false)
const batchSaving = ref(false)
const batchTargetStatus = ref('IN_PROGRESS')

const baselineDialogVisible = ref(false)
const baselineSaving = ref(false)
const activeBaselines = ref([])
const selectedBaselineId = ref(undefined)
const baselinePlanFixAt = ref(undefined)
const baselinePlanNote = ref('')

const importDialogVisible = ref(false)
const importing = ref(false)
const importResult = ref(null)

const vptDialogVisible = ref(false)
const vptSaving = ref(false)
const vptScope = ref('SYSTEM')
const vptTarget = ref('')

const launchDialogVisible = ref(false)
const launchPreviewLoading = ref(false)
const launchSubmitting = ref(false)
const launchMode = ref('SELECTION')
const launchRemark = ref('')
const launchTitle = ref('')
const launchTitleEdited = ref(false)
const launchError = ref('')
const launchPreview = ref(null)

const reportDialogVisible = ref(false)
const reportSaving = ref(false)
const reportMode = ref('FILTER')
const reportTitle = ref('')
const reportFormats = ref(['xlsx'])

// ---------- 权限与计算属性 ----------
function can(perm) {
  return hasPerm(perm)
}

function canAny(...perms) {
  return perms.some((perm) => hasPerm(perm))
}

const actionColumnWidth = computed(() => {
  const canEdit = canAny('vuln.list.edit', 'vuln.list.create')
  const canDisposition = canAny('vuln.list.disposition', 'vuln.list.forceDisposition')
  if (can('vuln.list.delete') && canDisposition) return 360
  if (canDisposition) return 268
  if (canEdit) return 148
  return 100
})

const toolOptions = computed(() => {
  const map = new Map()
  for (const item of toolInstances.value) map.set(item.code, item.name || item.code)
  if (!map.has('excel-import')) map.set('excel-import', 'Excel 导入')
  if (!map.has('manual')) map.set('manual', '手工录入')
  return [...map.entries()].map(([code, name]) => ({ code, name }))
})

const subsystemFilterOptions = computed(() => {
  const systemConditions = conditions.value.filter(
    (cond) =>
      cond.field === 'appSystemId' &&
      cond.op === 'in' &&
      Array.isArray(cond.value) &&
      cond.value.length
  )
  let filtered = appSubsystems.value
  if (systemConditions.length) {
    const idSets = systemConditions.map((cond) => new Set(cond.value.map((id) => Number(id))))
    const commonIds = idSets.reduce((acc, set) => new Set([...acc].filter((id) => set.has(id))))
    filtered = filtered.filter((item) => commonIds.has(item.appSystemId))
  }
  return filtered.map((item) => ({ label: item.name, value: String(item.id) }))
})

const filterFields = computed(() => [
  {
    key: 'severity',
    label: '严重级别',
    type: 'enum',
    options: [
      { label: '高危及以上', value: 'HIGH_PLUS' },
      ...SEVERITY_OPTIONS
    ]
  },
  {
    key: 'vptLevel',
    label: '处置优先级',
    type: 'enum',
    options: [
      { label: 'P0', value: 'P0' },
      { label: 'P1', value: 'P1' },
      { label: 'P2', value: 'P2' },
      { label: 'P3', value: 'P3' },
      { label: '未计算', value: 'NONE' }
    ]
  },
  { key: 'dispositionStatus', label: '处置状态', type: 'enum', options: DISPOSITION_OPTIONS },
  {
    key: 'inBaseline',
    label: '安全基线',
    type: 'enum',
    options: [
      { label: '在基线中', value: 'true' },
      { label: '不在基线', value: 'false' }
    ]
  },
  {
    key: 'whitelisted',
    label: '白名单',
    type: 'enum',
    options: [
      { label: '已加白', value: 'true' },
      { label: '未加白', value: 'false' }
    ]
  },
  {
    key: 'regulatory',
    label: '监管漏洞',
    type: 'enum',
    options: [
      { label: '是监管漏洞', value: 'true' },
      { label: '非监管漏洞', value: 'false' }
    ]
  },
  {
    key: 'regulatorySource',
    label: '监管来源',
    type: 'enum',
    options: regulatorySources.value.map((item) => ({ label: item.label, value: item.value }))
  },
  {
    key: 'appSystemId',
    label: '应用系统',
    type: 'enum',
    options: appSystems.value.map((item) => ({ label: item.name, value: String(item.id) }))
  },
  { key: 'appSubsystemId', label: '系统模块', type: 'enum', options: subsystemFilterOptions.value },
  {
    key: 'toolInstanceId',
    label: '发现工具',
    type: 'enum',
    options: toolOptions.value.map((item) => ({ label: item.name, value: item.code }))
  },
  { key: 'updatedAt', label: '更新时间', type: 'time', options: [] },
  { key: 'cveId', label: 'CVE', type: 'string', options: [] },
  { key: 'vulnType', label: '漏洞类型', type: 'string', options: [] },
  { key: 'location', label: '发现位置', type: 'string', options: [] },
  {
    key: 'tagId',
    label: '标签',
    type: 'enum',
    options: vulnTags.value.map((item) => ({ label: item.name, value: String(item.id) }))
  }
])

const filteredPickerFields = computed(() => {
  const query = fieldSearchText.value.trim()
  return query
    ? filterFields.value.filter((item) => item.label.includes(query))
    : filterFields.value
})

const activeCondition = computed(() =>
  conditions.value.find((cond) => cond.id === activeConditionId.value) || null
)

const columnPool = computed(() => {
  const customCols = catalogFields.value
    .filter((field) => field.enabled !== false && field.listVisible)
    .map((field) => ({
      key: `ext.${field.fieldKey}`,
      label: field.label,
      kind: 'catalog',
      fieldKey: field.fieldKey,
      minWidth: 140,
      tooltip: true
    }))
  return [...CORE_COLUMNS, ...customCols]
})

function defaultColumnKeys(pool) {
  return [
    'id',
    'title',
    'appSystemName',
    'appSubsystemName',
    'scanRepoUrl',
    'scanRepoBranch',
    'projectName',
    'severityLevel',
    'vptLevel',
    'slaDueAt',
    'dispositionStatus',
    'vendorVulnId',
    ...pool.filter((col) => col.kind === 'catalog').map((col) => col.key),
    'updatedAt'
  ]
}

function resolveVisibleKeys(savedKeys, pool) {
  const poolSet = new Set(pool.map((col) => col.key))
  const keys = savedKeys === undefined
    ? defaultColumnKeys(pool)
    : savedKeys.filter((key) => poolSet.has(key))

  function ensureAfter(targetKey, afterKeys) {
    if (!keys.includes(targetKey) && poolSet.has(targetKey)) {
      const anchor = afterKeys.map((k) => keys.indexOf(k)).find((idx) => idx >= 0)
      keys.splice(anchor !== undefined ? anchor + 1 : keys.length, 0, targetKey)
    }
  }
  ensureAfter('title', ['id'])
  ensureAfter('vptLevel', ['severityLevel'])
  ensureAfter('slaDueAt', ['vptLevel'])
  return keys
}

const visibleColumns = computed(() => {
  const keys = resolveVisibleKeys(
    hasSavedColumnPref.value ? savedColumnKeys.value || [] : undefined,
    columnPool.value
  )
  return keys
    .map((key) => columnPool.value.find((col) => col.key === key))
    .filter(Boolean)
})

const vptPlaceholder = computed(() => {
  if (vptScope.value === 'SYSTEM') return '系统编码或数字主键'
  if (vptScope.value === 'TASK') return '任务编号 TSK- 或数字主键'
  return '漏洞编号 VUL- 或数字主键'
})

const launchEligibleRows = computed(() => {
  if (launchPreview.value?.eligibleItems?.length) return launchPreview.value.eligibleItems
  if (launchMode.value === 'SELECTION') {
    return selectedRows.value.map((row) => ({
      vulnId: row.id,
      title: row.title,
      severityLevel: row.severityLevel,
      vendorVulnId: row.vendorVulnId,
      location: row.location,
      dispositionStatus: row.dispositionStatus
    }))
  }
  return []
})

// ---------- 格式化与展示辅助 ----------
function formatDateTime(value) {
  if (value == null || value === '') return '—'
  const date = value instanceof Date ? value : new Date(value)
  if (Number.isNaN(date.getTime())) return String(value)
  const pad = (n) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

function dispositionLabel(status) {
  return DISPOSITION_OPTIONS.find((item) => item.value === status)?.label || status
}

function isWhitelistActive(row) {
  if (!row.whitelisted) return false
  if (row.whitelistExpiresAt) return new Date(row.whitelistExpiresAt).getTime() > Date.now()
  return true
}

function whitelistRemainingDays(dateStr) {
  const target = new Date(dateStr)
  const now = new Date()
  const todayUtc = Date.UTC(now.getFullYear(), now.getMonth(), now.getDate())
  const targetUtc = Date.UTC(target.getFullYear(), target.getMonth(), target.getDate())
  return Math.round((targetUtc - todayUtc) / 86400000)
}

function whitelistLabel(row) {
  if (!row.whitelistExpiresAt) return '已加白'
  const days = whitelistRemainingDays(row.whitelistExpiresAt)
  return days <= 0 ? '白名单今天到期' : `已加白 · 剩余 ${days} 天`
}

// 处置状态列的附属徽标（误报 / 风险接受 / 基线 / 白名单 / 监管）
function rowBadges(row) {
  const badges = []
  if (row.falsePositiveMark) badges.push({ key: 'fp', label: '误报', type: 'warning' })
  if (row.riskAcceptedMark) badges.push({ key: 'ra', label: '接受', type: 'warning', effect: 'plain' })
  if (row.inBaseline) badges.push({ key: 'bl', label: '基线', type: 'success', effect: 'plain' })
  if (isWhitelistActive(row)) {
    badges.push({
      key: 'wl',
      label: whitelistLabel(row),
      type: row.whitelistExpiresAt ? 'warning' : 'info',
      effect: 'plain'
    })
  }
  if (row.regulatory) {
    const source = regulatorySources.value.find((item) => item.value === row.regulatorySource)
    badges.push({
      key: 'rg',
      label: (source ? `监管 · ${source.label}` : '监管').trim(),
      type: 'danger',
      effect: 'plain'
    })
  }
  return badges
}

function isSlaOverdue(row) {
  if (
    row.slaOnHold ||
    !row.slaDueAt ||
    ['CLOSED', 'FALSE_POSITIVE', 'ACCEPTED'].includes(row.dispositionStatus)
  ) {
    return false
  }
  const now = new Date()
  const today = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`
  return row.slaDueAt < today
}

function customFieldText(row, fieldKey) {
  const value = row.customFields?.[fieldKey]
  if (value == null || value === '') return '-'
  if (typeof value === 'string') return value
  try {
    return JSON.stringify(value)
  } catch {
    return String(value)
  }
}

function plainFieldText(row, key) {
  const value = row[key]
  return value == null || value === '' ? '-' : String(value)
}

// ---------- 组合筛选条逻辑 ----------
function getFieldDef(fieldKey) {
  return (
    filterFields.value.find((item) => item.key === fieldKey) || {
      key: fieldKey,
      label: FALLBACK_FIELD_LABELS[fieldKey] || fieldKey,
      type: 'string',
      options: []
    }
  )
}

function baseOpsForType(type) {
  if (type === 'enum') return [{ value: 'in', label: '属于' }, { value: 'not_in', label: '不属于' }]
  if (type === 'time') return [{ value: 'gt', label: '大于' }, { value: 'lt', label: '小于' }]
  return [{ value: 'contains', label: '包含' }, { value: 'not_contains', label: '不包含' }]
}

function opsForCondition(cond) {
  const ops = baseOpsForType(getFieldDef(cond.field).type)
  if (cond.op && !ops.some((op) => op.value === cond.op)) {
    ops.push({ value: cond.op, label: OP_LABELS[cond.op] || cond.op })
  }
  return ops
}

function fieldTypeLabel(type) {
  if (type === 'enum') return '下拉选项'
  if (type === 'time') return '日期'
  return '文本'
}

function makeConditionId() {
  return typeof crypto !== 'undefined' && crypto.randomUUID
    ? crypto.randomUUID()
    : `${Date.now()}-${Math.random().toString(36).slice(2)}`
}

function isConditionFilled(cond) {
  return Array.isArray(cond.value) ? cond.value.length > 0 : String(cond.value ?? '').trim() !== ''
}

function conditionValueText(cond) {
  if (!isConditionFilled(cond)) return '未填写'
  const field = getFieldDef(cond.field)
  if (field.type === 'enum') {
    const values = Array.isArray(cond.value) ? cond.value : [cond.value]
    return values
      .map((val) => field.options.find((opt) => opt.value === val)?.label || val)
      .join('、')
  }
  return Array.isArray(cond.value) ? cond.value[0] || '' : cond.value
}

function conditionChipText(cond) {
  const field = getFieldDef(cond.field)
  const opLabel = opsForCondition(cond).find((op) => op.value === cond.op)?.label || cond.op
  return `${field.label} ${opLabel} ${conditionValueText(cond)}`
}

function hasConditionForField(fieldKey) {
  return conditions.value.some((cond) => cond.field === fieldKey)
}

function setFieldEnabled(fieldKey, enabled) {
  const field = getFieldDef(fieldKey)
  const existing = conditions.value.find((cond) => cond.field === fieldKey)
  if (enabled) {
    fieldPickerVisible.value = false
    if (existing) {
      activeConditionId.value = existing.id
      return
    }
    const cond = {
      id: makeConditionId(),
      field: fieldKey,
      op: baseOpsForType(field.type)[0].value,
      value: field.type === 'enum' ? [] : ''
    }
    conditions.value = [...conditions.value, cond]
    activeConditionId.value = cond.id
  } else {
    if (existing?.id === activeConditionId.value) activeConditionId.value = null
    conditions.value = conditions.value.filter((cond) => cond.field !== fieldKey)
  }
}

function toggleConditionEditor(condId) {
  activeConditionId.value = activeConditionId.value === condId ? null : condId
}

function updateConditionField(condId, patch) {
  conditions.value = conditions.value.map((cond) =>
    cond.id === condId ? { ...cond, ...patch } : cond
  )
}

function removeConditionById(condId) {
  if (activeConditionId.value === condId) activeConditionId.value = null
  conditions.value = conditions.value.filter((cond) => cond.id !== condId)
}

function normalizedConditions() {
  return conditions.value
    .filter((cond) => isConditionFilled(cond))
    .map(({ field, op, value }) => ({ field, op, value }))
}

// ---------- 列偏好存取 ----------
async function loadColumnSettings() {
  try {
    catalogFields.value = (await fetchVulnFields()) || []
  } catch {
    catalogFields.value = []
  }
  try {
    const pref = await http.get(`/me/prefs/${encodeURIComponent(COLUMN_PREF_KEY)}`)
    const keys = pref?.value?.keys
    const layoutVersion = Number(pref?.value?.layoutVersion ?? 0)
    if (Array.isArray(keys)) {
      hasSavedColumnPref.value = true
      const stringKeys = keys.filter((key) => typeof key === 'string')
      if (!Number.isFinite(layoutVersion) || layoutVersion < 1) {
        const migrated = migrateLegacyColumnKeys(stringKeys)
        savedColumnKeys.value = migrated
        try {
          await saveColumnPref(migrated)
        } catch {
          savedColumnKeys.value = migrated
        }
      } else {
        savedColumnKeys.value = stringKeys
      }
    } else {
      hasSavedColumnPref.value = false
      savedColumnKeys.value = undefined
    }
  } catch {
    hasSavedColumnPref.value = false
    savedColumnKeys.value = undefined
  }
}

function migrateLegacyColumnKeys(keys) {
  const missing = LEGACY_INSERT_KEYS.filter((key) => !keys.includes(key))
  if (!missing.length) return keys
  const result = [...keys]
  const titleIdx = result.indexOf('title')
  const idIdx = result.indexOf('id')
  const insertAt = titleIdx >= 0 ? titleIdx + 1 : idIdx >= 0 ? idIdx + 1 : 0
  result.splice(insertAt, 0, ...missing)
  return result
}

async function saveColumnPref(keys) {
  const result = await http.put(
    `/me/prefs/${encodeURIComponent(COLUMN_PREF_KEY)}`,
    { keys, layoutVersion: 1 }
  )
  const returnedKeys = result?.value?.keys
  hasSavedColumnPref.value = true
  savedColumnKeys.value = Array.isArray(returnedKeys)
    ? returnedKeys.filter((key) => typeof key === 'string')
    : keys
}

function openColumnDialog() {
  const pool = columnPool.value
  const currentKeys = visibleColumns.value.map((col) => col.key)
  const draft = []
  for (const key of currentKeys) {
    const col = pool.find((item) => item.key === key)
    if (col) draft.push({ key, label: col.label, required: !!col.required, visible: true })
  }
  for (const col of pool) {
    if (!draft.some((item) => item.key === col.key)) {
      draft.push({ key: col.key, label: col.label, required: !!col.required, visible: false })
    }
  }
  columnDraft.value = draft
  columnDialogVisible.value = true
}

// 简化: 用「上移 / 下移」按钮替代拖拽排序，交互稳定且支持键盘操作
function moveColumnDraft(index, offset) {
  const target = index + offset
  if (target < 0 || target >= columnDraft.value.length) return
  const next = [...columnDraft.value]
  const [item] = next.splice(index, 1)
  next.splice(target, 0, item)
  columnDraft.value = next
}

async function saveColumnDraft() {
  columnSaving.value = true
  try {
    const keys = columnDraft.value
      .filter((col) => col.visible || col.required)
      .map((col) => col.key)
    if (!keys.includes('title')) keys.unshift('title')
    await saveColumnPref(keys)
    columnDialogVisible.value = false
    ElMessage.success('列设置已保存')
  } catch (err) {
    ElMessage.error(err.message || '保存列设置失败')
  } finally {
    columnSaving.value = false
  }
}

async function resetColumnPref() {
  columnSaving.value = true
  try {
    await http.delete(`/me/prefs/${encodeURIComponent(COLUMN_PREF_KEY)}`)
    hasSavedColumnPref.value = false
    savedColumnKeys.value = undefined
    columnDialogVisible.value = false
    ElMessage.success('已恢复默认列')
  } catch (err) {
    ElMessage.error(err.message || '恢复默认列失败')
  } finally {
    columnSaving.value = false
  }
}

// ---------- 列表查询与路由参数 ----------
async function loadList() {
  loading.value = true
  try {
    const result = await fetchVulnerabilities({
      page: page.value,
      size: PAGE_SIZE,
      keyword: keyword.value || undefined,
      conditions: JSON.stringify(normalizedConditions())
    })
    rows.value = result?.content || []
    total.value = result?.totalElements || 0
  } catch (err) {
    ElMessage.error(err.message || '加载漏洞列表失败')
  } finally {
    loading.value = false
  }
}

async function loadFilterOptions() {
  const [systemsRes, subsystemsRes, toolsRes, regOptionsRes, tagsRes] = await Promise.all([
    fetchAppSystems().catch(() => []),
    fetchAppSubsystems().catch(() => []),
    fetchToolInstances().catch(() => []),
    fetchRegulatoryOptions().catch(() => ({ sourceTypes: [] })),
    fetchVulnTags(false).catch(() => [])
  ])
  appSystems.value = systemsRes || []
  appSubsystems.value = subsystemsRes || []
  toolInstances.value = toolsRes || []
  regulatorySources.value = regOptionsRes?.sourceTypes || []
  vulnTags.value = tagsRes || []
}

function searchList() {
  page.value = 0
  loadList()
}

function resetListFilters() {
  keyword.value = ''
  conditions.value = []
  activeConditionId.value = null
  fieldSearchText.value = ''
  if (Object.keys(route.query).length) {
    router.replace({ path: route.path })
    return
  }
  searchList()
}

function handlePageChange(currentPage) {
  page.value = currentPage - 1
  loadList()
}

function handleSelectionChange(selection) {
  selectedRows.value = selection
  selectedIds.value = selection.map((row) => row.id)
}

function applyRouteQuery() {
  const query = route.query
  const nextConditions = []
  const pushCond = (field, op, value) => {
    nextConditions.push({ id: makeConditionId(), field, op, value })
  }
  keyword.value = typeof query.keyword === 'string' ? query.keyword : ''
  if (typeof query.severity === 'string' && query.severity) pushCond('severity', 'in', [query.severity])
  if (typeof query.dispositionStatus === 'string' && query.dispositionStatus) {
    pushCond('dispositionStatus', 'in', [query.dispositionStatus])
  }
  if (typeof query.appSystemId === 'string' && query.appSystemId) pushCond('appSystemId', 'in', [query.appSystemId])
  if (typeof query.projectAssetId === 'string' && query.projectAssetId) {
    pushCond('projectAssetId', 'in', [query.projectAssetId])
  }
  if (query.regulatory === 'true' || query.regulatory === 'false') {
    pushCond('regulatory', 'in', [String(query.regulatory)])
  }
  if (query.stockExempt === '1') pushCond('stockExempt', 'eq', '1')
  if (typeof query.createdFrom === 'string' && query.createdFrom) pushCond('createdAt', 'gte', query.createdFrom)
  if (typeof query.createdTo === 'string' && query.createdTo) pushCond('createdAt', 'lte', query.createdTo)
  if (typeof query.title === 'string' && query.title) pushCond('title', 'eq', query.title)
  conditions.value = nextConditions
}

// ---------- 行操作与编辑抽屉 ----------
function openDetail(row) {
  router.push(`/vulnerabilities/${row.id}`)
}

function openEditDialog(row) {
  editingVulnId.value = row.id
  editDialogVisible.value = true
}

async function changeRowDisposition(row, targetStatus, forceClose = false) {
  try {
    await ElMessageBox.confirm(
      `确认将「${row.title}」更新为 ${dispositionLabel(targetStatus)}？`,
      '处置确认'
    )
  } catch {
    return
  }
  try {
    await updateVulnerabilityDisposition(
      row.id,
      forceClose ? { dispositionStatus: targetStatus, forceClose: true } : targetStatus
    )
    ElMessage.success('已更新')
    loadList()
  } catch (err) {
    ElMessage.error(err.message || '处置失败')
  }
}

async function handleDeleteRow(row) {
  try {
    await ElMessageBox.confirm(
      `确认删除漏洞「${row.title}」？删除后列表不可见（逻辑删除）。若存在活跃工单须先结束工单。`,
      '删除确认',
      { type: 'warning' }
    )
  } catch {
    return
  }
  try {
    await deleteVulnerability(row.id)
    ElMessage.success('已删除')
    loadList()
  } catch (err) {
    ElMessage.error(err.message || '删除失败')
  }
}

// ---------- 顶部操作菜单 ----------
function handleActionCommand(command) {
  if (command === 'entry') router.push('/vulnerabilities/entry')
  else if (command === 'import') openImportDialog()
  else if (command === 'launch') openLaunchDialog()
  else if (command === 'batch') openBatchDialog()
  else if (command === 'baseline') openBaselineDialog()
  else if (command === 'report') openReportDialog()
  else if (command === 'vpt') vptDialogVisible.value = true
}

// ---------- 批量发起处置工单 ----------
function openLaunchDialog() {
  launchPreview.value = null
  launchError.value = ''
  launchRemark.value = ''
  launchTitle.value = ''
  launchTitleEdited.value = false
  launchMode.value = selectedIds.value.length ? 'SELECTION' : 'FILTER'
  launchDialogVisible.value = true
}

function singleSelectedSubsystemId() {
  const subsystemConds = conditions.value.filter(
    (cond) =>
      cond.field === 'appSubsystemId' &&
      cond.op === 'in' &&
      Array.isArray(cond.value) &&
      cond.value.length
  )
  if (!subsystemConds.length) return undefined
  const common = subsystemConds
    .map((cond) => new Set(cond.value))
    .reduce((acc, set) => new Set([...acc].filter((id) => set.has(id))))
  const ids = [...common]
  return ids.length === 1 ? Number(ids[0]) : undefined
}

function buildLaunchFilter() {
  const list = normalizedConditions()
  if (!list.some((cond) => cond.field === 'dispositionStatus')) {
    list.push({ field: 'dispositionStatus', op: 'in', value: ['PENDING'] })
  }
  return {
    keyword: keyword.value || undefined,
    conditions: list,
    appSubsystemId: singleSelectedSubsystemId()
  }
}

function buildLaunchPayload() {
  const title = launchTitle.value.trim() || undefined
  const remark = launchRemark.value || undefined
  if (launchMode.value === 'SELECTION') {
    return { mode: 'SELECTION', ids: selectedIds.value, remark, title }
  }
  return { mode: 'FILTER', filter: buildLaunchFilter(), remark, title }
}

function validateLaunchScope() {
  if (launchMode.value === 'SELECTION' && !selectedIds.value.length) {
    launchError.value = '请先勾选漏洞'
    launchPreview.value = null
    return false
  }
  if (launchMode.value === 'FILTER' && singleSelectedSubsystemId() == null) {
    launchError.value = '请只选择一个系统模块'
    launchPreview.value = null
    return false
  }
  return true
}

async function previewLaunch() {
  if (!validateLaunchScope()) return
  launchPreviewLoading.value = true
  launchPreview.value = null
  launchError.value = ''
  try {
    const result = await previewBatchLaunchWorkOrders(buildLaunchPayload())
    launchPreview.value = result
    if (!launchTitleEdited.value || !launchTitle.value.trim()) {
      launchTitle.value = result.suggestedTitle || launchTitle.value
    }
    if (!result.eligibleCount) {
      launchError.value = '没有可发起的漏洞，请查看下方跳过原因。'
    }
  } catch (err) {
    launchError.value = err.message || '无法发起处置工单'
    launchPreview.value = null
  } finally {
    launchPreviewLoading.value = false
  }
}

async function submitLaunch() {
  if (!validateLaunchScope()) return
  if (!launchTitle.value.trim()) {
    launchError.value = '请填写工单名称。'
    return
  }
  launchSubmitting.value = true
  launchError.value = ''
  try {
    const result = await launchBatchWorkOrders(buildLaunchPayload())
    ElMessage.success(
      result.ticketNo
        ? `已发起处置工单 ${result.ticketNo}：成功 ${result.successCount} 条` +
            (result.assigneeName ? `，当前处理人 ${result.assigneeName}` : '')
        : `已发起：成功 ${result.successCount} 条`
    )
    launchDialogVisible.value = false
    loadList()
    if (result.workOrderId) router.push(`/work-orders/${result.workOrderId}`)
  } catch (err) {
    launchError.value = err.message || '发起失败'
  } finally {
    launchSubmitting.value = false
  }
}

watch([launchDialogVisible, launchMode], ([visible]) => {
  if (visible) previewLaunch()
})

// ---------- 批量处置 / 加入基线 ----------
function openBatchDialog() {
  batchDialogVisible.value = true
}

async function submitBatchDisposition() {
  batchSaving.value = true
  try {
    const result = await batchUpdateDisposition(selectedIds.value, batchTargetStatus.value)
    ElMessage.success(`已更新 ${result.updated} 条`)
    batchDialogVisible.value = false
    loadList()
  } catch (err) {
    ElMessage.error(err.message || '批量处置失败')
  } finally {
    batchSaving.value = false
  }
}

async function openBaselineDialog() {
  if (!selectedIds.value.length) {
    ElMessage.warning('请先勾选漏洞')
    return
  }
  selectedBaselineId.value = undefined
  baselinePlanFixAt.value = undefined
  baselinePlanNote.value = ''
  try {
    const result = await fetchBaselines({ status: 'ACTIVE', size: 100 })
    activeBaselines.value = result?.content || []
    if (!activeBaselines.value.length) {
      ElMessage.warning('暂无生效中基线')
      return
    }
    baselineDialogVisible.value = true
  } catch (err) {
    ElMessage.error(err.message || '加载基线失败')
  }
}

async function submitAddToBaseline() {
  if (!selectedBaselineId.value) {
    ElMessage.warning('请选择基线')
    return
  }
  baselineSaving.value = true
  try {
    const result = await addBaselineItemsBatch(selectedBaselineId.value, {
      vulnerabilityIds: selectedIds.value,
      planFixAt: baselinePlanFixAt.value || undefined,
      planNote: baselinePlanNote.value || undefined
    })
    ElMessage.success(`已加入 ${result.added} 条，跳过 ${result.skipped} 条`)
    baselineDialogVisible.value = false
    loadList()
  } catch (err) {
    ElMessage.error(err.message || '加入基线失败')
  } finally {
    baselineSaving.value = false
  }
}

// ---------- Excel 导入与 VPT 计算 ----------
function openImportDialog() {
  importResult.value = null
  importDialogVisible.value = true
}

async function handleDownloadTemplate() {
  try {
    await downloadVulnImportTemplate()
    ElMessage.success('模板已下载')
  } catch (err) {
    ElMessage.error(err.message || '模板下载失败')
  }
}

async function handleImportFile(uploadFile) {
  const file = uploadFile?.raw
  if (!file) return
  importing.value = true
  importResult.value = null
  try {
    const result = await importVulnerabilities(file)
    importResult.value = result
    if (result.success > 0) {
      ElMessage.success(`成功导入 ${result.success} 条`)
      loadList()
    } else if (result.failed === 0 && result.skipped > 0) {
      ElMessage.info(`全部跳过（已存在）${result.skipped} 条`)
    } else {
      ElMessage.warning('导入完成，请查看失败明细')
    }
  } catch (err) {
    ElMessage.error(err.message || '导入失败')
  } finally {
    importing.value = false
  }
}

async function submitVptRecalculate() {
  const target = vptTarget.value.trim()
  const payload = { scope: vptScope.value }
  if (vptScope.value !== 'ALL') {
    if (!target) {
      ElMessage.warning('请填写编号')
      return
    }
    if (/^\d+$/.test(target)) payload.id = Number(target)
    else payload.code = target
  }
  vptSaving.value = true
  try {
    const result = await recalculateVpt(payload)
    ElMessage.success(`已提交计算 #${result.runId}，完成后刷新列表`)
    vptDialogVisible.value = false
  } catch (err) {
    ElMessage.error(err.message || '提交计算失败')
  } finally {
    vptSaving.value = false
  }
}

// ---------- 生成漏洞报告 ----------
function openReportDialog() {
  reportMode.value = selectedIds.value.length ? 'SELECTION' : 'FILTER'
  reportTitle.value = ''
  reportFormats.value = ['xlsx']
  reportDialogVisible.value = true
}

async function submitReportExport() {
  if (reportMode.value === 'SELECTION' && !selectedIds.value.length) {
    ElMessage.warning('请先勾选漏洞')
    return
  }
  if (!reportFormats.value.length) {
    ElMessage.warning('请至少选择一种导出格式')
    return
  }
  reportSaving.value = true
  try {
    const result = await exportVulnListReport({
      mode: reportMode.value,
      ids: reportMode.value === 'SELECTION' ? selectedIds.value : undefined,
      title: reportTitle.value.trim() || undefined,
      formats: reportFormats.value,
      filters: { keyword: keyword.value || undefined, conditions: normalizedConditions() }
    })
    reportDialogVisible.value = false
    ElMessage.success(`已生成 ${result.itemCount} 条`)
    await downloadReport(result.id, result.downloadName)
  } catch (err) {
    ElMessage.error(err.message || '生成报告失败')
  } finally {
    reportSaving.value = false
  }
}

function yesNoText(value) {
  if (value === true) return '是'
  if (value === false) return '否'
  return '-'
}

onMounted(async () => {
  applyRouteQuery()
  page.value = 0
  await Promise.all([loadFilterOptions(), loadColumnSettings()])
  await loadList()
})

watch(
  () => route.query,
  () => {
    applyRouteQuery()
    page.value = 0
    loadList()
  }
)
</script>

<template>
  <div class="page">
    <div class="page-header">
      <h1 class="page-title">漏洞列表</h1>
      <div class="header-actions">
        <el-dropdown trigger="click" @command="handleActionCommand">
          <el-button type="primary">
            操作<el-icon class="el-icon--right"><ArrowDown /></el-icon>
          </el-button>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item v-if="can('vuln.list.create')" command="entry">
                录入漏洞
              </el-dropdown-item>
              <el-dropdown-item v-if="canAny('vuln.list.import', 'vuln.list.create')" command="import">
                Excel 导入
              </el-dropdown-item>
              <el-dropdown-item
                v-if="canAny('vuln.list.launch', 'vuln.list.batch', 'vuln.list.create')"
                command="launch"
              >
                批量发起处置
              </el-dropdown-item>
              <el-dropdown-item v-if="can('vuln.list.batch')" command="batch" :disabled="!selectedIds.length">
                批量处置
              </el-dropdown-item>
              <el-dropdown-item
                v-if="canAny('vuln.list.baseline', 'vuln.baseline.manage')"
                command="baseline"
                :disabled="!selectedIds.length"
              >
                加入基线
              </el-dropdown-item>
              <el-dropdown-item v-if="canAny('vuln.list.export', 'vuln.report')" command="report">
                生成报告
              </el-dropdown-item>
              <el-dropdown-item v-if="can('vuln.list')" command="vpt">
                计算优先级
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
    </div>

    <div class="page-card filter-card">
      <div class="filter-main">
        <el-input
          v-model="keyword"
          clearable
          class="filter-keyword"
          placeholder="标题 / 漏洞编号 / 第三方编号 / CVE"
          @keyup.enter="searchList"
        />
        <el-tag
          v-for="cond in conditions"
          :key="cond.id"
          class="condition-chip"
          :effect="cond.id === activeConditionId ? 'dark' : 'plain'"
          closable
          @click="toggleConditionEditor(cond.id)"
          @close.stop="removeConditionById(cond.id)"
        >
          {{ conditionChipText(cond) }}
        </el-tag>

        <el-popover v-model:visible="fieldPickerVisible" placement="bottom-start" width="320" trigger="click">
          <template #reference>
            <el-button :disabled="!filterFields.length">筛选</el-button>
          </template>
          <el-input v-model="fieldSearchText" clearable placeholder="请输入搜索的内容" />
          <div class="field-picker">
            <div v-for="field in filteredPickerFields" :key="field.key" class="field-picker-row">
              <el-checkbox
                :model-value="hasConditionForField(field.key)"
                @change="(checked) => setFieldEnabled(field.key, checked)"
              >
                {{ field.label }}
              </el-checkbox>
              <span class="field-picker-type">{{ fieldTypeLabel(field.type) }}</span>
            </div>
            <p v-if="!filteredPickerFields.length" class="field-picker-empty">没有匹配的字段</p>
          </div>
        </el-popover>

        <el-button type="primary" @click="searchList">查询</el-button>
        <el-button @click="resetListFilters">重置</el-button>
      </div>

      <div v-if="activeCondition" class="condition-editor">
        <span class="condition-label">{{ getFieldDef(activeCondition.field).label }}</span>
        <el-select
          :model-value="activeCondition.op"
          class="condition-op"
          @update:model-value="(val) => updateConditionField(activeCondition.id, { op: String(val) })"
        >
          <el-option
            v-for="op in opsForCondition(activeCondition)"
            :key="op.value"
            :label="op.label"
            :value="op.value"
          />
        </el-select>

        <el-select
          v-if="getFieldDef(activeCondition.field).type === 'enum'"
          :model-value="Array.isArray(activeCondition.value) ? activeCondition.value : []"
          multiple
          collapse-tags
          collapse-tags-tooltip
          filterable
          clearable
          placeholder="请选择"
          class="condition-value"
          @update:model-value="(val) => updateConditionField(activeCondition.id, { value: val })"
        >
          <el-option
            v-for="opt in getFieldDef(activeCondition.field).options"
            :key="opt.value"
            :label="opt.label"
            :value="opt.value"
          />
        </el-select>
        <el-date-picker
          v-else-if="getFieldDef(activeCondition.field).type === 'time'"
          :model-value="Array.isArray(activeCondition.value) ? activeCondition.value[0] || '' : activeCondition.value || ''"
          type="date"
          value-format="YYYY-MM-DD"
          placeholder="选择日期"
          class="condition-value"
          @update:model-value="(val) => updateConditionField(activeCondition.id, { value: val || '' })"
        />
        <el-input
          v-else
          :model-value="Array.isArray(activeCondition.value) ? activeCondition.value[0] || '' : activeCondition.value || ''"
          clearable
          placeholder="请输入"
          class="condition-value"
          @update:model-value="(val) => updateConditionField(activeCondition.id, { value: String(val ?? '') })"
          @keyup.enter="activeConditionId = null; searchList()"
        />

        <el-button link type="danger" @click="removeConditionById(activeCondition.id)">移除</el-button>
        <el-button link @click="activeConditionId = null">收起</el-button>
      </div>
    </div>

    <div class="page-card">
      <div v-if="selectedIds.length" class="selection-bar">已选 {{ selectedIds.length }} 条</div>

      <el-table
        v-loading="loading"
        :data="rows"
        stripe
        style="width: 100%"
        @selection-change="handleSelectionChange"
      >
        <el-table-column type="selection" width="48" />
        <el-table-column
          v-for="col in visibleColumns"
          :key="col.key"
          :label="col.label"
          :width="col.width"
          :min-width="col.minWidth"
          :show-overflow-tooltip="!!col.tooltip"
        >
          <template #default="{ row }">
            <el-tag
              v-if="col.key === 'severityLevel'"
              :type="severityTagType(row.severityLevel)"
              size="small"
            >
              {{ severityLabel(row.severityLevel) }}
            </el-tag>

            <template v-else-if="col.key === 'vptLevel'">
              <span v-if="row.vptLevel">{{ row.vptLevel }} {{ row.vptScore ?? '' }}</span>
              <span v-else>-</span>
            </template>

            <template v-else-if="col.key === 'slaDueAt'">
              <el-tag v-if="row.slaOnHold" type="warning" size="small">挂起</el-tag>
              <template v-else-if="row.slaDueOriginal && row.slaDueOriginal !== row.slaDueAt">
                <span>{{ row.slaDueOriginal }}</span>
                <el-tag type="warning" size="small" style="margin-left: 4px">
                  顺延至 {{ row.slaDueAt }}
                </el-tag>
              </template>
              <el-tag v-else-if="isSlaOverdue(row)" type="danger" size="small">
                {{ row.slaDueAt }}
              </el-tag>
              <span v-else>{{ row.slaDueAt || '-' }}</span>
            </template>

            <div v-else-if="col.key === 'dispositionStatus'" class="status-cell">
              <el-tag size="small" effect="plain">{{ dispositionLabel(row.dispositionStatus) }}</el-tag>
              <template v-if="rowBadges(row).length">
                <el-tag
                  :key="rowBadges(row)[0].key"
                  size="small"
                  :type="rowBadges(row)[0].type"
                  :effect="rowBadges(row)[0].effect || 'dark'"
                >
                  {{ rowBadges(row)[0].label }}
                </el-tag>
                <el-tooltip v-if="rowBadges(row).length > 1" placement="top" :show-after="80">
                  <template #content>
                    <div class="badge-tip">
                      <el-tag
                        v-for="badge in rowBadges(row).slice(1)"
                        :key="badge.key"
                        size="small"
                        :type="badge.type"
                        :effect="badge.effect || 'dark'"
                      >
                        {{ badge.label }}
                      </el-tag>
                    </div>
                  </template>
                  <el-tag size="small" type="warning" effect="plain" class="more-tag">...</el-tag>
                </el-tooltip>
              </template>
              <el-tag
                v-for="tag in (row.tags || []).slice(0, 2)"
                :key="tag.id"
                size="small"
                effect="plain"
                :style="getTagStyle(tag.color)"
              >
                {{ tag.name }}
              </el-tag>
              <el-tooltip v-if="(row.tags || []).length > 2" placement="top">
                <template #content>
                  <div class="badge-tip">
                    <span v-for="tag in row.tags.slice(2)" :key="tag.id">{{ tag.name }}</span>
                  </div>
                </template>
                <el-tag size="small" effect="plain" class="more-tag">...</el-tag>
              </el-tooltip>
            </div>

            <template v-else-if="col.key === 'updatedAt'">{{ formatDateTime(row.updatedAt) }}</template>
            <template v-else-if="col.kind === 'catalog'">{{ customFieldText(row, col.fieldKey || '') }}</template>
            <template v-else-if="col.key === 'id'">{{ row.vulnNo || row.id }}</template>
            <template v-else-if="col.key === 'vendorVulnId'">{{ row.vendorVulnId || '-' }}</template>
            <template v-else>{{ plainFieldText(row, col.key) }}</template>
          </template>
        </el-table-column>

        <el-table-column :width="actionColumnWidth" fixed="right">
          <template #header>
            <div class="ops-header">
              <span>操作</span>
              <el-tooltip content="列设置" placement="top">
                <el-button class="col-gear" text circle @click.stop="openColumnDialog">
                  <el-icon :size="14"><Setting /></el-icon>
                </el-button>
              </el-tooltip>
            </div>
          </template>
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button v-if="canAny('vuln.list.edit', 'vuln.list.create')" link type="primary" @click="openEditDialog(row)">
              修改
            </el-button>
            <el-button
              v-if="can('vuln.list.disposition') && row.dispositionStatus === 'PENDING'"
              link
              type="primary"
              @click="changeRowDisposition(row, 'IN_PROGRESS')"
            >
              发起整改
            </el-button>
            <el-button
              v-if="can('vuln.list.disposition') && row.dispositionStatus === 'IN_PROGRESS'"
              link
              type="success"
              @click="changeRowDisposition(row, 'FIXED')"
            >
              标记已修
            </el-button>
            <el-button
              v-if="canAny('vuln.list.disposition', 'vuln.list.forceDisposition') && !['CLOSED', 'FALSE_POSITIVE', 'ACCEPTED'].includes(row.dispositionStatus)"
              link
              type="danger"
              @click="changeRowDisposition(row, 'CLOSED', can('vuln.list.forceDisposition'))"
            >
              关闭
            </el-button>
            <el-button v-if="can('vuln.list.delete')" link type="danger" @click="handleDeleteRow(row)">
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-bar">
        <el-pagination
          background
          layout="total, prev, pager, next, jumper"
          :total="total"
          :page-size="PAGE_SIZE"
          :pager-count="7"
          :current-page="page + 1"
          @current-change="handlePageChange"
        />
      </div>
    </div>

    <!-- 批量发起处置工单 -->
    <el-dialog
      v-model="launchDialogVisible"
      title="批量发起处置工单"
      width="780px"
      destroy-on-close
    >
      <el-form v-loading="launchPreviewLoading" label-width="120px">
        <el-alert v-if="launchError" type="error" :closable="false" show-icon :title="launchError" class="dialog-alert" />
        <el-form-item label="发起范围">
          <el-radio-group v-model="launchMode">
            <el-radio value="SELECTION">对已选 {{ selectedIds.length }} 条</el-radio>
            <el-radio value="FILTER">对当前筛选结果</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-alert
          v-if="launchMode === 'FILTER'"
          type="info"
          :closable="false"
          show-icon
          title="须先选系统模块；仅未处置，最多 500 条"
          class="dialog-alert"
        />
        <el-form-item label="工单名称" required>
          <el-input
            v-model="launchTitle"
            maxlength="120"
            show-word-limit
            placeholder="例如：转账系统模块 · SCA 处置"
            @input="launchTitleEdited = true"
          />
        </el-form-item>
        <el-form-item label="系统属性">
          <el-descriptions v-if="launchPreview" :column="2" border size="small" style="width: 100%">
            <el-descriptions-item label="应用系统">
              {{ launchPreview.appSystemName || '-' }}
              <span v-if="launchPreview.appSystemCode" class="muted">（{{ launchPreview.appSystemCode }}）</span>
            </el-descriptions-item>
            <el-descriptions-item label="系统模块">
              {{ launchPreview.appSubsystemName || '-' }}
              <span v-if="launchPreview.appSubsystemCode" class="muted">（{{ launchPreview.appSubsystemCode }}）</span>
            </el-descriptions-item>
            <el-descriptions-item label="开发部门">{{ launchPreview.devDeptName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="业主部门">{{ launchPreview.bizDeptName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="系统负责人">{{ launchPreview.systemOwnerName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="模块负责人">{{ launchPreview.subsystemOwnerName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="等保级别">{{ launchPreview.certLevel || '-' }}</el-descriptions-item>
            <el-descriptions-item label="互联网暴露">{{ yesNoText(launchPreview.internetFacing) }}</el-descriptions-item>
          </el-descriptions>
        </el-form-item>
        <el-form-item label="下一阶段处理人">
          <div v-if="launchPreview" class="next-handler">
            发起后进入「<strong>{{ launchPreview.nextStageName || launchPreview.nextStageCode || '修复中' }}</strong>」，处理人：
            <strong>{{ launchPreview.nextHandlerName || '-' }}</strong>
            <span v-if="launchPreview.nextHandlerSource" class="muted">（{{ launchPreview.nextHandlerSource }}）</span>
            <span v-if="launchPreview.workflowName" class="muted">
              · 流程 {{ launchPreview.workflowName }}
              <template v-if="launchPreview.bindingRuleName">（命中规则「{{ launchPreview.bindingRuleName }}」）</template>
              <template v-else-if="launchPreview.workflowMatchSource === 'DEFAULT'">（默认流程）</template>
            </span>
          </div>
        </el-form-item>
        <el-form-item label="纳入漏洞">
          <div style="width: 100%">
            <el-table :data="launchEligibleRows" size="small" stripe max-height="240" empty-text="暂无可发起漏洞" style="width: 100%">
              <el-table-column prop="vulnId" label="ID" width="80" />
              <el-table-column prop="title" label="标题" min-width="180" show-overflow-tooltip />
              <el-table-column label="级别" width="90">
                <template #default="{ row }">
                  <el-tag v-if="row.severityLevel" :type="severityTagType(row.severityLevel)" size="small">
                    {{ severityLabel(row.severityLevel) }}
                  </el-tag>
                  <span v-else>-</span>
                </template>
              </el-table-column>
              <el-table-column prop="vendorVulnId" label="第三方编号" min-width="120" show-overflow-tooltip />
            </el-table>
            <p v-if="launchPreview" class="muted tight" style="margin-top: 6px">
              可发起 {{ launchPreview.eligibleCount }} 条 · 跳过 {{ launchPreview.skippedCount }} 条 · 合计 {{ launchPreview.totalCount }} 条
            </p>
          </div>
        </el-form-item>
        <el-form-item v-if="launchPreview?.skipSamples?.length" label="将跳过">
          <ul class="error-list">
            <li v-for="(item, idx) in launchPreview.skipSamples.slice(0, 12)" :key="idx">
              #{{ item.vulnId }} {{ item.title }} — {{ item.reason }}
            </li>
            <li v-if="launchPreview.skipSamples.length > 12">…其余 {{ launchPreview.skipSamples.length - 12 }} 条略</li>
          </ul>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="launchRemark" type="textarea" :rows="2" placeholder="可选" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="launchDialogVisible = false">取消</el-button>
        <el-button
          type="primary"
          :loading="launchSubmitting || launchPreviewLoading"
          :disabled="!launchPreview?.eligibleCount"
          @click="submitLaunch"
        >
          确认发起
        </el-button>
      </template>
    </el-dialog>

    <!-- 批量处置 -->
    <el-dialog v-model="batchDialogVisible" title="批量处置" width="420px">
      <el-form label-width="90px">
        <el-form-item label="已选条数">{{ selectedIds.length }}</el-form-item>
        <el-form-item label="目标状态">
          <el-select v-model="batchTargetStatus" style="width: 100%">
            <el-option v-for="item in DISPOSITION_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="batchDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="batchSaving" @click="submitBatchDisposition">确定</el-button>
      </template>
    </el-dialog>

    <!-- 批量加入基线 -->
    <el-dialog v-model="baselineDialogVisible" title="批量加入基线" width="480px" destroy-on-close>
      <el-form label-width="100px">
        <el-form-item label="已选条数">{{ selectedIds.length }}</el-form-item>
        <el-form-item label="目标基线" required>
          <el-select v-model="selectedBaselineId" filterable placeholder="选择生效中基线" style="width: 100%">
            <el-option
              v-for="item in activeBaselines"
              :key="item.id"
              :label="`${item.name}（${item.scopeType === 'APP_SYSTEM' ? '系统' : '系统模块'} · ${item.scopeName || item.scopeId}）`"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="计划修复日">
          <el-date-picker v-model="baselinePlanFixAt" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="计划说明">
          <el-input v-model="baselinePlanNote" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="baselineDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="baselineSaving" @click="submitAddToBaseline">加入</el-button>
      </template>
    </el-dialog>

    <!-- Excel 批量导入 -->
    <el-dialog v-model="importDialogVisible" title="Excel 批量导入漏洞" width="560px" destroy-on-close>
      <div class="import-actions">
        <el-button @click="handleDownloadTemplate">下载模板与示例</el-button>
        <el-upload :show-file-list="false" :auto-upload="false" accept=".xlsx" :on-change="handleImportFile">
          <el-button type="primary" :loading="importing">选择文件并导入</el-button>
        </el-upload>
      </div>
      <div v-if="importResult" class="import-result">
        <p>成功 <strong>{{ importResult.success }}</strong>，跳过 <strong>{{ importResult.skipped }}</strong>，失败 <strong>{{ importResult.failed }}</strong></p>
        <ul v-if="importResult.errors?.length" class="error-list">
          <li v-for="(item, idx) in importResult.errors.slice(0, 20)" :key="idx">{{ item }}</li>
          <li v-if="importResult.errors.length > 20">…其余 {{ importResult.errors.length - 20 }} 条略</li>
        </ul>
      </div>
    </el-dialog>

    <!-- 列设置 -->
    <el-dialog v-model="columnDialogVisible" title="列设置" width="520px" destroy-on-close>
      <div class="col-draft-list">
        <div v-for="(col, index) in columnDraft" :key="col.key" class="col-draft-row" :class="{ 'is-hidden-col': !col.visible }">
          <span class="col-draft-label">{{ col.label }}</span>
          <div class="col-move-btns">
            <el-button link :disabled="index === 0" @click="moveColumnDraft(index, -1)">上移</el-button>
            <el-button link :disabled="index === columnDraft.length - 1" @click="moveColumnDraft(index, 1)">下移</el-button>
          </div>
          <el-switch
            v-model="col.visible"
            :disabled="col.required"
            inline-prompt
            active-text="显示"
            inactive-text="隐藏"
          />
        </div>
      </div>
      <template #footer>
        <el-button :loading="columnSaving" @click="resetColumnPref">恢复默认</el-button>
        <el-button @click="columnDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="columnSaving" @click="saveColumnDraft">保存</el-button>
      </template>
    </el-dialog>

    <!-- 生成漏洞报告 -->
    <el-dialog v-model="reportDialogVisible" title="生成漏洞报告" width="480px" destroy-on-close>
      <el-form label-width="88px">
        <el-form-item label="范围">
          <el-radio-group v-model="reportMode">
            <el-radio value="SELECTION" :disabled="!selectedIds.length">已选 {{ selectedIds.length }} 条</el-radio>
            <el-radio value="FILTER">当前筛选结果</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="标题">
          <el-input v-model="reportTitle" maxlength="120" show-word-limit placeholder="可选" />
        </el-form-item>
        <ExportFormatField v-model="reportFormats" />
      </el-form>
      <template #footer>
        <el-button @click="reportDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="reportSaving" @click="submitReportExport">生成</el-button>
      </template>
    </el-dialog>

    <!-- 计算处置优先级 -->
    <el-dialog v-model="vptDialogVisible" title="计算处置优先级" width="560px" destroy-on-close>
      <el-form label-width="108px">
        <el-form-item label="范围">
          <el-select v-model="vptScope" style="width: 100%">
            <el-option label="应用系统" value="SYSTEM" />
            <el-option label="扫描任务" value="TASK" />
            <el-option label="单条漏洞" value="VULN" />
            <el-option label="全部漏洞" value="ALL" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="vptScope !== 'ALL'" label="编号">
          <el-input v-model="vptTarget" :placeholder="vptPlaceholder" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="vptDialogVisible = false">关闭</el-button>
        <el-button type="primary" :loading="vptSaving" @click="submitVptRecalculate">开始计算</el-button>
      </template>
    </el-dialog>

    <VulnEditDialog v-model:visible="editDialogVisible" :vuln-id="editingVulnId" @saved="loadList" />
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

.page-card {
  background: var(--bg-elevated);
  border-radius: 8px;
  padding: 16px;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.06);
}

.filter-card {
  margin-bottom: 12px;
}

.filter-main {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.filter-keyword {
  flex: 1;
  min-width: 240px;
}

.condition-chip {
  cursor: pointer;
  max-width: 320px;
}

.condition-chip :deep(.el-tag__content) {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.field-picker {
  max-height: 280px;
  margin-top: 8px;
  overflow: auto;
}

.field-picker-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 2px 4px;
}

.field-picker-type {
  color: var(--el-text-color-secondary);
  font-size: 12px;
}

.field-picker-empty {
  margin: 8px 0;
  color: var(--el-text-color-secondary);
  text-align: center;
}

.condition-editor {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 10px;
}

.condition-label {
  width: 88px;
  flex: none;
  color: var(--el-text-color-regular);
}

.condition-op {
  width: 110px;
  flex: none;
}

.condition-value {
  width: 320px;
  max-width: 100%;
}

.selection-bar {
  margin-bottom: 8px;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.status-cell {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px;
  max-width: 100%;
  vertical-align: middle;
}

.badge-tip {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  max-width: 280px;
}

.more-tag {
  cursor: default;
  flex-shrink: 0;
}

.ops-header {
  display: inline-flex;
  align-items: center;
  gap: 2px;
}

.col-gear {
  height: 22px;
  width: 22px;
  padding: 0;
  color: var(--el-text-color-secondary);
}

.pagination-bar {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}

.dialog-alert {
  margin-bottom: 12px;
}

.muted {
  color: var(--el-text-color-secondary);
}

.tight {
  margin: 0;
  font-size: 13px;
}

.next-handler {
  line-height: 1.6;
  font-size: 13px;
}

.error-list {
  margin: 8px 0 0;
  padding-left: 18px;
  color: var(--el-color-danger);
  max-height: 180px;
  overflow: auto;
}

.import-actions {
  display: flex;
  gap: 12px;
  align-items: center;
  margin-bottom: 12px;
}

.import-result {
  margin-top: 8px;
  padding: 10px 12px;
  background: var(--el-fill-color-light);
  border-radius: 6px;
  font-size: 13px;
}

.col-draft-list {
  max-height: 420px;
  overflow: auto;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 6px;
}

.col-draft-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 8px 12px;
  border-bottom: 1px solid var(--el-border-color-extra-light);
}

.col-draft-row:last-child {
  border-bottom: none;
}

.col-draft-row.is-hidden-col .col-draft-label {
  color: var(--el-text-color-secondary);
}

.col-draft-label {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.col-move-btns {
  display: flex;
  gap: 4px;
}
</style>
