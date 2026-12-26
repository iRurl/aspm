<script setup>
import { ref, reactive, computed, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  fetchVulnerability,
  fetchVulnFields,
  fetchVulnerabilityOpLogs,
  fetchVulnerabilityDispositionHistory,
  fetchVulnerabilityWorkflowProgress,
  updateVulnerabilityDisposition,
  deleteVulnerability,
  recalculateVpt
} from '@/api/vuln'
import { fetchBaselines, addBaselineItem } from '@/api/baseline'
import { fetchRegulatoryByVulnerability } from '@/api/regulatory'
import {
  fetchWhitelist,
  createVulnWhitelist,
  uploadWhitelistAttachment,
  downloadWhitelistAttachment
} from '@/api/whitelist'
import { fetchProjects, fetchAppSystems, fetchAppSubsystems } from '@/api/asset'
import { fetchVulnerabilityWorkOrder } from '@/api/workOrder'
import {
  fetchVulnerabilityInterpretation,
  generateVulnerabilityInterpretation,
  acceptAiSuggestion
} from '@/api/ai'
import { useAiFeature } from '@/utils/aiFeature'
import { severityLabel, severityTagType } from '@/utils/severity'
import { getTagStyle } from '@/utils/tagStyle'
import { hasPerm } from '@/stores/auth'
import VulnEditDialog from '@/components/VulnEditDialog.vue'
import HandlerProcessPopover from '@/components/HandlerProcessPopover.vue'

const route = useRoute()
const router = useRouter()
const { aiEnabled } = useAiFeature()

const vulnId = computed(() => Number(route.params.id))

// 核心详情与页面状态
const detail = ref(null)
const loading = ref(false)
const activeTab = ref('basic')
const actionSaving = ref(false)

// 操作审计与处置流程数据
const opLogs = ref([])
const opLogsLoading = ref(false)
const dispositionHistory = ref([])
const workflowProgress = ref(null)
const flowLoading = ref(false)
const workOrder = ref(null)

// VPT 重算与信息编辑抽屉
const vptCalculating = ref(false)
const editDialogVisible = ref(false)
const editVulnId = ref(null)

// 来源扩展字段、资产名称映射与监管命中
const fieldDefs = ref([])
const projects = ref([])
const appSystems = ref([])
const subsystems = ref([])
const regulatoryHits = ref([])
const scaExpanded = ref(['sca'])

// 白名单附件与加白弹窗
const whitelistAttachments = ref([])
const whitelistDialogVisible = ref(false)
const whitelistSaving = ref(false)
const whitelistFiles = ref([])
const whitelistForm = reactive({ expiresAt: '', reason: '' })

// 加入基线弹窗
const baselineOptions = ref([])
const baselineDialogVisible = ref(false)
const baselineSaving = ref(false)
const baselineForm = reactive({ baselineId: undefined, planFixAt: '', planNote: '' })

// AI 解读
const aiInterpretation = ref(null)
const aiGenerating = ref(false)
const aiAccepting = ref(false)
const aiAcceptOptions = reactive({ remediation: true, description: false, impact: false })

// 权限判断（支持多权限任一命中）
function canAny(...perms) {
  return perms.some(perm => hasPerm(perm))
}

const canEdit = computed(() => canAny('vuln.detail.edit', 'vuln.list.edit', 'vuln.list.create'))
const canViewWorkOrder = computed(() => canAny('vuln.workorder', 'vuln.todo'))
const canForceDisposition = computed(() => canAny('vuln.detail.forceDisposition', 'vuln.list.forceDisposition'))
const canDisposition = computed(() => workOrder.value
  ? canForceDisposition.value
  : canAny('vuln.detail.disposition', 'vuln.list.disposition', 'vuln.detail.forceDisposition', 'vuln.list.forceDisposition'))
const canManageBaseline = computed(() => canAny('vuln.detail.baseline', 'vuln.list.baseline', 'vuln.baseline.manage'))
const canManageWhitelist = computed(() => canAny('vuln.detail.whitelist', 'vuln.list.whitelist', 'vuln.whitelist.manage'))
const canDelete = computed(() => canAny('vuln.detail.delete', 'vuln.list.delete'))

const DISPOSITION_LABELS = {
  PENDING: '未处置',
  IN_PROGRESS: '处置中',
  FIXED: '已修复',
  CLOSED: '已关闭',
  FALSE_POSITIVE: '误报',
  ACCEPTED: '风险接受'
}

const INTEL_STATUS_LABELS = {
  PUBLIC: '已公开',
  FIXED: '已修复',
  HAS_POC: '存在 PoC',
  IN_THE_WILD: '在野利用'
}

const DEPENDENCY_SCOPE_LABELS = {
  DIRECT: '直接依赖',
  TRANSITIVE: '传递依赖'
}

const ATTACK_VECTOR_LABELS = {
  N: '网络 (Network)',
  A: '相邻 (Adjacent)',
  L: '本地 (Local)',
  P: '物理 (Physical)'
}

function dispositionLabel(value) {
  return value ? DISPOSITION_LABELS[value] || value : '-'
}

function intelStatusLabel(value) {
  return INTEL_STATUS_LABELS[value] || value
}

function dependencyScopeLabel(value) {
  return DEPENDENCY_SCOPE_LABELS[value] || value
}

function attackVectorLabel(value) {
  return value ? ATTACK_VECTOR_LABELS[value] || value : '-'
}

// 时间格式化，与平台统一格式 YYYY-MM-DD HH:mm:ss
function formatDateTime(value, fallback = '-') {
  if (value == null || value === '') return fallback
  const date = value instanceof Date ? value : new Date(value)
  if (Number.isNaN(date.getTime())) return String(value)
  const pad = num => String(num).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

function isHttpUrl(text) {
  return /^https?:\/\//i.test(text || '')
}

function formatCustomValue(val) {
  if (val == null) return '-'
  if (typeof val === 'string') return val
  try {
    return JSON.stringify(val)
  } catch {
    return String(val)
  }
}

function assetLabel(id, kind) {
  if (id == null) return '-'
  const list = kind === 'project' ? projects.value : kind === 'system' ? appSystems.value : subsystems.value
  const found = list.find(item => item.id === id)
  return found ? `${found.name}（${found.code}）` : String(id)
}

function whitelistText(item) {
  if (!item.whitelistExpiresAt) return '已加白 · 永久'
  const expires = new Date(item.whitelistExpiresAt)
  const now = new Date()
  const todayUtc = Date.UTC(now.getFullYear(), now.getMonth(), now.getDate())
  const expUtc = Date.UTC(expires.getFullYear(), expires.getMonth(), expires.getDate())
  const days = Math.round((expUtc - todayUtc) / 86400000)
  if (days < 0) return `已加白 · ${formatDateTime(item.whitelistExpiresAt)}`
  if (days === 0) return '已加白 · 今天到期'
  return `已加白 · 剩余 ${days} 天`
}

function isSlaOverdue(item) {
  if (item.slaOnHold || !item.slaDueAt || ['CLOSED', 'FALSE_POSITIVE', 'ACCEPTED'].includes(item.dispositionStatus)) {
    return false
  }
  const now = new Date()
  const today = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`
  return item.slaDueAt < today
}

// SCA 组件特征判断：命中任一 SCA 特征时展示开源组件折叠面板并隐藏协议/端口
const isScaLike = computed(() => {
  const t = detail.value
  if (!t) return false
  if (t.scaVuln === true || (t.sourceTypeCode || '').toUpperCase() === 'SCA') return true
  return Boolean(
    t.componentName || t.affectedVersionRange || t.fixedVersion || t.cpe ||
    t.dependencyScope || t.ghsaId || t.osvId || t.publishedAt || t.vulnIntelStatus ||
    t.customFields?.purl || t.customFields?.license || t.customFields?.dependencyPath
  )
})

const fieldKeysSet = computed(() => new Set(fieldDefs.value.map(f => f.fieldKey)))

const customFieldDisplays = computed(() => {
  const custom = detail.value?.customFields || {}
  return fieldDefs.value.map(def => {
    const val = custom[def.fieldKey]
    const empty = val == null || val === ''
    return {
      fieldKey: def.fieldKey,
      label: def.label,
      fieldType: def.fieldType,
      span2: def.fieldType === 'TEXTAREA',
      isUrl: def.fieldType === 'URL',
      display: empty ? '-' : formatCustomValue(val)
    }
  })
})

const extraCustomEntries = computed(() => {
  const custom = detail.value?.customFields
  if (!custom) return []
  return Object.entries(custom).filter(([key, val]) => !fieldKeysSet.value.has(key) && val != null && val !== '')
})

const referenceLines = computed(() => {
  return (detail.value?.referencesText || '').split(/\r?\n/).map(s => s.trim()).filter(Boolean)
})

// 流程阶段与当前步骤索引（排除标记类阶段）
const flowSteps = computed(() => (workflowProgress.value?.stages || []).filter(s => !s.isMark && s.type !== 'MARK'))
const activeStepIndex = computed(() => {
  const idx = flowSteps.value.findIndex(s => s.current)
  return idx >= 0 ? idx : flowSteps.value.filter(s => s.reached).length - 1
})
const currentStageName = computed(() => {
  const current = flowSteps.value.find(s => s.current)
  return current ? current.name : stageName(workflowProgress.value?.currentStageCode || '')
})

function stageName(code) {
  const found = (workflowProgress.value?.stages || []).find(s => s.code === code)
  if (found) return found.name
  return {
    PENDING: '待确认',
    FIXING: '修复中',
    VERIFIED: '已验证',
    CLOSED: '已关闭',
    FALSE_POSITIVE: '误报'
  }[code] || code || '-'
}

function historyTimelineType(item) {
  const code = item.actionCode || ''
  if (code.includes('FALSE_POSITIVE') || code.includes('RISK')) return 'warning'
  if (code === 'FORCE_CLOSE' || item.toStatus === 'CLOSED') return 'success'
  return 'primary'
}

function opTimelineType(item) {
  const title = item.title || ''
  if (!item.success) return 'danger'
  if (title.includes('强制') || title.includes('关闭') || (item.action === 'DISPOSITION' && item.detail?.includes('CLOSED'))) {
    return 'warning'
  }
  return title.includes('误报') || title.includes('风险接受') ? 'primary' : 'success'
}

function formatOpDetail(detailText) {
  return String(detailText)
    .replace(/\bstatus=([A-Z_]+)/g, (_, code) => `状态=${DISPOSITION_LABELS[code] || code}`)
    .replace(/\bvulnId=/g, '漏洞ID=')
    .replace(/\bid=/g, '漏洞ID=')
}

// HTML 转义：用于二次确认弹窗中拼接用户可控文本
function escapeHtml(text) {
  return String(text ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;')
}

async function loadAssetOptions() {
  try {
    const [projectList, systemList, subsystemList] = await Promise.all([
      fetchProjects(),
      fetchAppSystems(),
      fetchAppSubsystems()
    ])
    projects.value = projectList || []
    appSystems.value = systemList || []
    subsystems.value = subsystemList || []
  } catch {
    // 资产下拉加载失败时回退展示原始 ID
  }
}

async function loadDetail() {
  loading.value = true
  try {
    const data = await fetchVulnerability(vulnId.value)
    detail.value = data
    whitelistAttachments.value = []
    if (data.whitelistRuleId) {
      try {
        const wl = await fetchWhitelist(data.whitelistRuleId)
        whitelistAttachments.value = wl?.attachments || []
      } catch {
        whitelistAttachments.value = []
      }
    }
    try {
      fieldDefs.value = await fetchVulnFields(data.sourceTypeCode) || []
    } catch {
      fieldDefs.value = []
    }
    try {
      regulatoryHits.value = await fetchRegulatoryByVulnerability(vulnId.value) || []
    } catch {
      regulatoryHits.value = []
    }
    return true
  } catch (err) {
    detail.value = null
    opLogs.value = []
    dispositionHistory.value = []
    workflowProgress.value = null
    workOrder.value = null
    regulatoryHits.value = []
    aiInterpretation.value = null
    ElMessage.error(err.message)
    return false
  } finally {
    loading.value = false
  }
}

async function loadOpLogs() {
  if (!vulnId.value) return
  opLogsLoading.value = true
  try {
    const res = await fetchVulnerabilityOpLogs(vulnId.value, { page: 0, size: 50 })
    opLogs.value = res.content || []
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    opLogsLoading.value = false
  }
}

async function loadFlowData() {
  if (!vulnId.value) return
  flowLoading.value = true
  try {
    const [history, progress] = await Promise.all([
      fetchVulnerabilityDispositionHistory(vulnId.value),
      fetchVulnerabilityWorkflowProgress(vulnId.value)
    ])
    dispositionHistory.value = history || []
    workflowProgress.value = progress
    try {
      workOrder.value = await fetchVulnerabilityWorkOrder(vulnId.value)
    } catch {
      workOrder.value = null
    }
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    flowLoading.value = false
  }
}

async function loadAllForCurrentRoute() {
  if (await loadDetail()) {
    await Promise.all([loadOpLogs(), loadFlowData()])
  }
}

async function handleRecalculateVpt() {
  if (!vulnId.value) return
  vptCalculating.value = true
  try {
    const res = await recalculateVpt({ scope: 'VULN', id: vulnId.value })
    ElMessage.success(`已提交计算 #${res.runId}，稍后刷新可看到分数`)
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    vptCalculating.value = false
  }
}

function openEditDrawer() {
  editVulnId.value = vulnId.value
  editDialogVisible.value = true
}

async function handleEditSaved(saved) {
  detail.value = saved
  await loadAllForCurrentRoute()
}

async function handleDelete() {
  if (!detail.value) return
  try {
    await ElMessageBox.confirm(
      `确认删除漏洞「${detail.value.title}」？删除后列表不可见；若存在活跃工单须先结束工单。`,
      '删除确认',
      { type: 'warning' }
    )
  } catch {
    return
  }
  actionSaving.value = true
  try {
    await deleteVulnerability(vulnId.value)
    ElMessage.success('已删除')
    router.push('/vulnerabilities')
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    actionSaving.value = false
  }
}

async function confirmDisposition(payload, actionLabel, type = 'warning') {
  if (!detail.value || actionSaving.value) return
  const currentStatus = dispositionLabel(detail.value.dispositionStatus)
  const isFalsePositive = payload.markFalsePositive || payload.dispositionStatus === 'FALSE_POSITIVE'
  const isRiskAccepted = payload.markRiskAccepted || payload.dispositionStatus === 'ACCEPTED'
  const isForce = Boolean(payload.forceClose)
  const targetLabel = isFalsePositive || isRiskAccepted ? '已关闭' : dispositionLabel(payload.dispositionStatus)
  const tip = isForce
    ? '此操作为强制关闭，将直接终结当前处置流程，且不可轻易恢复。'
    : isFalsePositive
      ? '误报是标记：确认后将打上「误报」标记，并关闭该漏洞（处置状态变为已关闭）。'
      : isRiskAccepted
        ? '风险接受是标记：确认后将打上「风险接受」标记，并关闭该漏洞。'
        : `确认将处置状态从「${currentStatus}」变更为「${targetLabel}」。`

  const html = `<div style="line-height:1.6">
    <p><b>操作：</b>${escapeHtml(actionLabel)}</p>
    <p><b>漏洞：</b>#${vulnId.value} ${escapeHtml(detail.value.title)}</p>
    <p><b>当前状态：</b>${escapeHtml(currentStatus)} → <b>目标状态：</b>${escapeHtml(targetLabel)}${isFalsePositive ? ' + 误报标记' : ''}${isRiskAccepted ? ' + 风险接受标记' : ''}</p>
    <p style="color:${isForce || isFalsePositive || isRiskAccepted ? '#b91c1c' : '#6b7280'};margin-top:8px">${escapeHtml(tip)}</p>
    <p>是否继续？</p>
  </div>`
  try {
    await ElMessageBox.confirm(html, '二次确认', {
      confirmButtonText: '确认执行',
      cancelButtonText: '取消',
      type,
      dangerouslyUseHTMLString: true,
      distinguishCancelAndClose: true
    })
  } catch {
    return
  }
  actionSaving.value = true
  try {
    const updated = await updateVulnerabilityDisposition(vulnId.value, payload)
    detail.value = await fetchVulnerability(vulnId.value).catch(() => updated)
    ElMessage.success(`${actionLabel}成功`)
    await Promise.all([loadOpLogs(), loadFlowData()])
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    actionSaving.value = false
  }
}

// 加入基线
async function openBaselineDialog() {
  baselineForm.baselineId = undefined
  baselineForm.planFixAt = ''
  baselineForm.planNote = ''
  try {
    const res = await fetchBaselines({ status: 'ACTIVE', size: 100 })
    baselineOptions.value = res.content || []
    if (!baselineOptions.value.length) {
      ElMessage.warning('暂无生效中基线')
      return
    }
    baselineDialogVisible.value = true
  } catch (err) {
    ElMessage.error(err.message)
  }
}

async function handleAddBaseline() {
  if (!baselineForm.baselineId) {
    ElMessage.warning('请选择基线')
    return
  }
  baselineSaving.value = true
  try {
    await addBaselineItem(baselineForm.baselineId, {
      vulnerabilityId: vulnId.value,
      planFixAt: baselineForm.planFixAt || undefined,
      planNote: baselineForm.planNote || undefined
    })
    ElMessage.success('已加入基线')
    baselineDialogVisible.value = false
    await loadDetail()
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    baselineSaving.value = false
  }
}

// 加白与证明材料
function openWhitelistDialog() {
  whitelistForm.expiresAt = ''
  whitelistForm.reason = ''
  whitelistFiles.value = []
  whitelistDialogVisible.value = true
}

function onWhitelistFilesChange(event) {
  const input = event.target
  whitelistFiles.value = input.files ? [...input.files] : []
}

async function handleDownloadWhitelistAttachment(attachment) {
  if (!detail.value?.whitelistRuleId) return
  try {
    await downloadWhitelistAttachment(detail.value.whitelistRuleId, attachment)
  } catch (err) {
    ElMessage.error(err.message)
  }
}

async function handleCreateWhitelist() {
  if (!whitelistForm.reason.trim()) {
    ElMessage.warning('请填写加白原因')
    return
  }
  whitelistSaving.value = true
  try {
    const created = await createVulnWhitelist(vulnId.value, {
      reason: whitelistForm.reason.trim(),
      expiresAt: whitelistForm.expiresAt || null
    })
    if (whitelistFiles.value.length && created?.id) {
      try {
        for (const file of whitelistFiles.value) {
          await uploadWhitelistAttachment(created.id, file)
        }
      } catch (uploadErr) {
        ElMessage.warning(`已加白。证明材料没传上：${uploadErr.message}。可在白名单里补传。`)
        whitelistDialogVisible.value = false
        await loadDetail()
        return
      }
    }
    ElMessage.success('已加白')
    whitelistDialogVisible.value = false
    await loadDetail()
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    whitelistSaving.value = false
  }
}

// AI 解读加载、生成与采纳
async function loadAiInterpretation() {
  if (!aiEnabled.value || !vulnId.value) return
  try {
    const res = await fetchVulnerabilityInterpretation(vulnId.value)
    if (res && typeof res === 'object' && 'id' in res) aiInterpretation.value = res
  } catch {
    // 未生成过解读时静默处理
  }
}

async function handleGenerateAi() {
  aiGenerating.value = true
  try {
    aiInterpretation.value = await generateVulnerabilityInterpretation(vulnId.value)
    ElMessage.success('已生成解读')
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    aiGenerating.value = false
  }
}

async function handleAcceptAi() {
  if (!aiInterpretation.value) return
  if (!aiAcceptOptions.remediation && !aiAcceptOptions.description && !aiAcceptOptions.impact) {
    ElMessage.warning('请至少勾选一项写入字段')
    return
  }
  try {
    await ElMessageBox.confirm('将把勾选内容写入本条漏洞，不会改变处置状态。确认？', '采纳解读', { type: 'warning' })
  } catch {
    return
  }
  aiAccepting.value = true
  try {
    aiInterpretation.value = await acceptAiSuggestion(aiInterpretation.value.id, {
      applyRemediation: aiAcceptOptions.remediation,
      applyDescription: aiAcceptOptions.description,
      applyImpact: aiAcceptOptions.impact
    })
    await loadDetail()
    ElMessage.success('已写入，请在基本信息中核对')
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    aiAccepting.value = false
  }
}

onMounted(async () => {
  await loadAssetOptions()
  await loadAllForCurrentRoute()
})

watch(() => route.params.id, (val, oldVal) => {
  if (val && val !== oldVal) loadAllForCurrentRoute()
})

watch(activeTab, tab => {
  if (tab === 'ai' && aiEnabled.value && !aiInterpretation.value) loadAiInterpretation()
})
</script>

<template>
  <div class="vuln-detail-page">
    <div class="page-card topbar-card">
      <div class="detail-topbar">
        <div class="detail-topbar-left">
          <el-button class="back-btn" text @click="router.push('/vulnerabilities')">
            <span class="back-arrow">←</span> 返回列表
          </el-button>
          <div class="detail-title-block">
            <div class="detail-title-row">
              <h1>漏洞详情</h1>
              <span class="detail-id">#{{ vulnId }}</span>
              <template v-if="detail">
                <el-tag :type="severityTagType(detail.severityLevel)" size="small" effect="dark">
                  {{ severityLabel(detail.severityLevel) }}
                </el-tag>
                <HandlerProcessPopover
                  :logs="workOrder?.handlerLogs"
                  :current-handler-name="workOrder?.currentHandlerName || workOrder?.assigneeName"
                  :process-handlers="workOrder?.processHandlers"
                >
                  <el-tag type="info" size="small" effect="plain">{{ dispositionLabel(detail.dispositionStatus) }}</el-tag>
                </HandlerProcessPopover>
                <el-tag v-if="detail.falsePositiveMark" type="warning" size="small">误报</el-tag>
                <el-tag v-if="detail.riskAcceptedMark" type="warning" size="small" effect="plain">风险接受</el-tag>
                <el-tag v-if="detail.inBaseline" type="success" size="small" effect="plain">基线</el-tag>
                <el-tag v-if="detail.whitelisted" :type="detail.whitelistExpiresAt ? 'warning' : 'info'" size="small" effect="plain">
                  {{ whitelistText(detail) }}
                </el-tag>
                <el-button
                  v-for="att in whitelistAttachments"
                  :key="att.id"
                  link
                  type="primary"
                  @click="handleDownloadWhitelistAttachment(att)"
                >{{ att.fileName }}</el-button>
                <el-tag v-if="detail.regulatory" type="danger" size="small" effect="plain">监管漏洞</el-tag>
              </template>
            </div>
          </div>
        </div>

        <div v-if="detail" class="toolbar-actions">
          <el-button v-if="canEdit" :loading="actionSaving" @click="openEditDrawer">修改信息</el-button>
          <el-button v-if="workOrder && canViewWorkOrder" type="primary" @click="router.push(`/work-orders/${workOrder.id}`)">工单办理</el-button>
          <template v-if="canDisposition">
            <el-button
              v-if="detail.dispositionStatus === 'PENDING'"
              type="primary"
              @click="confirmDisposition({ dispositionStatus: 'IN_PROGRESS' }, '发起整改')"
            >发起整改</el-button>
            <el-button
              v-if="detail.dispositionStatus === 'IN_PROGRESS'"
              type="primary"
              @click="confirmDisposition({ dispositionStatus: 'FIXED' }, '推进为已修复')"
            >推进（已修复）</el-button>
            <el-button
              v-if="detail.dispositionStatus === 'FIXED'"
              type="success"
              @click="confirmDisposition({ dispositionStatus: 'CLOSED' }, '关闭漏洞')"
            >关闭</el-button>
            <el-button
              v-if="!detail.falsePositiveMark"
              @click="confirmDisposition({ dispositionStatus: 'FALSE_POSITIVE', markFalsePositive: true }, '标记误报', 'warning')"
            >标误报</el-button>
            <el-button
              v-if="!detail.riskAcceptedMark"
              @click="confirmDisposition({ dispositionStatus: 'ACCEPTED', markRiskAccepted: true }, '风险接受', 'warning')"
            >风险接受</el-button>
            <el-button v-if="canManageBaseline && !detail.inBaseline" @click="openBaselineDialog">加入基线</el-button>
            <el-button v-if="canManageWhitelist && !detail.whitelisted" @click="openWhitelistDialog">加白</el-button>
            <el-button
              v-if="canForceDisposition && detail.dispositionStatus !== 'CLOSED'"
              type="danger"
              plain
              @click="confirmDisposition({ dispositionStatus: 'CLOSED', forceClose: true }, '强制关闭', 'error')"
            >强制关闭</el-button>
          </template>
          <el-button v-if="canDelete" type="danger" plain :loading="actionSaving" @click="handleDelete">删除</el-button>
        </div>
      </div>
    </div>

    <div class="detail-body">
      <div v-loading="loading" class="page-card detail-card">
        <el-empty v-if="!loading && !detail" description="漏洞不存在，或当前账号无权查看" />
        <div v-else-if="detail" class="detail-tabs-wrap">
          <el-popover placement="bottom-end" trigger="hover" :width="440" :show-after="120">
            <template #reference>
              <button type="button" :class="['vpt-badge', detail.vptLevel ? `is-${detail.vptLevel}` : 'is-none']">
                <span class="vpt-badge-kicker">处置优先级</span>
                <span class="vpt-badge-level">{{ detail.vptLevel || '未计算' }}</span>
                <span v-if="detail.vptScore != null" class="vpt-badge-score">{{ detail.vptScore }}</span>
                <span v-if="detail.slaDueAt" class="vpt-badge-due">{{ detail.slaDueAt }}</span>
              </button>
            </template>
            <div class="vpt-pop">
              <div class="vpt-pop-title">得分明细</div>
              <table v-if="detail.vptFactors?.length" class="vpt-pop-table">
                <thead>
                  <tr><th>因子</th><th>取值</th><th>分值</th></tr>
                </thead>
                <tbody>
                  <tr v-for="factor in detail.vptFactors" :key="factor.code">
                    <td>{{ factor.label }}</td>
                    <td>{{ factor.input }}</td>
                    <td>{{ factor.points }}</td>
                  </tr>
                </tbody>
              </table>
              <p v-else class="vpt-pop-empty">还没有得分明细</p>
              <div class="vpt-pop-foot">
                <span v-if="detail.vptCalculatedAt">计算于 {{ formatDateTime(detail.vptCalculatedAt) }}</span>
                <span v-if="detail.slaDueAt">时限 {{ detail.slaDueAt }}</span>
                <el-button link type="primary" :loading="vptCalculating" @click="handleRecalculateVpt">重新计算</el-button>
              </div>
            </div>
          </el-popover>

          <el-tabs v-model="activeTab" class="detail-tabs">
            <!-- 基本信息 -->
            <el-tab-pane label="基本信息" name="basic">
              <el-descriptions :column="2" border class="detail-basic-desc" label-width="132px">
                <el-descriptions-item label="标题" :span="2">{{ detail.title }}</el-descriptions-item>
                <el-descriptions-item label="严重级别">
                  <el-tag :type="severityTagType(detail.severityLevel)">{{ severityLabel(detail.severityLevel) }}</el-tag>
                </el-descriptions-item>
                <el-descriptions-item label="处置时限">
                  <el-tag v-if="detail.slaOnHold" type="warning" size="small">挂起</el-tag>
                  <template v-else-if="detail.slaDueOriginal && detail.slaDueOriginal !== detail.slaDueAt">
                    <span>原 {{ detail.slaDueOriginal }}</span>
                    <el-tag type="warning" size="small" style="margin-left: 6px">因挂起顺延至 {{ detail.slaDueAt }}</el-tag>
                  </template>
                  <el-tag v-else-if="detail.slaDueAt && isSlaOverdue(detail)" type="danger" size="small">{{ detail.slaDueAt }}</el-tag>
                  <span v-else>{{ detail.slaDueAt || '未计算' }}</span>
                </el-descriptions-item>
                <el-descriptions-item label="处置状态">
                  <div class="status-cell">
                    <HandlerProcessPopover
                      :logs="workOrder?.handlerLogs"
                      :current-handler-name="workOrder?.currentHandlerName || workOrder?.assigneeName"
                      :process-handlers="workOrder?.processHandlers"
                    >
                      <el-tag type="info">{{ dispositionLabel(detail.dispositionStatus) }}</el-tag>
                    </HandlerProcessPopover>
                    <el-tag v-if="detail.falsePositiveMark" type="warning" size="small">误报标记</el-tag>
                    <el-tag v-if="detail.riskAcceptedMark" type="warning" size="small" effect="plain">风险接受标记</el-tag>
                  </div>
                </el-descriptions-item>
                <el-descriptions-item label="CVSS 评分">{{ detail.cvssScore != null ? detail.cvssScore : '-' }}</el-descriptions-item>
                <el-descriptions-item label="CWE">{{ detail.cweId || '-' }}</el-descriptions-item>
                <el-descriptions-item label="CVE">{{ detail.cveId || '-' }}</el-descriptions-item>
                <el-descriptions-item label="漏洞编号">{{ detail.vulnNo || detail.id }}</el-descriptions-item>
                <el-descriptions-item label="监管漏洞" :span="2">
                  <div v-if="regulatoryHits.length" class="reg-hits">
                    <el-tag
                      v-for="item in regulatoryHits"
                      :key="item.id"
                      type="danger"
                      effect="plain"
                      class="reg-hit-tag"
                      @click="router.push(`/vulnerabilities/regulatory?id=${item.regulatoryId}`)"
                    >{{ item.regNo }} · {{ item.agencyLabel || item.agency }}<template v-if="item.fixDeadline"> · 修复截止 {{ item.fixDeadline }}</template></el-tag>
                  </div>
                  <span v-else>{{ detail.regulatory ? '是' : '-' }}</span>
                </el-descriptions-item>
                <el-descriptions-item label="标签" :span="2">
                  <template v-if="detail.tags?.length">
                    <el-tag
                      v-for="tag in detail.tags"
                      :key="tag.id"
                      size="small"
                      effect="plain"
                      class="custom-tag"
                      :style="getTagStyle(tag.color)"
                    >{{ tag.name }}</el-tag>
                  </template>
                  <span v-else>-</span>
                </el-descriptions-item>
                <el-descriptions-item label="漏洞类型">{{ detail.vulnType || '-' }}</el-descriptions-item>
                <el-descriptions-item label="受影响组件">{{ detail.componentName || detail.affectedComponent || '-' }}</el-descriptions-item>
                <el-descriptions-item label="发现位置" :span="2">{{ detail.location || '-' }}</el-descriptions-item>
                <el-descriptions-item v-if="!isScaLike" label="协议 / 方法 / 端口">
                  {{ [detail.protocol, detail.requestMethod, detail.port != null ? String(detail.port) : null].filter(Boolean).join(' / ') || '-' }}
                </el-descriptions-item>
                <el-descriptions-item label="指纹">{{ detail.fingerprint || '-' }}</el-descriptions-item>
                <el-descriptions-item label="工具实例">{{ detail.toolInstanceId || '-' }}</el-descriptions-item>
                <el-descriptions-item label="外部 ID">{{ detail.externalId || '-' }}</el-descriptions-item>
                <el-descriptions-item label="项目资产">{{ assetLabel(detail.projectAssetId, 'project') }}</el-descriptions-item>
                <el-descriptions-item label="应用系统">{{ assetLabel(detail.appSystemId, 'system') }}</el-descriptions-item>
                <el-descriptions-item label="系统模块">{{ assetLabel(detail.appSubsystemId, 'subsystem') }}</el-descriptions-item>
                <el-descriptions-item label="发现时间">{{ formatDateTime(detail.discoveredAt, '-') }}</el-descriptions-item>
                <el-descriptions-item label="创建时间">{{ formatDateTime(detail.createdAt, '-') }}</el-descriptions-item>
                <el-descriptions-item label="更新时间">{{ formatDateTime(detail.updatedAt, '-') }}</el-descriptions-item>
                <el-descriptions-item label="关闭时间">{{ formatDateTime(detail.closedAt, '-') }}</el-descriptions-item>
              </el-descriptions>

              <!-- 开源组件（SCA）信息 -->
              <el-collapse v-if="isScaLike" v-model="scaExpanded" class="sca-collapse">
                <el-collapse-item name="sca" title="开源组件信息">
                  <h4 class="sca-block-title">标识</h4>
                  <el-descriptions :column="2" border class="detail-basic-desc" label-width="132px">
                    <el-descriptions-item label="CVE">{{ detail.cveId || '-' }}</el-descriptions-item>
                    <el-descriptions-item label="GHSA">{{ detail.ghsaId || '-' }}</el-descriptions-item>
                    <el-descriptions-item label="OSV">{{ detail.osvId || '-' }}</el-descriptions-item>
                    <el-descriptions-item label="披露时间">{{ formatDateTime(detail.publishedAt, '-') }}</el-descriptions-item>
                    <el-descriptions-item label="情报状态" :span="2">
                      <el-tag v-if="detail.vulnIntelStatus" type="warning" effect="plain">{{ intelStatusLabel(detail.vulnIntelStatus) }}</el-tag>
                      <span v-else>-</span>
                    </el-descriptions-item>
                  </el-descriptions>
                  <h4 class="sca-block-title">定位</h4>
                  <el-descriptions :column="2" border class="detail-basic-desc" label-width="132px">
                    <el-descriptions-item label="组件名称" :span="2">{{ detail.componentName || detail.affectedComponent || '-' }}</el-descriptions-item>
                    <el-descriptions-item label="受影响版本范围" :span="2">{{ detail.affectedVersionRange || '-' }}</el-descriptions-item>
                    <el-descriptions-item label="修复版本">{{ detail.fixedVersion || '-' }}</el-descriptions-item>
                    <el-descriptions-item label="依赖层级">
                      <el-tag v-if="detail.dependencyScope" size="small">{{ dependencyScopeLabel(detail.dependencyScope) }}</el-tag>
                      <span v-else>-</span>
                    </el-descriptions-item>
                    <el-descriptions-item label="CPE" :span="2"><span class="mono wrap">{{ detail.cpe || '-' }}</span></el-descriptions-item>
                  </el-descriptions>
                  <h4 class="sca-block-title">技术补充</h4>
                  <el-descriptions :column="2" border class="detail-basic-desc" label-width="132px">
                    <el-descriptions-item label="攻击向量">{{ attackVectorLabel(detail.attackVector) }}</el-descriptions-item>
                    <el-descriptions-item label="CWE">{{ detail.cweId || '-' }}</el-descriptions-item>
                  </el-descriptions>
                </el-collapse-item>
              </el-collapse>

              <!-- 来源扩展字段 -->
              <template v-if="customFieldDisplays.length || extraCustomEntries.length">
                <h3 class="section-title">来源扩展字段</h3>
                <el-descriptions :column="2" border class="detail-basic-desc" label-width="132px">
                  <el-descriptions-item v-for="item in customFieldDisplays" :key="item.fieldKey" :label="item.label" :span="item.span2 ? 2 : 1">
                    <a v-if="item.isUrl && isHttpUrl(item.display)" :href="item.display" target="_blank" rel="noopener noreferrer">{{ item.display }}</a>
                    <span v-else-if="item.span2" class="text-block pre" style="margin: 0">{{ item.display }}</span>
                    <span v-else>{{ item.display }}</span>
                  </el-descriptions-item>
                  <el-descriptions-item v-for="[key, val] in extraCustomEntries" :key="key" :label="key" :span="2">
                    <span class="mono wrap">{{ formatCustomValue(val) }}</span>
                  </el-descriptions-item>
                </el-descriptions>
              </template>

              <h3 class="section-title">CVSS 向量</h3>
              <div class="text-block mono">{{ detail.cvssVector || '-' }}</div>
              <h3 class="section-title">漏洞描述</h3>
              <div class="text-block pre">{{ detail.description || '-' }}</div>
              <h3 class="section-title">影响分析</h3>
              <div class="text-block pre">{{ detail.impact || '-' }}</div>
              <h3 class="section-title">复现 / 证据</h3>
              <div class="text-block pre">{{ detail.evidence || '-' }}</div>
              <h3 class="section-title">修复建议</h3>
              <div class="text-block pre">{{ detail.remediation || '-' }}</div>
              <h3 class="section-title">参考链接</h3>
              <div class="text-block">
                <template v-if="referenceLines.length">
                  <div v-for="(refUrl, idx) in referenceLines" :key="idx" class="ref-line">
                    <a v-if="isHttpUrl(refUrl)" :href="refUrl" target="_blank" rel="noopener noreferrer">{{ refUrl }}</a>
                    <span v-else>{{ refUrl }}</span>
                  </div>
                </template>
                <span v-else>-</span>
              </div>
            </el-tab-pane>

            <!-- AI 解读 -->
            <el-tab-pane v-if="aiEnabled" label="AI解读" name="ai">
              <el-alert
                type="warning"
                show-icon
                :closable="false"
                title="解读只是建议。采纳后仅写入描述 / 影响 / 修复建议，不会改处置状态、误报或风险接受。"
                style="margin-bottom: 12px"
              />
              <div class="tab-toolbar ai-toolbar">
                <el-tag v-if="aiInterpretation?.model" size="small" effect="plain">{{ aiInterpretation.model }}</el-tag>
                <el-tag v-if="aiInterpretation?.status === 'ACCEPTED'" type="success" size="small">已采纳</el-tag>
                <el-button type="primary" :loading="aiGenerating" @click="handleGenerateAi">生成解读</el-button>
              </div>
              <el-empty v-if="!aiGenerating && !aiInterpretation?.result" description="点击「生成解读」整理本条漏洞的风险与修复建议" />
              <div v-else-if="aiInterpretation?.result" class="ai-result">
                <h3 class="section-title">漏洞概述</h3>
                <div class="text-block pre">{{ aiInterpretation.result.summary || '-' }}</div>
                <h3 class="section-title">业务影响分析</h3>
                <div class="text-block pre">{{ aiInterpretation.result.risk || '-' }}</div>
                <h3 class="section-title">处理建议</h3>
                <div class="text-block pre">{{ aiInterpretation.result.howToFix || '-' }}</div>
                <h3 class="section-title">是否误报（仅供核对）</h3>
                <div class="text-block pre">{{ aiInterpretation.result.falsePositiveHint || '-' }}</div>
                <h3 class="section-title">可转交研发/运维的清单</h3>
                <div class="text-block pre">{{ aiInterpretation.result.remediationDraft || '-' }}</div>

                <div v-if="canEdit && aiInterpretation.status === 'PENDING'" class="ai-accept">
                  <el-checkbox v-model="aiAcceptOptions.remediation">写入修复建议</el-checkbox>
                  <el-checkbox v-model="aiAcceptOptions.description">用漏洞概述覆盖漏洞描述</el-checkbox>
                  <el-checkbox v-model="aiAcceptOptions.impact">用业务影响分析覆盖影响分析</el-checkbox>
                  <el-button type="primary" :loading="aiAccepting" @click="handleAcceptAi">采纳并写入</el-button>
                </div>
              </div>
            </el-tab-pane>

            <!-- 处置流程与过程 -->
            <el-tab-pane label="处置流程与过程" name="flow">
              <div class="tab-toolbar">
                <el-button link type="primary" :loading="flowLoading" @click="loadFlowData">刷新</el-button>
              </div>
              <div v-loading="flowLoading">
                <div v-if="workOrder" class="wo-card">
                  <div class="wo-card-main">
                    <div class="wo-card-title">
                      工单 {{ workOrder.ticketNo }}
                      <el-tag size="small" effect="plain">{{ workOrder.currentStageName || workOrder.currentStageCode }}</el-tag>
                    </div>
                    <div class="wo-card-meta">
                      当前处理人：{{ workOrder.currentHandlerName || workOrder.assigneeName || '-' }}
                      <span v-if="workOrder.pendingApprovalId"> · 待审批</span>
                    </div>
                  </div>
                  <el-button type="primary" @click="router.push(`/work-orders/${workOrder.id}`)">办理</el-button>
                </div>

                <div v-if="workflowProgress" class="flow-meta">
                  <span>流程：{{ workflowProgress.workflowName || '未配置' }}</span>
                  <span v-if="workflowProgress.versionNo != null">版本 v{{ workflowProgress.versionNo }}</span>
                  <span>当前阶段：{{ currentStageName }}</span>
                </div>

                <el-steps v-if="flowSteps.length" :active="activeStepIndex" finish-status="success" align-center class="flow-steps">
                  <el-step v-for="s in flowSteps" :key="s.code" :title="s.name" :description="s.current ? '当前' : s.reached ? '已完成' : '未到达'" />
                </el-steps>

                <div v-if="detail.falsePositiveMark || detail.riskAcceptedMark" class="mark-row">
                  <el-tag v-if="detail.falsePositiveMark" type="warning">已标记误报（处置状态为已关闭）</el-tag>
                  <el-tag v-if="detail.riskAcceptedMark" type="warning" effect="plain">已标记风险接受（处置状态为已关闭）</el-tag>
                </div>

                <h4 class="sub-title">处置过程记录</h4>
                <el-timeline v-if="dispositionHistory.length">
                  <el-timeline-item
                    v-for="item in dispositionHistory"
                    :key="item.id"
                    :timestamp="formatDateTime(item.createdAt)"
                    placement="top"
                    :type="historyTimelineType(item)"
                  >
                    <div class="log-item">
                      <div class="log-item-main">
                        <span class="log-item-title">{{ item.actionTitle }}</span>
                        <el-tag size="small" effect="plain">{{ dispositionLabel(item.fromStatus || '') }} → {{ dispositionLabel(item.toStatus) }}</el-tag>
                        <el-tag v-if="item.falsePositiveMark" size="small" type="warning">误报</el-tag>
                        <el-tag v-if="item.riskAcceptedMark" size="small" type="warning" effect="plain">风险接受</el-tag>
                      </div>
                      <div class="log-item-meta">
                        <span>操作人：{{ item.operatorUsername || '-' }}</span>
                        <span v-if="item.workflowStageCode">流程阶段：{{ stageName(item.workflowStageCode) }}</span>
                      </div>
                      <div v-if="item.remark" class="log-item-detail">备注：{{ item.remark }}</div>
                    </div>
                  </el-timeline-item>
                </el-timeline>
                <el-empty v-else description="暂无记录" :image-size="64" />
              </div>
            </el-tab-pane>
          </el-tabs>
        </div>
      </div>

      <!-- 操作审计 -->
      <div v-if="detail" class="page-card log-card">
        <div class="log-header">
          <h3 class="log-title">操作审计</h3>
          <el-button link type="primary" :loading="opLogsLoading" @click="loadOpLogs">刷新</el-button>
        </div>
        <el-empty v-if="!opLogsLoading && !opLogs.length" description="暂无记录" />
        <el-timeline v-else v-loading="opLogsLoading">
          <el-timeline-item
            v-for="item in opLogs"
            :key="item.id"
            :timestamp="formatDateTime(item.createdAt)"
            placement="top"
            :type="opTimelineType(item)"
          >
            <div class="log-item">
              <div class="log-item-main">
                <span class="log-item-title">{{ item.title }}</span>
                <el-tag size="small" effect="plain" :type="item.success ? 'success' : 'danger'">{{ item.success ? '成功' : '失败' }}</el-tag>
              </div>
              <div class="log-item-meta">
                <span>操作人：{{ item.operatorUsername || '-' }}</span>
                <span v-if="item.clientIp">IP：{{ item.clientIp }}</span>
              </div>
              <div v-if="item.detail" class="log-item-detail">{{ formatOpDetail(item.detail) }}</div>
            </div>
          </el-timeline-item>
        </el-timeline>
      </div>
    </div>

    <!-- 漏洞编辑抽屉 -->
    <VulnEditDialog v-model:visible="editDialogVisible" :vuln-id="editVulnId" @saved="handleEditSaved" />

    <!-- 加入基线弹窗 -->
    <el-dialog v-model="baselineDialogVisible" title="加入基线" width="460px" destroy-on-close>
      <el-form label-width="100px">
        <el-form-item label="基线" required>
          <el-select v-model="baselineForm.baselineId" filterable placeholder="选择生效中基线" style="width: 100%">
            <el-option v-for="b in baselineOptions" :key="b.id" :label="`${b.name} (#${b.id})`" :value="b.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="计划修复日">
          <el-date-picker v-model="baselineForm.planFixAt" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="计划说明">
          <el-input v-model="baselineForm.planNote" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="baselineDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="baselineSaving" @click="handleAddBaseline">确认</el-button>
      </template>
    </el-dialog>

    <!-- 漏洞加白弹窗 -->
    <el-dialog v-model="whitelistDialogVisible" title="漏洞加白" width="520px" destroy-on-close>
      <el-form label-width="100px">
        <el-form-item v-if="detail" label="漏洞概要">
          <div class="vuln-preview">
            <div><strong>#{{ detail.id }}</strong> {{ detail.title || '-' }}</div>
            <div class="vuln-preview-meta">
              级别 {{ severityLabel(detail.severityLevel) }} · {{ dispositionLabel(detail.dispositionStatus) }}
              <template v-if="detail.vendorVulnId"> · {{ detail.vendorVulnId }}</template>
              <template v-if="detail.cveId"> · {{ detail.cveId }}</template>
            </div>
            <div v-if="detail.location" class="vuln-preview-meta">位置：{{ detail.location }}</div>
          </div>
        </el-form-item>
        <el-form-item label="到期时间">
          <el-date-picker
            v-model="whitelistForm.expiresAt"
            type="datetime"
            value-format="YYYY-MM-DD HH:mm:ss"
            placeholder="留空=永久（需权限）"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="原因" required>
          <el-input v-model="whitelistForm.reason" type="textarea" :rows="3" />
        </el-form-item>
        <el-form-item label="证明材料">
          <input type="file" multiple @change="onWhitelistFilesChange">
          <p class="field-hint">可不传。单个不超过 20MB。</p>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="whitelistDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="whitelistSaving" @click="handleCreateWhitelist">确认</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.vuln-detail-page {
  color: var(--el-text-color-primary);
}
.page-card {
  background: var(--bg-elevated);
  border-radius: 8px;
  padding: 16px;
}
.topbar-card {
  margin-bottom: 16px;
}
.detail-topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
}
.detail-topbar-left {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}
.back-btn {
  padding-left: 0;
}
.back-arrow {
  margin-right: 4px;
}
.detail-title-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}
.detail-title-row h1 {
  margin: 0;
  font-size: 20px;
}
.detail-id {
  color: var(--el-text-color-secondary);
  font-size: 14px;
}
.toolbar-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}
.toolbar-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}
.detail-body {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.detail-tabs-wrap {
  position: relative;
}
.vpt-badge {
  position: absolute;
  right: 0;
  top: 0;
  z-index: 2;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 10px;
  border-radius: 6px;
  border: 1px solid var(--el-border-color-light);
  background: var(--el-fill-color-lighter);
  cursor: pointer;
  color: var(--el-text-color-primary);
}
.vpt-badge.is-CRITICAL,
.vpt-badge.is-HIGH {
  background: var(--el-color-danger-light-9);
  border-color: var(--el-color-danger-light-5);
  color: var(--el-color-danger);
}
.vpt-badge.is-MEDIUM {
  background: var(--el-color-warning-light-9);
  border-color: var(--el-color-warning-light-5);
  color: var(--el-color-warning-dark-2);
}
.vpt-badge.is-LOW {
  background: var(--el-color-success-light-9);
  border-color: var(--el-color-success-light-5);
  color: var(--el-color-success-dark-2);
}
.vpt-badge-kicker {
  font-size: 12px;
  opacity: 0.85;
}
.vpt-badge-level {
  font-weight: 700;
}
.vpt-badge-score {
  font-weight: 600;
}
.vpt-badge-due {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.detail-tabs :deep(.el-tabs__nav-wrap) {
  padding-right: 210px;
}
.vpt-pop-title {
  font-weight: 600;
  margin-bottom: 8px;
}
.vpt-pop-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 12px;
}
.vpt-pop-table th,
.vpt-pop-table td {
  text-align: left;
  padding: 6px 8px;
  border-bottom: 1px solid var(--el-border-color-lighter);
}
.vpt-pop-empty {
  color: var(--el-text-color-secondary);
  font-size: 13px;
}
.vpt-pop-foot {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 10px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.status-cell {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}
.reg-hits {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.reg-hit-tag {
  cursor: pointer;
}
.custom-tag {
  margin-right: 6px;
  margin-bottom: 4px;
}
.sca-collapse {
  margin-top: 16px;
}
.sca-block-title {
  margin: 10px 0 8px;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}
.section-title {
  margin: 18px 0 8px;
  font-size: 14px;
  font-weight: 600;
}
.text-block {
  line-height: 1.7;
  color: var(--el-text-color-primary);
  background: var(--el-fill-color-light);
  border-radius: 6px;
  padding: 10px 12px;
}
.text-block.pre {
  white-space: pre-wrap;
  word-break: break-word;
}
.mono {
  font-family: monospace;
}
.wrap {
  word-break: break-all;
}
.ref-line + .ref-line {
  margin-top: 4px;
}
.tab-toolbar {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  margin-bottom: 8px;
}
.ai-toolbar {
  justify-content: flex-start;
  gap: 8px;
}
.ai-accept {
  margin-top: 14px;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}
.wo-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 14px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
  margin-bottom: 12px;
}
.wo-card-title {
  font-weight: 600;
  display: flex;
  align-items: center;
  gap: 8px;
}
.wo-card-meta {
  margin-top: 4px;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}
.flow-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  margin: 8px 0 12px;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}
.flow-steps {
  margin: 12px 0 16px;
}
.mark-row {
  display: flex;
  gap: 8px;
  margin-bottom: 12px;
}
.sub-title {
  margin: 12px 0;
  font-size: 14px;
}
.log-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}
.log-title {
  margin: 0;
  font-size: 15px;
}
.log-item-main {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}
.log-item-title {
  font-weight: 600;
}
.log-item-meta {
  margin-top: 4px;
  display: flex;
  flex-wrap: wrap;
  gap: 14px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.log-item-detail {
  margin-top: 4px;
  font-size: 13px;
  color: var(--el-text-color-regular);
  word-break: break-all;
}
.vuln-preview {
  width: 100%;
  padding: 10px 12px;
  background: var(--el-fill-color-light);
  border-radius: 6px;
}
.vuln-preview-meta {
  margin-top: 4px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.field-hint {
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
</style>
