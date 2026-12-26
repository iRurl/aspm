<template>
  <div class="page profile-page">
    <div class="page-topbar">
      <div class="title-with-back">
        <el-button link type="primary" class="back-btn" @click="backToAssets">
          <span class="back-arrow">←</span> 返回资产库
        </el-button>
        <h1 class="page-title-lg">漏洞画像</h1>
      </div>
      <div class="toolbar-actions">
        <el-radio-group v-model="granularity" size="small" @change="loadProfile">
          <el-radio-button value="DAY">日</el-radio-button>
          <el-radio-button value="WEEK">周</el-radio-button>
          <el-radio-button value="MONTH">月</el-radio-button>
          <el-radio-button value="QUARTER">季度</el-radio-button>
        </el-radio-group>
      </div>
    </div>

    <div class="page-body" v-loading="loading">
      <!-- 范围选择卡片 -->
      <el-card shadow="never" class="proto-card mb-16">
        <el-alert
          v-if="overview && (overview.vulnStats?.total ?? 0) === 0"
          type="info"
          :closable="false"
          show-icon
          title="当前范围暂无漏洞"
          class="mb-12"
        />

        <!-- 从资产库带 scopeType/scopeId 跳转进来时展示范围横幅 -->
        <div v-if="fromAssetQuery" class="scope-banner">
          <span class="scope-label">当前范围</span>
          <span class="scope-value">{{ scopeTypeLabel }} · {{ currentScopeName }}</span>
        </div>

        <el-form v-else inline @submit.prevent>
          <el-form-item label="范围类型">
            <el-select v-model="scopeType" style="width: 160px" @change="onScopeTypeChange">
              <el-option label="应用系统" value="APP_SYSTEM" />
              <el-option label="系统模块" value="APP_SUBSYSTEM" />
              <el-option label="项目资产" value="PROJECT" />
            </el-select>
          </el-form-item>
          <el-form-item :label="scopeSelectLabel">
            <el-select
              v-model="scopeId"
              filterable
              style="width: 260px"
              :placeholder="`请选择${scopeSelectLabel}`"
            >
              <el-option v-for="opt in scopeOptions" :key="opt.id" :label="opt.label" :value="opt.id" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button
              v-if="hasPerm('profile.security.query')"
              type="primary"
              :loading="loading"
              @click="loadProfile"
            >查询</el-button>
          </el-form-item>
        </el-form>
      </el-card>

      <template v-if="overview">
        <h3 class="overview-title">{{ overview.title }}</h3>

        <!-- 6 项统计卡片 -->
        <div class="stat-row">
          <div v-for="card in statCards" :key="card.key" class="stat-card">
            <div class="stat-label">{{ card.label }}</div>
            <div class="stat-value">{{ card.value }}</div>
          </div>
        </div>

        <!-- 项目画像特有：各应用系统漏洞分布 -->
        <el-card v-if="isProjectScope" shadow="never" class="proto-card mb-16">
          <template #header><span>各应用系统漏洞分布</span></template>
          <div v-if="shareRows.length" class="dist-layout">
            <div class="dist-bars">
              <div v-for="item in shareRows" :key="item.rowKey" class="dist-bar-item">
                <div class="dist-bar-head">
                  <span class="ellipsis">{{ item.name }}</span>
                  <span class="muted">{{ item.count }}（{{ item.percent }}%）</span>
                </div>
                <el-progress
                  :percentage="Number(item.percent) || 0"
                  :show-text="false"
                  :stroke-width="10"
                />
              </div>
            </div>
            <div class="dist-table-wrap">
              <el-table
                :data="shareRows"
                stripe
                row-key="rowKey"
                default-expand-all
                :tree-props="{ children: 'children', hasChildren: 'hasChildren' }"
              >
                <el-table-column prop="name" label="应用系统 / 系统模块" min-width="200" show-overflow-tooltip>
                  <template #default="{ row }">
                    <span :class="{ 'dist-child-name': row.type === 'APP_SUBSYSTEM' }">{{ row.name }}</span>
                  </template>
                </el-table-column>
                <el-table-column label="编码" width="130" show-overflow-tooltip>
                  <template #default="{ row }">{{ row.code || '—' }}</template>
                </el-table-column>
                <el-table-column prop="count" label="漏洞数" width="90" />
                <el-table-column prop="pending" label="待处置" width="90" />
                <el-table-column prop="high" label="高危+" width="90" />
                <el-table-column label="占比" width="90">
                  <template #default="{ row }">{{ row.percent }}%</template>
                </el-table-column>
              </el-table>
            </div>
          </div>
          <el-empty
            v-else
            description="本项目暂无已绑定项目的漏洞分布数据"
            :image-size="72"
          />
        </el-card>

        <!-- 漏洞趋势：4 个纯 SVG 折线图 -->
        <div class="trends-title">漏洞趋势</div>
        <div class="trend-grid">
          <div v-for="chart in trendCharts" :key="chart.title" class="trend-card">
            <div class="trend-card-h">{{ chart.title }}</div>
            <MiniLineChart :labels="trendLabels" :data="chart.data" :color="chart.color" />
          </div>
        </div>

        <!-- 待处置漏洞列表 -->
        <el-card shadow="never" class="proto-card">
          <template #header><span>待处置漏洞</span></template>
          <el-form class="pending-filter" inline @submit.prevent>
            <el-form-item label="关键词">
              <el-input
                v-model="pendingFilter.keyword"
                clearable
                placeholder="标题 / 第三方编号"
                style="width: 220px"
                @keyup.enter="searchPending"
              />
            </el-form-item>
            <el-form-item label="级别">
              <el-select v-model="pendingFilter.severity" clearable placeholder="全部" style="width: 140px">
                <el-option v-for="opt in SEVERITY_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
              </el-select>
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="pendingLoading" @click="searchPending">查询</el-button>
              <el-button @click="resetPending">重置</el-button>
            </el-form-item>
          </el-form>

          <el-table v-loading="pendingLoading" :data="pendingRows" stripe>
            <el-table-column prop="id" label="ID" width="80" />
            <el-table-column prop="title" label="标题" min-width="260" show-overflow-tooltip>
              <template #default="{ row }">
                <el-button link type="primary" @click="goVuln(row.id)">{{ row.title }}</el-button>
              </template>
            </el-table-column>
            <el-table-column label="级别" width="100">
              <template #default="{ row }">
                <el-tag :type="severityTagType(row.severityLevel)" size="small">
                  {{ severityLabel(row.severityLevel) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="110">
              <template #default="{ row }">{{ dispositionLabel(row.dispositionStatus) }}</template>
            </el-table-column>
          </el-table>

          <div class="pending-pager">
            <el-pagination
              background
              layout="total, sizes, prev, pager, next"
              :total="pendingTotal"
              :page-size="pendingSize"
              :page-sizes="[10, 20, 50]"
              :current-page="pendingPage + 1"
              @current-change="onPendingPageChange"
              @size-change="onPendingSizeChange"
            />
          </div>
        </el-card>
      </template>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, watch, h } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '@/api/http'
import { fetchProjects, fetchAppSystems, fetchAppSubsystems } from '@/api/asset'
import { SEVERITY_OPTIONS, severityLabel, severityTagType } from '@/utils/severity'
import { hasPerm } from '@/stores/auth'

// 纯 SVG 单折线趋势图子组件
const MiniLineChart = {
  name: 'MiniLineChart',
  props: {
    labels: { type: Array, default: () => [] },
    data: { type: Array, default: () => [] },
    color: { type: String, default: '#2f6fed' },
  },
  setup(props) {
    const W = 360
    const H = 180
    const PAD = { left: 30, right: 10, top: 14, bottom: 24 }

    return () => {
      const labels = props.labels || []
      const values = (props.data || []).map((v) => Number(v) || 0)
      const maxVal = Math.max(1, ...values)
      const innerW = W - PAD.left - PAD.right
      const innerH = H - PAD.top - PAD.bottom
      const count = Math.max(labels.length, values.length, 1)
      const xAt = (i) => PAD.left + (count <= 1 ? innerW / 2 : (i * innerW) / (count - 1))
      const yAt = (v) => PAD.top + innerH - (v / maxVal) * innerH

      const nodes = [
        h('line', { x1: PAD.left, x2: W - PAD.right, y1: PAD.top + innerH, y2: PAD.top + innerH, stroke: 'var(--border)' }),
        h('text', { x: PAD.left - 4, y: 20, 'text-anchor': 'end', fill: '#9ca3af', 'font-size': 9 }, String(maxVal)),
      ]
      if (!labels.length && !values.length) {
        nodes.push(h('text', { x: W / 2, y: H / 2, 'text-anchor': 'middle', fill: '#9ca3af', 'font-size': 12 }, '暂无数据'))
      }
      const step = Math.max(1, Math.ceil(labels.length / 4))
      labels.forEach((label, i) => {
        if (i % step === 0 || i === labels.length - 1) {
          nodes.push(
            h('text', { x: xAt(i), y: H - 6, 'text-anchor': 'middle', fill: '#6b7280', 'font-size': 9 }, String(label)),
          )
        }
      })
      const points = values.map((v, i) => `${xAt(i).toFixed(1)},${yAt(v).toFixed(1)}`).join(' ')
      nodes.push(
        h('polygon', {
          points: `${PAD.left},${PAD.top + innerH} ${points} ${W - PAD.right},${PAD.top + innerH}`,
          fill: props.color,
          opacity: 0.08,
        }),
        h('polyline', { points, fill: 'none', stroke: props.color, 'stroke-width': 2, 'stroke-linejoin': 'round' }),
      )
      return h('svg', { viewBox: `0 0 ${W} ${H}`, class: 'mini-line-svg' }, nodes)
    }
  },
}

const DISPOSITION_LABELS = {
  PENDING: '未处置',
  IN_PROGRESS: '处置中',
  FIXED: '已修复',
  CLOSED: '已关闭',
  FALSE_POSITIVE: '误报',
  ACCEPTED: '风险接受',
}

const route = useRoute()
const router = useRouter()

// scopeType 支持 PROJECT / APP_SYSTEM / APP_SUBSYSTEM
const scopeType = ref(route.query.scopeType || 'PROJECT')
const scopeId = ref(route.query.scopeId ? Number(route.query.scopeId) : undefined)
const granularity = ref('DAY')

const loading = ref(false)
const overview = ref(null)
const trends = ref(null)

const projects = ref([])
const appSystems = ref([])
const subsystems = ref([])

// 待处置漏洞分页与筛选
const pendingRows = ref([])
const pendingLoading = ref(false)
const pendingTotal = ref(0)
const pendingSize = ref(20)
const pendingPage = ref(0)
const pendingFilter = ref({ keyword: '', severity: '' })

const isProjectScope = computed(() => scopeType.value === 'PROJECT')
const fromAssetQuery = computed(() => !!(route.query.scopeType && route.query.scopeId))

const scopeSelectLabel = computed(() =>
  scopeType.value === 'PROJECT' ? '项目名称' : scopeType.value === 'APP_SUBSYSTEM' ? '系统模块名称' : '应用名称',
)

const scopeTypeLabel = computed(() =>
  scopeType.value === 'PROJECT' ? '项目资产' : scopeType.value === 'APP_SUBSYSTEM' ? '系统模块' : '应用系统',
)

// 当前范围类型对应的下拉选项
const scopeOptions = computed(() => {
  if (scopeType.value === 'PROJECT') {
    return projects.value.map((p) => ({ id: p.id, label: `${p.name}（${p.code}）` }))
  }
  if (scopeType.value === 'APP_SUBSYSTEM') {
    return subsystems.value.map((sub) => {
      const sys = appSystems.value.find((s) => s.id === sub.appSystemId)
      return { id: sub.id, label: `${sub.name}（${sys?.name || sub.code}）` }
    })
  }
  return appSystems.value.map((s) => ({ id: s.id, label: `${s.name}（${s.code}）` }))
})

const currentScopeName = computed(() => {
  const found = scopeOptions.value.find((o) => o.id === scopeId.value)
  return found?.label || (scopeId.value != null ? `#${scopeId.value}` : '—')
})

const statCards = computed(() => {
  const stats = overview.value?.vulnStats || {}
  return [
    { key: 'total', label: '总漏洞', value: stats.total ?? 0 },
    { key: 'pending', label: '待处置', value: stats.pending ?? 0 },
    { key: 'high', label: '高危', value: stats.high ?? 0 },
    { key: 'medium', label: '中危', value: stats.medium ?? 0 },
    { key: 'newCount', label: '近期新增', value: stats.newCount ?? 0 },
    { key: 'baseline', label: '基线', value: stats.baseline ?? 0 },
  ]
})

// 项目下应用系统 -> 系统模块 树形分布数据
const shareRows = computed(() =>
  (overview.value?.share || []).map((sys, idx) => {
    const rowKey = `${sys.type || 'SYS'}-${sys.id ?? 'x'}-${idx}`
    const children = (sys.children || []).map((sub, subIdx) => ({
      ...sub,
      rowKey: `${rowKey}-sub-${sub.id ?? subIdx}`,
      type: sub.type || 'APP_SUBSYSTEM',
    }))
    return { ...sys, rowKey, children: children.length ? children : undefined }
  }),
)

const trendLabels = computed(() => trends.value?.labels || [])
const trendCharts = computed(() => [
  { title: '总漏洞发展趋势', data: trends.value?.total || [], color: '#0969da' },
  { title: '新增漏洞趋势', data: trends.value?.newVuln || [], color: '#cf222e' },
  { title: '待处置漏洞趋势', data: trends.value?.pending || [], color: '#9a6700' },
  { title: '基线数量趋势', data: trends.value?.baseline || [], color: '#1a7f37' },
])

function dispositionLabel(value) {
  return value ? DISPOSITION_LABELS[value] || value : '-'
}

function goVuln(id) {
  router.push(`/vulnerabilities/${id}`)
}

function backToAssets() {
  const type = String(route.query.scopeType || scopeType.value || '')
  if (type === 'APP_SYSTEM') {
    router.push('/assets/app-systems')
  } else if (type === 'APP_SUBSYSTEM') {
    router.push('/assets/app-subsystems')
  } else {
    router.push('/assets/projects')
  }
}

function onScopeTypeChange() {
  scopeId.value = scopeOptions.value[0]?.id
}

async function loadPendingVulns() {
  if (!scopeId.value) return
  pendingLoading.value = true
  try {
    const res = await http.get(
      `/security-profiles/${scopeType.value}/${scopeId.value}/pending-vulns`,
      {
        params: {
          page: pendingPage.value,
          size: pendingSize.value,
          keyword: pendingFilter.value.keyword.trim() || undefined,
          severity: pendingFilter.value.severity || undefined,
        },
      },
    )
    pendingRows.value = res?.content || []
    pendingTotal.value = res?.totalElements || 0
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    pendingLoading.value = false
  }
}

function searchPending() {
  pendingPage.value = 0
  loadPendingVulns()
}

function resetPending() {
  pendingFilter.value = { keyword: '', severity: '' }
  pendingPage.value = 0
  loadPendingVulns()
}

function onPendingPageChange(current) {
  pendingPage.value = Math.max(0, current - 1)
  loadPendingVulns()
}

function onPendingSizeChange(size) {
  pendingSize.value = size
  pendingPage.value = 0
  loadPendingVulns()
}

async function loadProfile() {
  if (!scopeId.value) {
    ElMessage.warning(`请选择${scopeSelectLabel.value}`)
    return
  }
  loading.value = true
  try {
    const [overviewRes, trendsRes] = await Promise.all([
      http.get(`/security-profiles/${scopeType.value}/${scopeId.value}/overview`, {
        params: { granularity: granularity.value },
      }),
      http.get(`/security-profiles/${scopeType.value}/${scopeId.value}/trends`, {
        params: { granularity: granularity.value },
      }),
    ])
    overview.value = overviewRes
    trends.value = trendsRes
    pendingPage.value = 0
    await loadPendingVulns()
  } catch (err) {
    ElMessage.error(err.message)
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  if (!hasPerm('profile.security') && !hasPerm('profile.security.query')) {
    ElMessage.warning('无漏洞画像权限')
    await router.replace('/assets/projects')
    return
  }
  try {
    const [projectList, systemList, subsystemList] = await Promise.all([
      fetchProjects(),
      fetchAppSystems(),
      fetchAppSubsystems(),
    ])
    projects.value = projectList || []
    appSystems.value = systemList || []
    subsystems.value = subsystemList || []
    if (!scopeId.value) {
      scopeId.value = scopeOptions.value[0]?.id
    }
  } catch (err) {
    ElMessage.error(err.message)
  }
  await loadProfile()
})

watch(
  () => [route.query.scopeType, route.query.scopeId],
  () => {
    if (route.query.scopeType) scopeType.value = String(route.query.scopeType)
    if (route.query.scopeId) scopeId.value = Number(route.query.scopeId)
    loadProfile()
  },
)
</script>

<style scoped>
.profile-page {
  color: var(--el-text-color-primary);
}
.page-topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
  flex-wrap: wrap;
  gap: 12px;
}
.title-with-back {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
}
.page-title-lg {
  margin: 0;
  font-size: 20px;
}
.back-btn {
  flex-shrink: 0;
}
.back-arrow {
  margin-right: 2px;
}
.proto-card {
  background: var(--bg-elevated);
  border-radius: 8px;
}
.proto-card :deep(.el-card__body) {
  padding: 16px 20px;
}
.mb-16 {
  margin-bottom: 16px;
}
.mb-12 {
  margin-bottom: 12px;
}
.scope-banner {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 14px;
  line-height: 1.5;
}
.scope-label {
  color: var(--el-text-color-secondary);
  flex-shrink: 0;
}
.scope-value {
  color: var(--el-text-color-primary);
  font-weight: 600;
}
.overview-title {
  margin: 0 0 12px;
  font-size: 16px;
}
.stat-row {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 16px;
}
.stat-card {
  background: var(--bg-elevated);
  border: 1px solid #ebeef5;
  border-radius: 8px;
  padding: 14px 16px;
}
.stat-label {
  color: var(--el-text-color-secondary);
  font-size: 13px;
}
.stat-value {
  margin-top: 8px;
  font-size: 26px;
  font-weight: 650;
}
.dist-layout {
  display: grid;
  grid-template-columns: minmax(240px, 320px) minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}
.dist-bar-item {
  margin-bottom: 12px;
}
.dist-bar-head {
  display: flex;
  justify-content: space-between;
  font-size: 12px;
  margin-bottom: 4px;
  gap: 8px;
}
.dist-child-name {
  color: var(--el-text-color-regular);
}
.ellipsis {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.muted {
  color: var(--el-text-color-secondary);
}
.trends-title {
  font-size: 14px;
  font-weight: 600;
  margin: 4px 0 12px;
}
.trend-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
  margin-bottom: 16px;
}
.trend-card {
  background: var(--bg-elevated);
  border: 1px solid #ebeef5;
  border-radius: 8px;
  padding: 14px 16px;
}
.trend-card-h {
  font-size: 14px;
  font-weight: 600;
  margin-bottom: 8px;
}
.mini-line-svg {
  width: 100%;
  height: 180px;
  display: block;
}
.pending-filter {
  margin-bottom: 8px;
}
.pending-pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}
@media (max-width: 1100px) {
  .stat-row {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
  .dist-layout {
    grid-template-columns: 1fr;
  }
}
@media (max-width: 640px) {
  .stat-row,
  .trend-grid {
    grid-template-columns: repeat(1, minmax(0, 1fr));
  }
}
</style>
