<script setup>
import { ref, reactive, computed, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  fetchRegulatoryVulns,
  fetchRegulatoryOptions,
  fetchRegulatoryVuln,
  createRegulatoryVuln,
  createRegulatoryVulnsBatch,
  updateRegulatoryVuln,
  deleteRegulatoryVuln,
  matchRegulatoryVuln,
  fetchRegulatoryHits,
  addRegulatoryHit,
  removeRegulatoryHit,
  downloadRegulatoryImportTemplate,
  importRegulatoryVulns
} from '@/api/regulatory'
import { extractRegulatoryWithAi } from '@/api/ai'
import { useAiFeature } from '@/utils/aiFeature'
import { hasPerm } from '@/stores/auth'

const route = useRoute()
const router = useRouter()
const { aiEnabled } = useAiFeature()

const HITS_PAGE_SIZE = 20
const canManage = computed(() => hasPerm('vuln.regulatory.manage'))
const actionColWidth = computed(() => (canManage.value ? 168 : 72))

// 列表与筛选项
const loading = ref(false)
const rows = ref([])
const total = ref(0)
const pageIndex = ref(0)
const pageSize = ref(20)
const options = reactive({ agencies: [], sourceTypes: [], severities: [], statuses: [] })
const filters = reactive({
  keyword: '',
  agency: '',
  sourceType: '',
  severity: '',
  status: 'ACTIVE',
  applyYear: undefined,
  issuedRange: null
})

function emptyRegForm() {
  return {
    regNo: '',
    title: '',
    agency: 'PBOC',
    sourceType: 'NOTICE',
    docNo: '',
    noticeName: '',
    issuedAt: '',
    cveId: '',
    cnvdId: '',
    cnnvdId: '',
    vendorVulnId: '',
    severity: '',
    vulnType: '',
    affectedComponent: '',
    affectedVersionRange: '',
    investigateDeadline: '',
    fixDeadline: '',
    applyYear: undefined,
    batchLabel: '',
    status: 'ACTIVE',
    investigateScope: '',
    remediationReq: '',
    referenceUrl: ''
  }
}

// 新建 / 编辑表单
const formVisible = ref(false)
const editId = ref(null)
const formSaving = ref(false)
const form = reactive(emptyRegForm())

// 详情抽屉与命中关联
const drawerVisible = ref(false)
const currentReg = ref(null)
const hitRows = ref([])
const hitsLoading = ref(false)
const hitsTotal = ref(0)
const hitsPageIndex = ref(0)
const linkDialogVisible = ref(false)
const linkSaving = ref(false)
const linkVulnIdInput = ref('')

// Excel 导入
const excelDialogVisible = ref(false)
const excelImporting = ref(false)
const excelResult = ref(null)

// AI 通报提取
const extractDialogVisible = ref(false)
const extractLoading = ref(false)
const extractText = ref('')
const extractFile = ref(null)
const extractRawResult = ref(null)
const extractItems = ref([])
const extractResult = ref(null)
const draftEditVisible = ref(false)
const draftEditIndex = ref(-1)
const draftForm = reactive(emptyRegForm())
const batchSaving = ref(false)

const selectedDraftCount = computed(() => extractItems.value.filter(item => item.selected).length)

function labelOf(list, value) {
  return list.find(item => item.value === value)?.label || value || '-'
}

function agencyLabel(code) {
  return labelOf(options.agencies, code)
}

function sourceTypeLabel(code) {
  return labelOf(options.sourceTypes, code)
}

function severityLabelText(code) {
  return labelOf(options.severities, code)
}

function dispositionLabel(value) {
  if (!value) return '-'
  return {
    PENDING: '未处置',
    IN_PROGRESS: '处置中',
    FIXED: '已修复',
    CLOSED: '已关闭',
    FALSE_POSITIVE: '误报标记',
    ACCEPTED: '风险接受标记'
  }[value] || value
}

async function loadOptions() {
  try {
    const data = await fetchRegulatoryOptions()
    options.agencies = data.agencies || []
    options.sourceTypes = data.sourceTypes || []
    options.severities = data.severities || []
    options.statuses = data.statuses || []
  } catch {
    // 下拉选项加载失败不阻塞列表
  }
}

async function loadList() {
  loading.value = true
  try {
    const res = await fetchRegulatoryVulns({
      page: pageIndex.value,
      size: pageSize.value,
      keyword: filters.keyword || undefined,
      agency: filters.agency || undefined,
      sourceType: filters.sourceType || undefined,
      severity: filters.severity || undefined,
      status: filters.status || undefined,
      applyYear: filters.applyYear,
      issuedFrom: filters.issuedRange?.[0],
      issuedTo: filters.issuedRange?.[1]
    })
    rows.value = res.content || []
    total.value = res.totalElements || 0
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  pageIndex.value = 0
  loadList()
}

function handleReset() {
  filters.keyword = ''
  filters.agency = ''
  filters.sourceType = ''
  filters.severity = ''
  filters.status = 'ACTIVE'
  filters.applyYear = undefined
  filters.issuedRange = null
  handleSearch()
}

function fillForm(source) {
  Object.assign(form, emptyRegForm())
  if (source) {
    for (const key of Object.keys(form)) {
      if (source[key] !== undefined && source[key] !== null) form[key] = source[key]
    }
  }
}

function buildPayload() {
  return {
    ...form,
    issuedAt: form.issuedAt || null,
    investigateDeadline: form.investigateDeadline || null,
    fixDeadline: form.fixDeadline || null,
    severity: form.severity || null,
    applyYear: form.applyYear ?? null
  }
}

function openCreate() {
  editId.value = null
  fillForm()
  formVisible.value = true
}

function openEdit(row) {
  editId.value = row.id
  fillForm(row)
  formVisible.value = true
}

async function handleSaveForm() {
  if (!form.regNo.trim() || !form.title.trim()) {
    ElMessage.warning('请填写监管编号和标题')
    return
  }
  formSaving.value = true
  try {
    if (editId.value) {
      await updateRegulatoryVuln(editId.value, buildPayload())
      ElMessage.success('已保存并重新匹配')
    } else {
      await createRegulatoryVuln(buildPayload())
      ElMessage.success('已创建并自动匹配')
    }
    formVisible.value = false
    await loadList()
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    formSaving.value = false
  }
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`删除监管漏洞「${row.regNo}」及其命中关系，不可恢复。确认？`, '删除', { type: 'error' })
    await deleteRegulatoryVuln(row.id)
    ElMessage.success('已删除')
    await loadList()
  } catch (err) {
    if (err !== 'cancel' && err !== 'close') ElMessage.error(err.message)
  }
}

async function openDetailDrawer(row) {
  currentReg.value = row
  hitsPageIndex.value = 0
  drawerVisible.value = true
  await loadHits()
}

async function loadHits() {
  if (!currentReg.value) return
  hitsLoading.value = true
  try {
    const res = await fetchRegulatoryHits(currentReg.value.id, hitsPageIndex.value, HITS_PAGE_SIZE)
    hitRows.value = res.content || []
    hitsTotal.value = res.totalElements || 0
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    hitsLoading.value = false
  }
}

async function handleRematch() {
  if (!currentReg.value) return
  try {
    const res = await matchRegulatoryVuln(currentReg.value.id)
    ElMessage.success(`匹配完成：新增 ${res.added}，移除 ${res.removed ?? 0}`)
    await loadHits()
    await loadList()
  } catch (err) {
    ElMessage.error(err.message)
  }
}

function openLinkDialog() {
  linkVulnIdInput.value = ''
  linkDialogVisible.value = true
}

async function handleManualLink() {
  const vulnId = Number(linkVulnIdInput.value)
  if (!currentReg.value || !Number.isFinite(vulnId) || vulnId <= 0) {
    ElMessage.warning('请输入有效漏洞 ID')
    return
  }
  linkSaving.value = true
  try {
    await addRegulatoryHit(currentReg.value.id, vulnId)
    ElMessage.success('已关联')
    linkDialogVisible.value = false
    await loadHits()
    await loadList()
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    linkSaving.value = false
  }
}

async function handleUnlink(row) {
  if (!currentReg.value) return
  try {
    await ElMessageBox.confirm(`解除与漏洞「${row.vulnTitle || row.vulnerabilityId}」的关联？`, '解除', { type: 'warning' })
    await removeRegulatoryHit(currentReg.value.id, row.vulnerabilityId)
    ElMessage.success('已解除')
    await loadHits()
    await loadList()
  } catch (err) {
    if (err !== 'cancel' && err !== 'close') ElMessage.error(err.message)
  }
}

// 支持路由 query.id 直接打开指定监管漏洞详情
async function openByQueryId() {
  const raw = route.query.id
  const id = Number(Array.isArray(raw) ? raw[0] : raw)
  if (!Number.isFinite(id) || id <= 0) return
  try {
    const detail = await fetchRegulatoryVuln(id)
    await openDetailDrawer(detail)
  } catch (err) {
    ElMessage.error(err.message)
  }
}

function openExcelDialog() {
  excelResult.value = null
  excelDialogVisible.value = true
}

async function handleDownloadTemplate() {
  try {
    await downloadRegulatoryImportTemplate()
    ElMessage.success('模板已下载')
  } catch (err) {
    ElMessage.error(err.message)
  }
}

async function handleExcelChange(uploadFile) {
  const file = uploadFile.raw
  if (!file) return
  excelImporting.value = true
  excelResult.value = null
  try {
    const res = await importRegulatoryVulns(file)
    excelResult.value = res
    if (res.success > 0) {
      ElMessage.success(`成功导入 ${res.success} 条`)
      await loadList()
    } else if (res.failed === 0 && res.skipped > 0) {
      ElMessage.info(`全部跳过（编号已存在）${res.skipped} 条`)
    } else {
      ElMessage.warning('导入完成，请查看失败明细')
    }
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    excelImporting.value = false
  }
}

function openExtractDialog() {
  extractText.value = ''
  extractFile.value = null
  extractRawResult.value = null
  extractItems.value = []
  extractResult.value = null
  extractDialogVisible.value = true
}

function handleExtractFileChange(uploadFile) {
  extractFile.value = uploadFile.raw || null
}

function handleExtractFileRemove() {
  extractFile.value = null
}

function normalizeExtractItems(result) {
  if (!result) return []
  const list = result.items && result.items.length
    ? result.items
    : (result.title || result.cveId || result.regNo ? [result] : [])
  return list.map(item => ({
    ...emptyRegForm(),
    ...pickDraftFields(item, result),
    selected: true
  }))
}

function pickDraftFields(item, root) {
  return {
    regNo: item.regNo || '',
    title: item.title || '',
    agency: item.agency || root?.agency || 'OTHER',
    sourceType: item.sourceType || root?.sourceType || 'NOTICE',
    docNo: item.docNo || root?.docNo || '',
    noticeName: item.noticeName || root?.noticeName || '',
    issuedAt: item.issuedAt || root?.issuedAt || '',
    cveId: item.cveId || '',
    cnvdId: item.cnvdId || '',
    cnnvdId: item.cnnvdId || '',
    vendorVulnId: item.vendorVulnId || '',
    severity: item.severity || '',
    vulnType: item.vulnType || '',
    affectedComponent: item.affectedComponent || '',
    affectedVersionRange: item.affectedVersionRange || '',
    investigateDeadline: item.investigateDeadline || '',
    fixDeadline: item.fixDeadline || '',
    applyYear: item.applyYear ?? root?.applyYear ?? undefined,
    batchLabel: item.batchLabel || root?.batchLabel || '',
    investigateScope: item.investigateScope || root?.investigateScope || '',
    remediationReq: item.remediationReq || '',
    referenceUrl: item.referenceUrl || ''
  }
}

async function handleExtract() {
  if (!extractFile.value && !extractText.value.trim()) {
    ElMessage.warning('请上传文件或粘贴正文')
    return
  }
  extractLoading.value = true
  try {
    const res = await extractRegulatoryWithAi(extractFile.value, extractText.value)
    extractRawResult.value = res
    extractResult.value = null
    extractItems.value = normalizeExtractItems(res.result)
    ElMessage.success(extractItems.value.length ? `已提取 ${extractItems.value.length} 条，请核对后入库` : '未提取到漏洞条目')
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    extractLoading.value = false
  }
}

function selectAllDrafts(checked) {
  extractItems.value.forEach(item => { item.selected = checked })
}

function openDraftEdit(index) {
  const item = extractItems.value[index]
  if (!item) return
  draftEditIndex.value = index
  Object.assign(draftForm, emptyRegForm(), item)
  draftEditVisible.value = true
}

function saveDraftEdit() {
  if (!draftForm.regNo.trim() || !draftForm.title.trim()) {
    ElMessage.warning('请填写监管编号和标题')
    return
  }
  const index = draftEditIndex.value
  if (index < 0 || !extractItems.value[index]) return
  const selected = extractItems.value[index].selected
  Object.assign(extractItems.value[index], { ...draftForm, selected })
  draftEditVisible.value = false
}

function draftToPayload(item) {
  const { selected, ...rest } = item
  return {
    ...rest,
    issuedAt: rest.issuedAt || null,
    investigateDeadline: rest.investigateDeadline || null,
    fixDeadline: rest.fixDeadline || null,
    severity: rest.severity || null,
    applyYear: rest.applyYear ?? null
  }
}

async function handleBatchCreate() {
  const selected = extractItems.value.filter(item => item.selected)
  if (!selected.length) {
    ElMessage.warning('请先勾选要入库的条目')
    return
  }
  if (selected.some(item => !item.regNo.trim() || !item.title.trim())) {
    ElMessage.warning('所选条目都需要监管编号和标题，请先修改')
    return
  }
  batchSaving.value = true
  extractResult.value = null
  try {
    const res = await createRegulatoryVulnsBatch(selected.map(draftToPayload))
    extractResult.value = res
    if (res.success > 0) {
      ElMessage.success(`已入库 ${res.success} 条`)
      await loadList()
    } else if (res.skipped > 0 && res.failed === 0) {
      ElMessage.info(`全部跳过（编号已存在）${res.skipped} 条`)
    } else {
      ElMessage.warning('入库完成，请查看失败明细')
    }
    if (res.success > 0 && res.failed === 0) extractDialogVisible.value = false
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    batchSaving.value = false
  }
}

onMounted(async () => {
  await loadOptions()
  await loadList()
  await openByQueryId()
})
watch(() => route.query.id, () => openByQueryId())
</script>

<template>
  <div class="regulatory-page">
    <div class="page-card">
      <div class="page-topbar">
        <div class="title-with-help">
          <h1>监管漏洞</h1>
          <el-popover placement="bottom-start" :width="380" trigger="hover">
            <template #reference>
              <button type="button" class="help-btn" aria-label="监管漏洞说明">
                <el-icon :size="16"><QuestionFilled /></el-icon>
              </button>
            </template>
            <div class="help-pop">
              <p class="help-title">台账用途</p>
              <p>维护监管通报/专项要求条目，按配置的编号字段自动关联资产漏洞，也可手工确认。</p>
              <p v-if="aiEnabled" class="help-note">也可使用「通报提取」从 PDF/Word/Excel/正文提取多条草稿，核对修改后一次入库；不会自动创建。</p>
            </div>
          </el-popover>
        </div>
        <div class="toolbar-actions">
          <el-button v-if="canManage" type="primary" @click="openCreate">新建监管漏洞</el-button>
          <el-button v-if="canManage && aiEnabled" @click="openExtractDialog">通报提取</el-button>
          <el-button v-if="canManage" type="primary" plain @click="openExcelDialog">Excel 导入</el-button>
          <el-button @click="loadList">刷新</el-button>
        </div>
      </div>

      <el-form label-width="80px" class="filter-form" @submit.prevent>
        <div class="filter-grid">
          <el-form-item label="关键词">
            <el-input v-model="filters.keyword" clearable placeholder="标题/文号/CVE/CNVD" @keyup.enter="handleSearch" />
          </el-form-item>
          <el-form-item label="机构">
            <el-select v-model="filters.agency" clearable placeholder="全部" class="filter-ctl">
              <el-option v-for="opt in options.agencies" :key="opt.value" :label="opt.label" :value="opt.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="来源类型">
            <el-select v-model="filters.sourceType" clearable placeholder="全部" class="filter-ctl">
              <el-option v-for="opt in options.sourceTypes" :key="opt.value" :label="opt.label" :value="opt.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="等级">
            <el-select v-model="filters.severity" clearable placeholder="全部" class="filter-ctl">
              <el-option v-for="opt in options.severities" :key="opt.value" :label="opt.label" :value="opt.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="filters.status" clearable placeholder="全部" class="filter-ctl">
              <el-option v-for="opt in options.statuses" :key="opt.value" :label="opt.label" :value="opt.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="年度">
            <el-input-number v-model="filters.applyYear" :controls="false" :min="2000" :max="2100" placeholder="全部" class="filter-ctl" />
          </el-form-item>
          <el-form-item label="通报日期">
            <el-date-picker
              v-model="filters.issuedRange"
              type="daterange"
              value-format="YYYY-MM-DD"
              range-separator="至"
              start-placeholder="开始"
              end-placeholder="结束"
              class="filter-ctl"
            />
          </el-form-item>
          <el-form-item label-width="0" class="filter-actions">
            <el-button type="primary" @click="handleSearch">查询</el-button>
            <el-button @click="handleReset">重置</el-button>
          </el-form-item>
        </div>
      </el-form>
    </div>

    <div class="page-card">
      <el-table v-loading="loading" :data="rows" stripe border style="width: 100%">
        <el-table-column prop="regNo" label="监管编号" min-width="140" show-overflow-tooltip />
        <el-table-column prop="title" label="标题" min-width="240" show-overflow-tooltip />
        <el-table-column label="机构" min-width="120" show-overflow-tooltip>
          <template #default="{ row }">{{ row.agencyLabel || row.agency }}</template>
        </el-table-column>
        <el-table-column label="来源" min-width="110" show-overflow-tooltip>
          <template #default="{ row }">{{ row.sourceTypeLabel || row.sourceType }}</template>
        </el-table-column>
        <el-table-column label="等级" width="88">
          <template #default="{ row }">{{ row.severityLabel || row.severity || '-' }}</template>
        </el-table-column>
        <el-table-column prop="cveId" label="CVE" min-width="140" show-overflow-tooltip>
          <template #default="{ row }">{{ row.cveId || '-' }}</template>
        </el-table-column>
        <el-table-column prop="vendorVulnId" label="厂商编号" min-width="120" show-overflow-tooltip>
          <template #default="{ row }">{{ row.vendorVulnId || '-' }}</template>
        </el-table-column>
        <el-table-column prop="issuedAt" label="通报日期" width="118">
          <template #default="{ row }">{{ row.issuedAt || '-' }}</template>
        </el-table-column>
        <el-table-column prop="hitCount" label="命中" width="70" />
        <el-table-column label="状态" width="88">
          <template #default="{ row }">{{ row.statusLabel || row.status }}</template>
        </el-table-column>
        <el-table-column label="操作" :width="actionColWidth" :fixed="canManage ? 'right' : false">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetailDrawer(row)">详情</el-button>
            <el-button v-if="canManage" link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="canManage" link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination
          background
          layout="total, sizes, prev, pager, next, jumper"
          :total="total"
          :page-size="pageSize"
          :page-sizes="[10, 20, 50]"
          :current-page="pageIndex + 1"
          @current-change="p => { pageIndex = p - 1; loadList() }"
          @size-change="s => { pageSize = s; pageIndex = 0; loadList() }"
        />
      </div>
    </div>

    <!-- Excel 导入弹窗 -->
    <el-dialog v-model="excelDialogVisible" title="Excel 导入监管漏洞" width="560px" destroy-on-close>
      <p class="import-tip">监管编号已存在则跳过；导入后按 CVE / 厂商编号 / CNVD / CNNVD 自动匹配资产漏洞。</p>
      <div class="import-actions">
        <el-button @click="handleDownloadTemplate">下载模板与示例</el-button>
        <el-upload :show-file-list="false" :auto-upload="false" accept=".xlsx" :on-change="handleExcelChange">
          <el-button type="primary" :loading="excelImporting">选择文件并导入</el-button>
        </el-upload>
      </div>
      <div v-if="excelResult" class="import-result">
        <p> 成功 <strong>{{ excelResult.success }}</strong>， 跳过 <strong>{{ excelResult.skipped }}</strong>， 失败 <strong>{{ excelResult.failed }}</strong></p>
        <ul v-if="excelResult.errors?.length" class="import-errors">
          <li v-for="(msg, i) in excelResult.errors.slice(0, 20)" :key="i">{{ msg }}</li>
          <li v-if="excelResult.errors.length > 20">…其余 {{ excelResult.errors.length - 20 }} 条略</li>
        </ul>
      </div>
    </el-dialog>

    <!-- AI 通报提取弹窗 -->
    <el-dialog v-model="extractDialogVisible" title="监管通报提取" width="960px" destroy-on-close class="extract-dialog">
      <el-alert
        type="warning"
        show-icon
        :closable="false"
        title="提取结果是草稿，不会自动入库。请核对文号、CVE、日期和关联字段，勾选后一次创建。"
        style="margin-bottom: 12px"
      />
      <p class="import-tip">支持 PDF / Word(.docx) / Excel / 文本；扫描件无文字时请粘贴正文。文中多条漏洞会全部列出。</p>
      <el-form label-width="88px">
        <el-form-item label="通报文件">
          <el-upload
            :show-file-list="true"
            :auto-upload="false"
            :limit="1"
            accept=".pdf,.docx,.xlsx,.xls,.txt,.md"
            :on-change="handleExtractFileChange"
            :on-remove="handleExtractFileRemove"
          >
            <el-button>选择文件</el-button>
          </el-upload>
        </el-form-item>
        <el-form-item label="粘贴正文">
          <el-input v-model="extractText" type="textarea" :rows="4" placeholder="可与文件一起提交，或单独粘贴" />
        </el-form-item>
      </el-form>

      <div v-if="extractItems.length" class="extract-preview">
        <div class="extract-toolbar">
          <span>
            共 {{ extractItems.length }} 条
            <el-tag v-if="extractRawResult?.model" size="small" effect="plain" style="margin-left: 8px">{{ extractRawResult.model }}</el-tag>
          </span>
          <div>
            <el-button link type="primary" @click="selectAllDrafts(true)">全选</el-button>
            <el-button link type="primary" @click="selectAllDrafts(false)">取消全选</el-button>
          </div>
        </div>
        <p v-if="extractRawResult?.result?.confidenceNote" class="import-tip">{{ extractRawResult.result.confidenceNote }}</p>
        <el-table :data="extractItems" stripe border size="small" max-height="360" style="width: 100%">
          <el-table-column width="46">
            <template #default="{ row }">
              <el-checkbox v-model="row.selected" />
            </template>
          </el-table-column>
          <el-table-column prop="regNo" label="监管编号" min-width="130" show-overflow-tooltip />
          <el-table-column prop="title" label="标题" min-width="200" show-overflow-tooltip />
          <el-table-column label="机构" width="100" show-overflow-tooltip>
            <template #default="{ row }">{{ agencyLabel(row.agency) }}</template>
          </el-table-column>
          <el-table-column label="来源" width="100" show-overflow-tooltip>
            <template #default="{ row }">{{ sourceTypeLabel(row.sourceType) }}</template>
          </el-table-column>
          <el-table-column label="CVE" min-width="130" show-overflow-tooltip>
            <template #default="{ row }">{{ row.cveId || '-' }}</template>
          </el-table-column>
          <el-table-column label="等级" width="80">
            <template #default="{ row }">{{ severityLabelText(row.severity) }}</template>
          </el-table-column>
          <el-table-column label="文号" min-width="140" show-overflow-tooltip>
            <template #default="{ row }">{{ row.docNo || '-' }}</template>
          </el-table-column>
          <el-table-column label="操作" width="88" fixed="right">
            <template #default="{ $index }">
              <el-button link type="primary" @click="openDraftEdit($index)">修改</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div v-if="extractResult" class="import-result" style="margin-top: 10px">
          <p> 成功 <strong>{{ extractResult.success }}</strong>， 跳过 <strong>{{ extractResult.skipped }}</strong>， 失败 <strong>{{ extractResult.failed }}</strong></p>
          <ul v-if="extractResult.errors?.length" class="import-errors">
            <li v-for="(msg, i) in extractResult.errors.slice(0, 20)" :key="i">{{ msg }}</li>
          </ul>
        </div>
      </div>

      <template #footer>
        <el-button @click="extractDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="extractLoading" @click="handleExtract">提取</el-button>
        <el-button type="success" :loading="batchSaving" :disabled="!selectedDraftCount" @click="handleBatchCreate">入库所选（{{ selectedDraftCount }}）</el-button>
      </template>
    </el-dialog>

    <!-- 提取草稿修改弹窗 -->
    <el-dialog v-model="draftEditVisible" title="修改提取草稿" width="720px" append-to-body destroy-on-close>
      <el-form label-width="120px">
        <el-form-item label="监管编号" required><el-input v-model="draftForm.regNo" /></el-form-item>
        <el-form-item label="标题" required><el-input v-model="draftForm.title" /></el-form-item>
        <el-form-item label="监管机构" required>
          <el-select v-model="draftForm.agency" style="width: 100%">
            <el-option v-for="opt in options.agencies" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="来源类型" required>
          <el-select v-model="draftForm.sourceType" style="width: 100%">
            <el-option v-for="opt in options.sourceTypes" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="文号"><el-input v-model="draftForm.docNo" /></el-form-item>
        <el-form-item label="通报名称"><el-input v-model="draftForm.noticeName" /></el-form-item>
        <el-form-item label="通报日期">
          <el-date-picker v-model="draftForm.issuedAt" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="CVE"><el-input v-model="draftForm.cveId" /></el-form-item>
        <el-form-item label="CNVD"><el-input v-model="draftForm.cnvdId" /></el-form-item>
        <el-form-item label="CNNVD"><el-input v-model="draftForm.cnnvdId" /></el-form-item>
        <el-form-item label="厂商编号"><el-input v-model="draftForm.vendorVulnId" /></el-form-item>
        <el-form-item label="监管口径等级">
          <el-select v-model="draftForm.severity" clearable style="width: 100%">
            <el-option v-for="opt in options.severities" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="漏洞类型"><el-input v-model="draftForm.vulnType" /></el-form-item>
        <el-form-item label="影响组件"><el-input v-model="draftForm.affectedComponent" /></el-form-item>
        <el-form-item label="版本范围"><el-input v-model="draftForm.affectedVersionRange" /></el-form-item>
        <el-form-item label="排查截止日期">
          <el-date-picker v-model="draftForm.investigateDeadline" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="修复截止日期">
          <el-date-picker v-model="draftForm.fixDeadline" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="适用年度">
          <el-input-number v-model="draftForm.applyYear" :controls="false" :min="2000" :max="2100" style="width: 160px" />
        </el-form-item>
        <el-form-item label="专项批次"><el-input v-model="draftForm.batchLabel" /></el-form-item>
        <el-form-item label="排查范围"><el-input v-model="draftForm.investigateScope" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="整改要求"><el-input v-model="draftForm.remediationReq" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="参考链接"><el-input v-model="draftForm.referenceUrl" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="draftEditVisible = false">取消</el-button>
        <el-button type="primary" @click="saveDraftEdit">保存到列表</el-button>
      </template>
    </el-dialog>

    <!-- 新建 / 编辑监管漏洞弹窗 -->
    <el-dialog v-model="formVisible" :title="editId ? '编辑监管漏洞' : '新建监管漏洞'" width="720px" destroy-on-close>
      <el-form label-width="120px">
        <el-form-item label="监管编号" required>
          <el-input v-model="form.regNo" placeholder="台账编号，或工具规则号如 xml:S2068" />
        </el-form-item>
        <el-form-item label="标题" required>
          <el-input v-model="form.title" placeholder="组件 + 漏洞类型" />
        </el-form-item>
        <el-form-item label="监管机构" required>
          <el-select v-model="form.agency" style="width: 100%">
            <el-option v-for="opt in options.agencies" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="来源类型" required>
          <el-select v-model="form.sourceType" style="width: 100%">
            <el-option v-for="opt in options.sourceTypes" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="文号"><el-input v-model="form.docNo" placeholder="如 银保监发〔2023〕xx 号" /></el-form-item>
        <el-form-item label="通报名称"><el-input v-model="form.noticeName" /></el-form-item>
        <el-form-item label="通报日期">
          <el-date-picker v-model="form.issuedAt" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="CVE"><el-input v-model="form.cveId" placeholder="CVE-YYYY-NNNN" /></el-form-item>
        <el-form-item label="CNVD"><el-input v-model="form.cnvdId" /></el-form-item>
        <el-form-item label="CNNVD"><el-input v-model="form.cnnvdId" /></el-form-item>
        <el-form-item label="厂商编号">
          <el-input v-model="form.vendorVulnId" placeholder="与扫描漏洞第三方编号一致，如 xml:S2068；可留空则用监管编号匹配" />
        </el-form-item>
        <el-form-item label="监管口径等级">
          <el-select v-model="form.severity" clearable style="width: 100%">
            <el-option v-for="opt in options.severities" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="漏洞类型"><el-input v-model="form.vulnType" placeholder="弱口令 / 组件 RCE / 未授权 等" /></el-form-item>
        <el-form-item label="影响组件"><el-input v-model="form.affectedComponent" /></el-form-item>
        <el-form-item label="版本范围"><el-input v-model="form.affectedVersionRange" /></el-form-item>
        <el-form-item label="排查截止日期">
          <el-date-picker v-model="form.investigateDeadline" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="修复截止日期">
          <el-date-picker v-model="form.fixDeadline" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="适用年度">
          <el-input-number v-model="form.applyYear" :controls="false" :min="2000" :max="2100" style="width: 160px" />
        </el-form-item>
        <el-form-item label="专项批次"><el-input v-model="form.batchLabel" placeholder="如 2024 两高一弱" /></el-form-item>
        <el-form-item v-if="editId" label="台账状态">
          <el-select v-model="form.status" style="width: 100%">
            <el-option v-for="opt in options.statuses" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="排查范围"><el-input v-model="form.investigateScope" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="整改要求"><el-input v-model="form.remediationReq" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="参考链接"><el-input v-model="form.referenceUrl" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="formSaving" @click="handleSaveForm">{{ editId ? '保存' : '创建' }}</el-button>
      </template>
    </el-dialog>

    <!-- 监管漏洞详情与命中抽屉 -->
    <el-drawer v-model="drawerVisible" :title="currentReg ? `监管漏洞 · ${currentReg.regNo}` : '详情'" size="800px">
      <div v-if="currentReg" class="drawer-body">
        <el-descriptions :column="2" border size="small" class="detail-desc">
          <el-descriptions-item label="标题" :span="2">{{ currentReg.title }}</el-descriptions-item>
          <el-descriptions-item label="机构">{{ currentReg.agencyLabel }}</el-descriptions-item>
          <el-descriptions-item label="来源">{{ currentReg.sourceTypeLabel }}</el-descriptions-item>
          <el-descriptions-item label="文号">{{ currentReg.docNo || '-' }}</el-descriptions-item>
          <el-descriptions-item label="通报日期">{{ currentReg.issuedAt || '-' }}</el-descriptions-item>
          <el-descriptions-item label="等级">{{ currentReg.severityLabel || '-' }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ currentReg.statusLabel }}</el-descriptions-item>
          <el-descriptions-item label="CVE">{{ currentReg.cveId || '-' }}</el-descriptions-item>
          <el-descriptions-item label="厂商编号">{{ currentReg.vendorVulnId || '-' }}</el-descriptions-item>
          <el-descriptions-item label="CNVD">{{ currentReg.cnvdId || '-' }}</el-descriptions-item>
          <el-descriptions-item label="CNNVD">{{ currentReg.cnnvdId || '-' }}</el-descriptions-item>
          <el-descriptions-item label="排查截止">{{ currentReg.investigateDeadline || '-' }}</el-descriptions-item>
          <el-descriptions-item label="修复截止">{{ currentReg.fixDeadline || '-' }}</el-descriptions-item>
          <el-descriptions-item label="年度 / 批次" :span="2">{{ [currentReg.applyYear, currentReg.batchLabel].filter(Boolean).join(' · ') || '-' }}</el-descriptions-item>
          <el-descriptions-item label="影响组件" :span="2">
            {{ currentReg.affectedComponent || '-' }}
            <span v-if="currentReg.affectedVersionRange">（{{ currentReg.affectedVersionRange }}）</span>
          </el-descriptions-item>
          <el-descriptions-item label="排查范围" :span="2">{{ currentReg.investigateScope || '-' }}</el-descriptions-item>
          <el-descriptions-item label="整改要求" :span="2">{{ currentReg.remediationReq || '-' }}</el-descriptions-item>
        </el-descriptions>

        <div class="hits-toolbar">
          <h3>已命中资产漏洞</h3>
          <div class="hits-actions">
            <el-button v-if="canManage" size="small" @click="handleRematch">重新匹配</el-button>
            <el-button v-if="canManage" size="small" type="primary" @click="openLinkDialog">手工关联</el-button>
          </div>
        </div>
        <el-table v-loading="hitsLoading" :data="hitRows" stripe border size="small" max-height="420" style="width: 100%">
          <el-table-column label="漏洞" width="88">
            <template #default="{ row }">
              <span v-if="row.deleted">#{{ row.vulnerabilityId }}</span>
              <el-button v-else link type="primary" @click="router.push(`/vulnerabilities/${row.vulnerabilityId}`)">查看</el-button>
            </template>
          </el-table-column>
          <el-table-column prop="vulnTitle" label="标题" min-width="200" show-overflow-tooltip />
          <el-table-column label="级别" width="80">
            <template #default="{ row }">{{ row.vulnSeverity || '-' }}</template>
          </el-table-column>
          <el-table-column label="处置" min-width="110" show-overflow-tooltip>
            <template #default="{ row }">{{ dispositionLabel(row.dispositionStatus) }}</template>
          </el-table-column>
          <el-table-column label="匹配" width="90">
            <template #default="{ row }">{{ row.matchTypeLabel || row.matchType }}</template>
          </el-table-column>
          <el-table-column prop="cveId" label="CVE" min-width="130" show-overflow-tooltip>
            <template #default="{ row }">{{ row.cveId || '-' }}</template>
          </el-table-column>
          <el-table-column label="位置" min-width="140" show-overflow-tooltip>
            <template #default="{ row }">{{ row.location || '-' }}</template>
          </el-table-column>
          <el-table-column v-if="canManage" label="操作" width="72">
            <template #default="{ row }">
              <el-button link type="danger" @click="handleUnlink(row)">解除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div class="pager">
          <el-pagination
            background
            small
            layout="total, prev, pager, next"
            :total="hitsTotal"
            :page-size="HITS_PAGE_SIZE"
            :current-page="hitsPageIndex + 1"
            @current-change="p => { hitsPageIndex = p - 1; loadHits() }"
          />
        </div>
      </div>
    </el-drawer>

    <!-- 手工关联漏洞弹窗 -->
    <el-dialog v-model="linkDialogVisible" title="手工关联资产漏洞" width="420px" destroy-on-close>
      <el-form label-width="90px">
        <el-form-item label="漏洞 ID" required>
          <el-input v-model="linkVulnIdInput" placeholder="输入漏洞编号" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="linkDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="linkSaving" @click="handleManualLink">关联</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.regulatory-page {
  color: var(--el-text-color-primary);
}
.page-card {
  background: var(--bg-elevated);
  border-radius: 8px;
  padding: 16px;
  margin-bottom: 16px;
}
.page-topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
  margin-bottom: 16px;
}
.title-with-help {
  display: flex;
  align-items: center;
  gap: 8px;
}
.title-with-help h1 {
  margin: 0;
  font-size: 20px;
}
.help-btn {
  border: none;
  background: transparent;
  cursor: pointer;
  padding: 4px;
  color: var(--el-text-color-secondary);
  display: inline-flex;
  align-items: center;
}
.help-title {
  font-weight: 600;
  margin: 0 0 6px;
}
.help-note {
  color: var(--el-text-color-secondary);
  margin-bottom: 0;
}
.toolbar-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
}
.filter-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(250px, 1fr));
  column-gap: 16px;
}
.filter-ctl {
  width: 100%;
}
.filter-actions :deep(.el-form-item__content) {
  margin-left: 0 !important;
}
.pager {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
.import-tip {
  margin: 0 0 12px;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}
.import-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}
.import-result {
  margin-top: 12px;
  padding: 10px 12px;
  background: var(--el-fill-color-light);
  border-radius: 6px;
}
.import-result p {
  margin: 0 0 6px;
}
.import-errors {
  margin: 6px 0 0;
  padding-left: 20px;
  font-size: 12px;
  color: var(--el-color-danger);
}
.extract-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}
.hits-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: 16px 0 10px;
}
.hits-toolbar h3 {
  margin: 0;
  font-size: 15px;
}
.hits-actions {
  display: flex;
  gap: 8px;
}
</style>
