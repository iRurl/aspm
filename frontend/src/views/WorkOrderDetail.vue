<template>
  <div class="page workorder-detail">
    <div class="page-topbar">
      <div class="detail-topbar-left">
        <el-button text class="back-btn" @click="router.push('/work-orders/todos')">← 返回待办</el-button>
        <h1 class="detail-title">{{ order?.ticketNo || '工单详情' }}</h1>
      </div>
      <el-button :loading="loading" @click="loadOrder">刷新</el-button>
    </div>

    <div class="page-body" v-loading="loading">
      <!-- 基础信息卡片 -->
      <el-card v-if="order" shadow="never" class="proto-card mb-12">
        <el-descriptions :column="2" border label-width="120px">
          <el-descriptions-item label="工单号">{{ order.ticketNo }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            {{ order.status === 'ACTIVE' ? '进行中' : '已结束' }}
            <el-tag
              v-if="order.suspended"
              type="warning"
              size="small"
              effect="plain"
              style="margin-left: 8px"
            >挂起</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="标题" :span="2">{{ order.title }}</el-descriptions-item>
          <el-descriptions-item label="当前阶段">
            {{ order.currentStageName || order.currentStageCode }}
          </el-descriptions-item>
          <el-descriptions-item label="处置状态">
            <HandlerProcessPopover
              :logs="order.handlerLogs"
              :current-handler-name="order.currentHandlerName || order.assigneeName"
              :process-handlers="order.processHandlers"
            >
              <el-tag size="small" effect="plain">{{ dispositionLabel(order.dispositionStatus) }}</el-tag>
            </HandlerProcessPopover>
          </el-descriptions-item>
          <el-descriptions-item label="当前处理人">
            <HandlerProcessPopover
              :logs="order.handlerLogs"
              :current-handler-name="order.currentHandlerName || order.assigneeName"
              :process-handlers="order.processHandlers"
            >
              <el-tag type="primary" effect="plain">{{ order.currentHandlerName || order.assigneeName || '-' }}</el-tag>
            </HandlerProcessPopover>
          </el-descriptions-item>
          <el-descriptions-item v-if="order.suspended || order.suspendExtendedDays" label="挂起" :span="2">
            <span v-if="order.suspended">
              挂起中。{{ order.resumePlan === 'TBD' ? '预计恢复日待定' : `预计恢复日 ${order.resumeDueOn}` }}。备注：{{ order.suspendRemark }}
            </span>
            <span v-if="order.suspendExtendedDays">
              已因挂起顺延 {{ order.suspendExtendedDays }} 天，原处置日期保留在各漏洞上。
            </span>
          </el-descriptions-item>
          <el-descriptions-item label="漏洞数">
            {{ itemCountText }}
            <el-tag
              v-if="itemChangeInfo?.willSplit"
              size="small"
              type="warning"
              effect="plain"
              style="margin-left: 8px"
            >通过后将拆单</el-tag>
          </el-descriptions-item>
          <el-descriptions-item v-if="order.splitFromTicketNo" label="拆自工单">
            <el-button link type="primary" @click="router.push(`/work-orders/${order.splitFromWorkOrderId}`)">
              {{ order.splitFromTicketNo }}
            </el-button>
          </el-descriptions-item>
          <el-descriptions-item label="漏洞整改清单" :span="2">
            <el-button type="primary" link :loading="downloadingChecklist" @click="handleDownloadChecklist">
              下载漏洞整改清单（xlsx）
            </el-button>
          </el-descriptions-item>
        </el-descriptions>
      </el-card>

      <!-- 办理 / 流程图与处理进度 -->
      <el-card v-if="order" shadow="never" class="proto-card detail-card">
        <el-tabs v-model="activeTab" class="detail-tabs">
          <el-tab-pane label="办理" name="handle">
            <!-- 待审批卡片 -->
            <el-card v-if="pendingApproval" shadow="never" class="proto-card mb-12 inner-card">
              <h3 class="section-title">待审批</h3>
              <p class="muted-text">
                {{ pendingApproval.fromStage }} → {{ pendingApproval.toStage }}
                <span v-if="pendingApproval.approverNames?.length"> · 审批人：{{ pendingApproval.approverNames.join('、') }}</span>
                <span v-if="pendingApproval.countersignNames?.length"> · 加签：{{ pendingApproval.countersignNames.join('、') }}（须全部同意）</span>
              </p>
              <p v-if="pendingApproval.remark" class="mb-12">申请备注：{{ pendingApproval.remark }}</p>

              <el-alert
                v-if="itemChangeInfo?.summary"
                :type="itemChangeInfo.willSplit || itemChangeInfo.countChanged ? 'warning' : 'info'"
                :closable="false"
                :title="itemChangeInfo.summary"
                style="margin-bottom: 12px"
              />
              <div v-if="itemChangeInfo?.willSplit" class="split-preview">
                <span>本单保留 <strong>{{ itemChangeInfo.afterCount }}</strong> 条</span>
                <span>拆出续修 <strong>{{ itemChangeInfo.defer }}</strong> 条</span>
                <span v-if="itemChangeInfo.closeNow">本单关闭 <strong>{{ itemChangeInfo.closeNow }}</strong> 条</span>
              </div>

              <div v-if="order.canApprove" class="action-row">
                <el-input v-model="approveRemark" placeholder="审批意见（可选）" style="max-width: 360px" />
                <el-button type="primary" :loading="actionLoading" @click="handleApprove">通过</el-button>
                <el-button type="danger" plain :loading="actionLoading" @click="handleReject">驳回</el-button>
                <el-button v-if="order.canCountersign" @click="openCountersign">加签</el-button>
              </div>
              <template v-else>
                <el-alert type="info" :closable="false" title="等待审批人处理" />
                <div v-if="order.canCountersign" class="action-row mt-12">
                  <el-button @click="openCountersign">加签</el-button>
                </div>
              </template>
            </el-card>

            <!-- 漏洞子项 -->
            <el-card v-if="order.items?.length" shadow="never" class="proto-card inner-card mb-12">
              <h3 class="section-title">漏洞子项（{{ order.items.length }}）</h3>
              <p class="item-hint">
                推进时：随工单推进的子项进入下一阶段；「未完成」会拆成新工单继续修复；「本单关闭·已修复 / 风险接受」立即结束该漏洞；「本单关闭·误报」须审批通过后才关闭。回退时全部剩余子项一起回退，不拆单。
              </p>
              <el-table :data="order.items" stripe size="small">
                <el-table-column prop="vulnerabilityId" label="ID" width="80" />
                <el-table-column prop="title" label="标题" min-width="180" show-overflow-tooltip />
                <el-table-column label="级别" width="80">
                  <template #default="{ row }">{{ severityLabel(row.severityLevel) }}</template>
                </el-table-column>
                <el-table-column label="处置状态" width="100">
                  <template #default="{ row }">{{ dispositionLabel(row.dispositionStatus) }}</template>
                </el-table-column>
                <el-table-column label="本次结论" min-width="220">
                  <template #default="{ row }">
                    <el-select
                      v-if="row.active !== false && row.id && order.canEditItems"
                      v-model="row.outcome"
                      size="small"
                      style="width: 100%"
                    >
                      <el-option v-for="opt in OUTCOME_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
                    </el-select>
                    <span v-else>
                      {{ outcomeText(row) }}
                      <el-tag
                        v-if="pendingApproval && row.active !== false && row.outcome === 'DEFER'"
                        size="small"
                        type="warning"
                        effect="plain"
                        style="margin-left: 6px"
                      >通过后拆出</el-tag>
                    </span>
                  </template>
                </el-table-column>
                <el-table-column label="操作" width="140" fixed="right">
                  <template #default="{ row }">
                    <el-button link type="primary" @click="router.push(`/vulnerabilities/${row.vulnerabilityId}`)">详情</el-button>
                    <el-button
                      v-if="row.splitToWorkOrderId"
                      link
                      type="primary"
                      @click="router.push(`/work-orders/${row.splitToWorkOrderId}`)"
                    >{{ row.splitToTicketNo || '后续工单' }}</el-button>
                  </template>
                </el-table-column>
              </el-table>
              <div v-if="order.canEditItems" class="action-row mt-12">
                <el-button :loading="actionLoading" @click="handleApplyItemOutcomes">应用子项结论</el-button>
              </div>
            </el-card>

            <!-- 流转附件 -->
            <el-card
              v-if="order.attachments?.length || order.canUploadAttachment"
              shadow="never"
              class="proto-card mb-12"
            >
              <h3 class="section-title">流转附件</h3>
              <p class="attach-hint">{{ attachmentHint }}</p>
              <el-upload
                v-if="order.canUploadAttachment"
                :show-file-list="false"
                :http-request="handleUpload"
                multiple
                accept=".pdf,.png,.jpg,.jpeg,.gif,.webp,.doc,.docx,.xls,.xlsx,.txt,.log,.zip,.7z,.rar"
              >
                <el-button :loading="uploadLoading">上传附件</el-button>
              </el-upload>

              <ul v-if="order.attachments?.length" class="attach-list">
                <li v-for="att in order.attachments" :key="att.id">
                  <button type="button" class="attach-name" @click="handleDownloadAttachment(att)">{{ att.fileName }}</button>
                  <span class="muted">
                    {{ formatFileSize(att.fileSize) }} · {{ att.stageName || att.stageCode || '-' }} · {{ att.uploadedByName || '-' }}
                  </span>
                  <el-button
                    v-if="order.canUploadAttachment"
                    link
                    type="danger"
                    @click="handleDeleteAttachment(att)"
                  >删除</el-button>
                </li>
              </ul>
              <el-empty v-else description="尚未上传附件" :image-size="48" />
            </el-card>

            <!-- 办理操作 -->
            <el-card
              v-if="order.status === 'ACTIVE' && !pendingApproval"
              shadow="never"
              class="proto-card mb-12"
            >
              <h3 class="section-title">办理</h3>
              <el-alert
                v-if="order.suspended"
                type="warning"
                :closable="false"
                show-icon
                title="工单已挂起"
                description="恢复后按挂起天数顺延处置时限，原处置日期仍保留。"
                style="margin-bottom: 12px"
              />
              <div class="action-row" style="margin-bottom: 12px">
                <el-input
                  v-model="handleRemark"
                  type="textarea"
                  :rows="2"
                  placeholder="备注"
                  style="max-width: 480px"
                />
              </div>
              <div class="action-row">
                <template v-if="!order.suspended && order.availableTransitions?.length">
                  <el-button
                    v-for="tr in order.availableTransitions"
                    :key="tr.to"
                    :type="tr.type === 'BACKWARD' || tr.type === 'ABNORMAL' ? 'warning' : 'primary'"
                    :loading="actionLoading"
                    @click="handleTransition(tr)"
                  >
                    {{ transitionLabel(tr) }}<span v-if="tr.approvalRequired">（需审批）</span>
                  </el-button>
                </template>
                <el-empty
                  v-else-if="!order.suspended"
                  description="当前无可执行流转（或角色无权）"
                  :image-size="48"
                />

                <el-button v-if="order.canReassign" @click="reassignVisible = true">转派</el-button>
                <el-button v-if="order.canSuspend" @click="openSuspend">挂起</el-button>
                <el-button v-if="order.canCountersign && directTransitions.length" @click="openCountersign">加签</el-button>
                <el-button v-if="order.canResume" type="primary" :loading="actionLoading" @click="handleResume">恢复</el-button>
              </div>
            </el-card>

            <!-- 审批记录 -->
            <el-card v-if="order.approvals?.length" shadow="never" class="proto-card mb-12">
              <h3 class="section-title">审批记录</h3>
              <el-table :data="order.approvals" stripe size="small">
                <el-table-column label="流转" min-width="160">
                  <template #default="{ row }">{{ row.fromStage }} → {{ row.toStage }}</template>
                </el-table-column>
                <el-table-column prop="status" label="结果" width="100" />
                <el-table-column prop="decidedByName" label="处理人" width="120" />
                <el-table-column label="时间" width="170">
                  <template #default="{ row }">{{ formatDateTime(row.decidedAt || row.createdAt) }}</template>
                </el-table-column>
                <el-table-column prop="decisionRemark" label="意见" min-width="140" show-overflow-tooltip />
              </el-table>
            </el-card>
          </el-tab-pane>

          <el-tab-pane label="流程图与处理进度" name="flow">
            <div class="flow-panel">
              <div class="flow-meta">
                <span>流程：{{ order.workflowName || '未配置' }}</span>
                <span v-if="order.workflowVersionNo != null">版本 v{{ order.workflowVersionNo }}</span>
                <span>当前阶段：{{ order.currentStageName || order.currentStageCode || '-' }}</span>
              </div>

              <div class="handler-banner">
                <div>
                  <span class="muted mr-8">{{ order.status !== 'ACTIVE' ? '最后处理人' : '当前处理人' }}</span>
                  <strong class="mr-8">{{ order.currentHandlerName || order.assigneeName || '未指定' }}</strong>
                  <el-tag v-if="pendingApproval" size="small" type="warning" effect="plain">待审批</el-tag>
                </div>
              </div>

              <el-steps
                v-if="nonMarkStages.length"
                :active="activeStepIndex"
                finish-status="success"
                align-center
                class="flow-steps"
              >
                <el-step v-for="stage in nonMarkStages" :key="stage.code" :title="stage.name" :description="stageDesc(stage)" />
              </el-steps>
              <el-empty v-else description="当前工单未绑定流程阶段" :image-size="56" />

              <div v-if="order.nextActions?.length" class="next-box">
                <div class="next-title">下一步</div>
                <div v-for="(act, idx) in order.nextActions" :key="`${act.to}-${idx}`" class="next-row">
                  <el-tag
                    size="small"
                    :type="act.pending || act.type === 'BACKWARD' || act.type === 'ABNORMAL' ? 'warning' : 'primary'"
                    effect="plain"
                  >{{ act.type === 'BACKWARD' ? '回退' : act.type === 'ABNORMAL' ? '异常结束' : '推进' }}</el-tag>
                  <span>至「{{ act.toName || act.to }}」</span>
                  <span v-if="act.triggerLabel && act.triggerLabel !== '手动'" class="muted">· 触发：{{ act.triggerLabel }}</span>
                  <span class="next-who">{{ act.handlerText }}</span>
                </div>
              </div>
              <div v-else-if="!pendingApproval" class="next-box muted">
                当前没有可继续的下一步（工单已结束或流程未配置后续流转）。
              </div>

              <h4 class="sub-title">处理进度</h4>
              <el-timeline v-if="order.handlerLogs?.length" class="progress-timeline">
                <el-timeline-item
                  v-for="log in order.handlerLogs"
                  :key="log.id"
                  :timestamp="formatDateTime(log.createdAt)"
                  placement="top"
                  :type="log.eventType === 'APPROVAL_REJECT' ? 'warning' : log.eventType === 'TRANSITION' ? 'primary' : 'success'"
                >
                  <div class="log-main">
                    <strong>{{ log.eventTypeLabel || log.eventType }}</strong>
                    <span v-if="log.actorName" class="muted"> · 操作人 {{ log.actorName }}</span>
                  </div>
                  <div v-if="log.toAssigneeName || log.fromAssigneeName" class="muted">
                    <span v-if="log.eventType === 'REASSIGN'">{{ log.fromAssigneeName || '-' }} → {{ log.toAssigneeName || '-' }}</span>
                    <span v-else-if="log.toAssigneeName">处理人：{{ log.toAssigneeName }}</span>
                  </div>
                  <div v-if="log.fromStage || log.toStage" class="muted">
                    阶段：{{ stageNameByCode(log.fromStage) }} → {{ stageNameByCode(log.toStage) }}
                  </div>
                  <div v-if="log.remark">{{ log.remark }}</div>
                </el-timeline-item>
              </el-timeline>
              <el-empty v-else description="暂无处理记录" :image-size="56" />
            </div>
          </el-tab-pane>
        </el-tabs>
      </el-card>
    </div>

    <!-- 转派工单弹窗 -->
    <el-dialog v-model="reassignVisible" title="转派工单" width="420px">
      <el-form label-width="80px">
        <el-form-item label="新负责人">
          <el-select v-model="reassignAssigneeId" filterable placeholder="选择用户" style="width: 100%">
            <el-option v-for="u in userOptions" :key="u.id" :label="userLabel(u)" :value="u.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="reassignRemark" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="reassignVisible = false">取消</el-button>
        <el-button type="primary" :loading="actionLoading" @click="handleReassign">确定</el-button>
      </template>
    </el-dialog>

    <!-- 加签弹窗 -->
    <el-dialog v-model="countersignVisible" title="加签" width="480px">
      <el-form label-width="110px">
        <el-form-item v-if="!pendingApproval" label="通过后进入" required>
          <el-select v-model="countersignToStage" placeholder="选择下一步" style="width: 100%">
            <el-option v-for="tr in directTransitions" :key="tr.to" :label="transitionLabel(tr)" :value="tr.to" />
          </el-select>
        </el-form-item>
        <el-form-item label="加签人" required>
          <el-select v-model="countersignUserIds" multiple filterable placeholder="选择加签人" style="width: 100%">
            <el-option v-for="u in countersignCandidates" :key="u.id" :label="userLabel(u)" :value="u.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注" required>
          <el-input v-model="countersignRemark" type="textarea" :rows="3" placeholder="说明为什么加签" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="countersignVisible = false">取消</el-button>
        <el-button type="primary" :loading="actionLoading" @click="handleCountersign">确定</el-button>
      </template>
    </el-dialog>

    <!-- 挂起工单弹窗 -->
    <el-dialog v-model="suspendVisible" title="挂起工单" width="460px">
      <el-form label-width="110px">
        <el-form-item label="备注" required>
          <el-input v-model="suspendRemark" type="textarea" :rows="3" placeholder="说明为什么挂起" />
        </el-form-item>
        <el-form-item label="预计恢复" required>
          <el-radio-group v-model="resumePlan">
            <el-radio value="DATE">指定日期</el-radio>
            <el-radio value="TBD">待定</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="resumePlan === 'DATE'" label="恢复日" required>
          <el-date-picker v-model="resumeDueOn" type="date" value-format="YYYY-MM-DD" placeholder="选择日期" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="suspendVisible = false">取消</el-button>
        <el-button type="primary" :loading="actionLoading" @click="handleSuspend">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '@/api/http'
import {
  fetchWorkOrder,
  transitionWorkOrder,
  saveWorkOrderItemOutcomes,
  reassignWorkOrder,
  suspendWorkOrder,
  resumeWorkOrder,
  countersignWorkOrder,
  approveWorkOrder,
  rejectWorkOrder,
  downloadRemediationChecklist,
  uploadWorkOrderAttachment,
  downloadWorkOrderAttachment,
  deleteWorkOrderAttachment,
} from '@/api/workOrder'
import { severityLabel } from '@/utils/severity'
import { authState, fetchMe } from '@/stores/auth'
import HandlerProcessPopover from '@/components/HandlerProcessPopover.vue'

const DISPOSITION_LABELS = {
  PENDING: '未处置',
  IN_PROGRESS: '处置中',
  FIXED: '已修复',
  CLOSED: '已关闭',
}

const OUTCOME_OPTIONS = [
  { value: 'FOLLOW', label: '随工单推进' },
  { value: 'DEFER', label: '未完成，拆出续修' },
  { value: 'CLOSE_NOW', label: '本单关闭·已修复' },
  { value: 'FALSE_POSITIVE', label: '本单关闭·误报' },
  { value: 'ACCEPTED', label: '本单关闭·风险接受' },
]
const OUTCOME_LABEL_MAP = Object.fromEntries(OUTCOME_OPTIONS.map((o) => [o.value, o.label]))

const route = useRoute()
const router = useRouter()
const orderId = computed(() => Number(route.params.id))

const order = ref(null)
const loading = ref(false)
const actionLoading = ref(false)
const handleRemark = ref('')
const approveRemark = ref('')

// 附件与整改清单
const downloadingChecklist = ref(false)
const uploadLoading = ref(false)

// 转派弹窗
const reassignVisible = ref(false)
const reassignAssigneeId = ref(undefined)
const reassignRemark = ref('')

// 挂起弹窗
const suspendVisible = ref(false)
const suspendRemark = ref('')
const resumePlan = ref('DATE')
const resumeDueOn = ref('')

// 加签弹窗与用户列表
const countersignVisible = ref(false)
const countersignRemark = ref('')
const countersignToStage = ref('')
const countersignUserIds = ref([])
const userOptions = ref([])

const activeTab = ref('handle')

// 待审批对象（pendingApproval 为 boolean 时忽略）
const pendingApproval = computed(() => {
  const p = order.value?.pendingApproval
  return !p || typeof p === 'boolean' ? null : p
})

// 无需审批即可直接流转的边
const directTransitions = computed(() =>
  (order.value?.availableTransitions || []).filter((t) => !t.approvalRequired),
)

const currentUserId = computed(() => authState.me?.user?.id)

// 加签候选人排除当前登录人与已有审批人
const countersignCandidates = computed(() => {
  const excluded = new Set()
  if (currentUserId.value) excluded.add(currentUserId.value)
  for (const id of pendingApproval.value?.approverUserIds || []) excluded.add(id)
  return userOptions.value.filter((u) => !excluded.has(u.id))
})

const itemChangeInfo = computed(() =>
  pendingApproval.value?.itemChange || order.value?.itemChangePreview || null,
)

const itemCountText = computed(() => {
  const info = itemChangeInfo.value
  if (info?.countChanged) return `${info.currentCount} → ${info.afterCount}`
  return String(order.value?.itemCount ?? order.value?.items?.length ?? 1)
})

const attachmentHint = computed(() => {
  const flags = (order.value?.availableTransitions || []).map((t) => t.attachmentRequired)
  if (flags.some((f) => f === 'REQUIRED')) return '当前可执行流转中有「必须上传附件」的边，请先上传后再推进。'
  if (flags.some((f) => f === 'OPTIONAL')) return '当前流转附件为可选，可上传修复证明、截图等。'
  if (order.value?.allowTransitionAttachment === false) return '该流程未开启流转附件。'
  return '可上传修复证明、截图等，随当前阶段保存。'
})

// 流程图与处理进度相关计算
const nonMarkStages = computed(() => (order.value?.flowStages || []).filter((s) => s.type !== 'MARK'))
const activeStepIndex = computed(() => {
  const idx = nonMarkStages.value.findIndex((s) => s.current)
  if (idx >= 0) return idx
  const reachedCount = nonMarkStages.value.filter((s) => s.reached).length
  return Math.max(reachedCount - 1, 0)
})

function stageDesc(stage) {
  if (stage.current) {
    if (order.value?.status !== 'ACTIVE') return '已结束'
    const handler = order.value?.currentHandlerName || order.value?.assigneeName
    const suffix = handler ? ` · ${handler}` : ''
    return (pendingApproval.value ? '待审批' : '当前') + suffix
  }
  return stage.reached ? '已完成' : '未到达'
}

function stageNameByCode(code) {
  if (!code) return '-'
  const found = (order.value?.flowStages || []).find((s) => s.code === code)
  return found?.name || code
}

function dispositionLabel(value) {
  return value ? DISPOSITION_LABELS[value] || value : '-'
}

function transitionLabel(tr) {
  const name = tr.toName || tr.to
  if (tr.type === 'BACKWARD') return `回退至「${name}」`
  if (tr.type === 'ABNORMAL') return `异常结束「${name}」`
  return `推进至「${name}」`
}

function formatDateTime(value) {
  if (value == null || value === '') return '—'
  const date = value instanceof Date ? value : new Date(value)
  if (Number.isNaN(date.getTime())) return String(value)
  const pad = (n) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

function formatFileSize(size) {
  if (size == null) return '-'
  if (size < 1024) return `${size} B`
  if (size < 1024 * 1024) return `${(size / 1024).toFixed(1)} KB`
  return `${(size / 1024 / 1024).toFixed(1)} MB`
}

function userLabel(u) {
  if (!u) return ''
  const display = (u.displayName || '').trim()
  const username = (u.username || '').trim()
  return display && username ? `${display}（${username}）` : display || username || ''
}

function outcomeText(item) {
  if (item.splitToTicketNo || item.splitToWorkOrderId) {
    return `已拆至 ${item.splitToTicketNo || '后续工单'}`
  }
  if (item.active === false) {
    return OUTCOME_LABEL_MAP[item.outcome || ''] || '已关闭'
  }
  return OUTCOME_LABEL_MAP[item.outcome || 'FOLLOW'] || '随工单推进'
}

// 构造子项处置 payload
function buildItemOutcomes() {
  return (order.value?.items || [])
    .filter((item) => item.active !== false && item.id)
    .map((item) => ({ itemId: item.id, outcome: item.outcome || 'FOLLOW' }))
}

function outcomeStats() {
  const list = buildItemOutcomes()
  const follow = list.filter((i) => i.outcome === 'FOLLOW').length
  const defer = list.filter((i) => i.outcome === 'DEFER').length
  const fp = list.filter((i) => i.outcome === 'FALSE_POSITIVE').length
  const closeNow = list.length - follow - defer
  return { total: list.length, follow, defer, closeNow, fp }
}

function outcomeSummaryText(forward) {
  const { total, follow, defer, closeNow, fp } = outcomeStats()
  if (!total) return ''
  const parts = [`${follow} 条随工单推进`]
  if (forward && defer) parts.push(`${defer} 条拆出续修`)
  if (!forward && defer) parts.push(`${defer} 条未完成（随单回退）`)
  if (closeNow) parts.push(`${closeNow} 条本单关闭`)
  if (fp) parts.push(`${fp} 条误报须审批`)
  return `本次：${parts.join(' / ')}。`
}

async function promptOpenSplitOrder(result) {
  if (!result?.splitToWorkOrderId) return
  try {
    await ElMessageBox.confirm(
      `已拆出后续工单 ${result.splitToTicketNo || result.splitToWorkOrderId}，是否打开？`,
      '拆单完成',
      { type: 'success', confirmButtonText: '打开后续工单', cancelButtonText: '留在本单' },
    )
    router.push(`/work-orders/${result.splitToWorkOrderId}`)
  } catch {
    // 用户选择留在本单
  }
}

async function loadOrder() {
  if (!orderId.value) return
  loading.value = true
  try {
    order.value = await fetchWorkOrder(orderId.value)
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    loading.value = false
  }
}

async function loadUsers() {
  try {
    userOptions.value = (await http.get('/system/users')) || []
  } catch {
    userOptions.value = []
  }
}

// 附件上传 / 下载 / 删除
async function handleUpload(uploadOpts) {
  if (!order.value) return
  uploadLoading.value = true
  try {
    const saved = await uploadWorkOrderAttachment(order.value.id, uploadOpts.file)
    order.value.attachments = [...(order.value.attachments || []), saved]
    ElMessage.success(`已上传 ${saved.fileName}`)
    uploadOpts.onSuccess?.(saved)
    await loadOrder()
  } catch (err) {
    uploadOpts.onError?.(err)
    ElMessage.error(err.message || '上传失败')
  } finally {
    uploadLoading.value = false
  }
}

async function handleDownloadAttachment(att) {
  if (!order.value) return
  try {
    await downloadWorkOrderAttachment(order.value.id, att.id, att.fileName)
  } catch (err) {
    ElMessage.error(err.message || '下载失败')
  }
}

async function handleDeleteAttachment(att) {
  if (!order.value) return
  try {
    await ElMessageBox.confirm(`删除附件「${att.fileName}」？`, '删除附件', { type: 'warning' })
  } catch {
    return
  }
  try {
    await deleteWorkOrderAttachment(order.value.id, att.id)
    ElMessage.success('已删除')
    await loadOrder()
  } catch (err) {
    ElMessage.error(err.message)
  }
}

async function handleDownloadChecklist() {
  if (!order.value) return
  downloadingChecklist.value = true
  try {
    await downloadRemediationChecklist(order.value.id, order.value.ticketNo)
    ElMessage.success('已开始下载')
  } catch (err) {
    ElMessage.error(err.message || '下载失败')
  } finally {
    downloadingChecklist.value = false
  }
}

// 应用子项结论
async function handleApplyItemOutcomes() {
  const { total, follow, defer, closeNow, fp } = outcomeStats()
  if (!total) {
    ElMessage.warning('没有可编辑的子项')
    return
  }
  if (fp && !handleRemark.value.trim()) {
    ElMessage.warning('误报须填写备注')
    return
  }
  const lines = [outcomeSummaryText(false)]
  if (fp) lines.push('误报将提交审批，通过后才会关闭对应漏洞。')
  if (closeNow - fp > 0) lines.push('其余本单关闭将立即结束对应漏洞；若无剩余子项则结束本工单。')
  if (defer && !closeNow) lines.push('「未完成」仅保存结论，拆单会在向前推进时执行。')
  else if (defer) lines.push('「未完成」子项仍留在本单，拆单会在向前推进时执行。')
  if (!closeNow && follow === total) lines.push('当前全部为随工单推进，不会关闭或拆单。')

  try {
    await ElMessageBox.confirm(lines.filter(Boolean).join(''), '应用子项结论', { type: 'warning' })
  } catch {
    return
  }
  actionLoading.value = true
  try {
    const res = await saveWorkOrderItemOutcomes(orderId.value, {
      items: buildItemOutcomes(),
      remark: handleRemark.value || undefined,
    })
    order.value = res
    ElMessage.success(res.message || '已应用子项结论')
    await promptOpenSplitOrder(res)
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    actionLoading.value = false
  }
}

// 阶段流转
async function handleTransition(tr) {
  const { total, follow, defer, fp } = outcomeStats()
  if ((tr.remarkRequired === 'REQUIRED' || fp) && !handleRemark.value.trim()) {
    ElMessage.warning(fp ? '误报须填写备注' : '请填写备注')
    return
  }
  if (
    tr.attachmentRequired === 'REQUIRED' &&
    !(order.value?.attachments || []).some((a) => a.stageCode === order.value?.currentStageCode)
  ) {
    ElMessage.warning('该流转须上传附件')
    return
  }
  const forward = tr.type !== 'BACKWARD'
  if (forward && defer && follow === 0) {
    ElMessage.warning('没有可随工单推进的漏洞。请至少将一条设为「随工单推进」，或先点「应用子项结论」关闭已完成项。')
    return
  }
  try {
    await ElMessageBox.confirm(`${outcomeSummaryText(forward)}确认${transitionLabel(tr)}？`, '确认流转', { type: 'warning' })
  } catch {
    return
  }
  actionLoading.value = true
  try {
    const res = await transitionWorkOrder(orderId.value, {
      toStage: tr.to,
      remark: handleRemark.value || undefined,
      itemOutcomes: buildItemOutcomes(),
    })
    order.value = res
    handleRemark.value = ''
    ElMessage.success(res.message || '已提交')
    await promptOpenSplitOrder(res)
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    actionLoading.value = false
  }
}

// 审批通过 / 驳回
async function handleApprove() {
  actionLoading.value = true
  try {
    const res = await approveWorkOrder(orderId.value, { remark: approveRemark.value || undefined })
    order.value = res
    approveRemark.value = ''
    ElMessage.success(res.message || '已通过')
    await promptOpenSplitOrder(res)
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    actionLoading.value = false
  }
}

async function handleReject() {
  actionLoading.value = true
  try {
    const res = await rejectWorkOrder(orderId.value, { remark: approveRemark.value || undefined })
    order.value = res
    approveRemark.value = ''
    ElMessage.success('已驳回')
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    actionLoading.value = false
  }
}

// 转派
async function handleReassign() {
  if (!reassignAssigneeId.value) {
    ElMessage.warning('请选择新负责人')
    return
  }
  actionLoading.value = true
  try {
    order.value = await reassignWorkOrder(orderId.value, {
      assigneeId: reassignAssigneeId.value,
      remark: reassignRemark.value || undefined,
    })
    reassignVisible.value = false
    ElMessage.success('已转派')
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    actionLoading.value = false
  }
}

// 挂起 / 恢复
function openSuspend() {
  suspendRemark.value = ''
  resumePlan.value = 'DATE'
  resumeDueOn.value = ''
  suspendVisible.value = true
}

async function handleSuspend() {
  if (!suspendRemark.value.trim()) {
    ElMessage.warning('请填写挂起备注')
    return
  }
  if (resumePlan.value === 'DATE' && !resumeDueOn.value) {
    ElMessage.warning('请选择预计恢复日，或改为待定')
    return
  }
  actionLoading.value = true
  try {
    order.value = await suspendWorkOrder(orderId.value, {
      remark: suspendRemark.value.trim(),
      resumePlan: resumePlan.value,
      resumeDueOn: resumePlan.value === 'DATE' ? resumeDueOn.value : undefined,
    })
    suspendVisible.value = false
    ElMessage.success('已挂起')
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    actionLoading.value = false
  }
}

async function handleResume() {
  actionLoading.value = true
  try {
    order.value = await resumeWorkOrder(orderId.value)
    ElMessage.success('已恢复，处置时限已按挂起天数顺延')
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    actionLoading.value = false
  }
}

// 加签
function openCountersign() {
  countersignRemark.value = ''
  countersignToStage.value = directTransitions.value[0]?.to || ''
  countersignUserIds.value = []
  countersignVisible.value = true
}

async function handleCountersign() {
  if (!countersignRemark.value.trim()) {
    ElMessage.warning('请填写加签备注')
    return
  }
  if (!countersignUserIds.value.length) {
    ElMessage.warning('请选择加签人')
    return
  }
  if (!pendingApproval.value && !countersignToStage.value) {
    ElMessage.warning('请选择加签通过后要进入的阶段')
    return
  }
  actionLoading.value = true
  try {
    const res = await countersignWorkOrder(orderId.value, {
      remark: countersignRemark.value.trim(),
      userIds: countersignUserIds.value,
      toStage: pendingApproval.value ? undefined : countersignToStage.value,
    })
    order.value = res
    countersignVisible.value = false
    ElMessage.success(typeof res.message === 'string' ? res.message : '已加签')
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    actionLoading.value = false
  }
}

onMounted(() => {
  if (!authState.me) fetchMe().catch(() => {})
  loadOrder()
  loadUsers()
})

watch(orderId, () => {
  activeTab.value = 'handle'
  loadOrder()
})
</script>

<style scoped>
.workorder-detail {
  color: var(--el-text-color-primary);
}
.page-topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}
.detail-topbar-left {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
  flex: 1;
}
.detail-title {
  margin: 0;
  font-size: 18px;
}
.back-btn {
  color: var(--el-text-color-secondary);
}
.proto-card {
  background: var(--bg-elevated);
  border-radius: 8px;
}
.proto-card :deep(.el-card__body) {
  padding: 16px 20px;
}
.inner-card {
  border-color: #f0f0f0;
}
.mb-12 {
  margin-bottom: 12px;
}
.mt-12 {
  margin-top: 12px;
}
.mr-8 {
  margin-right: 8px;
}
.muted {
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
.muted-text {
  margin: 0 0 8px;
  color: var(--el-text-color-secondary);
}
.section-title {
  margin: 0 0 12px;
  font-size: 15px;
}
.item-hint,
.attach-hint {
  margin: 0 0 10px;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}
.action-row {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
}
.split-preview {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  margin: 0 0 12px;
  padding: 8px 12px;
  border-radius: 6px;
  background: var(--el-color-warning-light-9);
  font-size: 13px;
}
.attach-list {
  margin: 10px 0 0;
  padding: 0;
  list-style: none;
}
.attach-list li {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  padding: 6px 0;
  border-top: 1px dashed var(--el-border-color-lighter);
  font-size: 13px;
}
.attach-name {
  background: none;
  border: none;
  padding: 0;
  color: var(--el-color-primary);
  cursor: pointer;
}
.flow-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  margin-bottom: 12px;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}
.handler-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
  padding: 12px 14px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 6px;
  background: var(--el-fill-color-blank);
}
.handler-banner strong {
  font-size: 15px;
}
.flow-steps {
  margin: 8px 0 16px;
}
.next-box {
  margin: 0 0 16px;
  padding: 10px 12px;
  border: 1px dashed var(--el-border-color);
  border-radius: 6px;
}
.next-title {
  font-weight: 600;
  margin-bottom: 8px;
}
.next-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
  font-size: 13px;
}
.next-row:last-child {
  margin-bottom: 0;
}
.next-who {
  color: var(--el-color-primary);
}
.sub-title {
  margin: 8px 0 12px;
  font-size: 14px;
}
.progress-timeline {
  padding-left: 4px;
}
.log-main {
  margin-bottom: 2px;
}
</style>
