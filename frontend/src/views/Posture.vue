<template>
  <div class="page posture-page">
    <div class="page-topbar">
      <h1 class="page-title-lg">漏洞态势</h1>
      <div class="toolbar-actions">
        <el-select v-model="range" style="width: 140px" @change="loadOverview">
          <el-option label="近 7 天" value="7d" />
          <el-option label="近 30 天" value="30d" />
          <el-option label="近 90 天" value="90d" />
        </el-select>
        <el-select
          v-model="projectId"
          clearable
          placeholder="我的数据范围 · 全部"
          style="width: 220px"
          @change="loadOverview"
        >
          <el-option v-for="p in projects" :key="p.id" :label="p.name" :value="p.id" />
        </el-select>
        <el-button :loading="loading" @click="loadOverview">刷新</el-button>
      </div>
    </div>

    <div class="page-body">
      <div v-if="errorMsg" class="page-hint">{{ errorMsg }}</div>

      <!-- 顶部 6 个可点击 KPI 卡片 -->
      <div class="kpi-row">
        <button
          v-for="card in kpiCards"
          :key="card.key"
          type="button"
          class="kpi-card"
          :class="card.tone"
          @click="go(card.to)"
        >
          <div class="kpi-label">{{ card.label }}</div>
          <div class="kpi-value">{{ card.value }}</div>
          <div class="kpi-sub">{{ card.sub }}</div>
        </button>
      </div>

      <!-- 第一行：应用系统排行 + 存量趋势 -->
      <div class="mid-grid">
        <el-card shadow="never" class="proto-card">
          <template #header>
            <div class="card-head">
              <span>应用系统待跟踪 Top</span>
              <el-button link type="primary" @click="go('/assets/app-systems')">资产库</el-button>
            </div>
          </template>
          <div class="legend">
            <span><i class="legend-dot accent-bg"></i>待跟踪</span>
            <span><i class="legend-dot danger-bg"></i>高危+</span>
          </div>
          <div v-if="systemTopRows.length" class="rank-list">
            <div v-for="item in systemTopRows" :key="item.id" class="rank-row">
              <div class="rank-name" :title="item.name">{{ item.name }}</div>
              <div class="rank-bars">
                <div
                  class="bar-line clickable"
                  title="点击查看看待跟踪漏洞"
                  @click="openSystemVulns(item.id, '待跟踪')"
                >
                  <span class="bar-fill accent-bg" :style="{ width: barWidth(item.pending, systemMax) }"></span>
                  <span class="bar-num">{{ item.pending || 0 }}</span>
                </div>
                <div
                  class="bar-line clickable"
                  title="点击查询高危及以上未关闭漏洞"
                  @click="openSystemVulns(item.id, '高危+')"
                >
                  <span class="bar-fill danger-bg" :style="{ width: barWidth(item.high, systemMax) }"></span>
                  <span class="bar-num">{{ item.high || 0 }}</span>
                </div>
              </div>
            </div>
          </div>
          <el-empty v-else description="暂无应用系统统计数据" :image-size="64" />
        </el-card>

        <el-card shadow="never" class="proto-card">
          <template #header>
            <div class="card-head">
              <span>存量 / 新增 / 关闭</span>
              <span class="muted">{{ granularityLabel }}</span>
            </div>
          </template>
          <div class="legend">
            <span v-for="s in stockTrendSeries" :key="s.name">
              <i class="legend-dot" :style="{ background: s.color }"></i>{{ s.name }}
            </span>
          </div>
          <LineChart
            :labels="stockTrend?.labels || []"
            :series="stockTrendSeries"
          />
        </el-card>
      </div>

      <!-- 第二行：高危漏洞名称排行 + 高危趋势 -->
      <div class="mid-grid">
        <el-card shadow="never" class="proto-card">
          <template #header>
            <div class="card-head">
              <span>高危及以上漏洞名称排行</span>
              <el-button link type="primary" @click="openHighVulns()">漏洞列表</el-button>
            </div>
          </template>
          <div v-if="highNameRows.length" class="name-rank-list">
            <button
              v-for="item in highNameRows"
              :key="item.name"
              type="button"
              class="name-rank-item"
              :title="item.name"
              @click="openHighVulns(item.name)"
            >
              <span class="name-rank-text">{{ item.name }}</span>
              <el-tag size="small" :type="severityTagType(item.severity)" effect="plain">
                {{ severityLabel(item.severity) }}
              </el-tag>
              <span class="name-rank-bar">
                <span
                  class="bar-fill"
                  :class="item.severity === 'CRITICAL' ? 'critical-bg' : 'high-bg'"
                  :style="{ width: barWidth(item.open, nameMax) }"
                ></span>
              </span>
              <strong class="name-rank-count">{{ item.open || 0 }}</strong>
            </button>
          </div>
          <el-empty v-else description="暂无高危及以上未关闭漏洞排行" :image-size="64" />
        </el-card>

        <el-card shadow="never" class="proto-card">
          <template #header>
            <div class="card-head">
              <span>高危及以上发展趋势</span>
              <span class="muted">未关闭 · {{ granularityLabel }}</span>
            </div>
          </template>
          <div class="legend">
            <span v-for="s in highTrendSeries" :key="s.name">
              <i class="legend-dot" :style="{ background: s.color }"></i>{{ s.name }}
            </span>
          </div>
          <LineChart
            :labels="highTrend?.labels || []"
            :series="highTrendSeries"
          />
        </el-card>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, h } from 'vue'
import { useRouter } from 'vue-router'
import http from '@/api/http'
import { fetchProjects } from '@/api/asset'
import { severityLabel, severityTagType } from '@/utils/severity'

// 纯 SVG 折线图子组件（零额外依赖，便于长期维护）
const LineChart = {
  name: 'LineChart',
  props: {
    labels: { type: Array, default: () => [] },
    series: { type: Array, default: () => [] },
  },
  setup(props) {
    const W = 600
    const H = 230
    const PAD = { left: 38, right: 14, top: 14, bottom: 30 }

    return () => {
      const labels = props.labels || []
      const maxVal = Math.max(
        1,
        ...props.series.flatMap((s) => (s.data || []).map((v) => Number(v) || 0)),
      )
      const innerW = W - PAD.left - PAD.right
      const innerH = H - PAD.top - PAD.bottom
      const count = Math.max(labels.length, 1)
      const xAt = (i) => PAD.left + (count <= 1 ? innerW / 2 : (i * innerW) / (count - 1))
      const yAt = (v) => PAD.top + innerH - ((Number(v) || 0) / maxVal) * innerH

      const children = []
      // 横向网格线与刻度
      for (const ratio of [0, 0.5, 1]) {
        const y = yAt(maxVal * ratio)
        children.push(
          h('line', { x1: PAD.left, x2: W - PAD.right, y1: y, y2: y, stroke: 'var(--border)', 'stroke-width': 1 }),
          h('text', { x: PAD.left - 6, y: y + 4, 'text-anchor': 'end', fill: '#6b7280', 'font-size': 10 }, String(Math.round(maxVal * ratio))),
        )
      }
      if (!labels.length) {
        children.push(
          h('text', { x: W / 2, y: H / 2, 'text-anchor': 'middle', fill: '#9ca3af', 'font-size': 13 }, '暂无趋势数据'),
        )
      }
      // 横轴抽稀标签
      const labelStep = Math.max(1, Math.ceil(labels.length / 6))
      labels.forEach((label, i) => {
        if (i % labelStep === 0 || i === labels.length - 1) {
          children.push(
            h('text', { x: xAt(i), y: H - 8, 'text-anchor': 'middle', fill: '#6b7280', 'font-size': 10 }, String(label)),
          )
        }
      })
      // 折线
      for (const s of props.series) {
        const pts = (s.data || []).map((v, i) => `${xAt(i).toFixed(1)},${yAt(v).toFixed(1)}`).join(' ')
        children.push(
          h('polyline', {
            points: pts,
            fill: 'none',
            stroke: s.color,
            'stroke-width': 2,
            'stroke-linejoin': 'round',
            'stroke-linecap': 'round',
          }),
        )
      }
      return h('svg', { viewBox: `0 0 ${W} ${H}`, class: 'svg-line-chart' }, children)
    }
  },
}

const router = useRouter()
const range = ref('30d')
const projectId = ref(undefined)
const projects = ref([])
const loading = ref(false)
const errorMsg = ref('')
const overview = ref(null)

const granularityLabel = computed(() => (range.value === '7d' ? '按日' : '按周'))

const stockTrend = computed(() => overview.value?.stockTrend)
const highTrend = computed(() => overview.value?.highTrend)

const stockTrendSeries = computed(() => [
  { name: '存量', color: '#38bdf8', data: stockTrend.value?.stock || [] },
  { name: '新增', color: '#ef4444', data: stockTrend.value?.opened || [] },
  { name: '关闭', color: '#2f6fed', data: stockTrend.value?.closed || [] },
])

const highTrendSeries = computed(() => [
  { name: '严重未关闭', color: '#ef4444', data: highTrend.value?.criticalOpen || [] },
  { name: '高危未关闭', color: '#fb923c', data: highTrend.value?.highOpen || [] },
  { name: '新增', color: '#38bdf8', data: highTrend.value?.opened || [] },
  { name: '关闭', color: '#2f6fed', data: highTrend.value?.closed || [] },
])

// 原图 y 轴自下而上渲染，这里按后端 Top 顺序正序展示即可
const systemTopRows = computed(() => overview.value?.systemTop || [])
const systemMax = computed(() =>
  Math.max(1, ...systemTopRows.value.flatMap((r) => [Number(r.pending) || 0, Number(r.high) || 0])),
)
const highNameRows = computed(() => overview.value?.highNameRank || [])
const nameMax = computed(() => Math.max(1, ...highNameRows.value.map((r) => Number(r.open) || 0)))

// 6 张 KPI 卡片配置
const kpiCards = computed(() => {
  const k = overview.value?.kpis || {}
  const pending = k.pending ?? 0
  const wow = k.pendingWoW ?? 0
  return [
    {
      key: 'pending',
      label: '待跟踪存量',
      value: String(pending),
      sub: `较上周 ${signedNumber(wow)}`,
      tone: '',
      to: buildVulnUrl({ dispositionStatus: 'PENDING', stockExempt: '1' }),
    },
    {
      key: 'high',
      label: '高危+未关闭',
      value: String(k.highOpen ?? 0),
      sub: `含严重 ${k.criticalOpen ?? 0}`,
      tone: 'danger',
      to: buildVulnUrl({ severity: 'HIGH_PLUS', dispositionStatus: 'OPEN', stockExempt: '1' }),
    },
    {
      key: 'new',
      label: range.value === '7d' ? '近 7 天新增' : range.value === '90d' ? '近 90 天新增' : '近 30 天新增',
      value: String(k.newCount ?? 0),
      sub: `同期关闭 ${k.closedCount ?? 0}`,
      tone: '',
      to: buildVulnUrl({ createdFrom: rangeDates().from, createdTo: rangeDates().to }),
    },
    {
      key: 'reg',
      label: '监管未闭环',
      value: String(k.regulatoryOpen ?? 0),
      sub: `${k.regulatoryOverdue ?? 0} 条已过整改日`,
      tone: 'warn',
      to: buildVulnUrl({ regulatory: 'true', dispositionStatus: 'OPEN', stockExempt: '1' }),
    },
    {
      key: 'wo',
      label: '超期工单',
      value: String(k.workOrderOverdue ?? 0),
      sub: `待审批 ${k.workOrderPendingApproval ?? 0}`,
      tone: 'warn',
      to: '/work-orders/todos?view=OVERDUE',
    },
    {
      key: 'gate',
      label: '门禁失败',
      value: String(k.gateFail ?? 0),
      sub: '近 7 天任务',
      tone: '',
      to: buildGateUrl(),
    },
  ]
})

function signedNumber(n) {
  return n > 0 ? `+${n}` : n < 0 ? String(n) : '0'
}

function barWidth(val, max) {
  const pct = Math.min(100, Math.max(0, ((Number(val) || 0) / (max || 1)) * 100))
  return `${pct}%`
}

// 按 Asia/Shanghai 时区输出 yyyy-MM-dd（daysAgo 天前）
function dateDaysAgo(daysAgo) {
  const d = new Date(Date.now() - daysAgo * 864e5)
  return new Intl.DateTimeFormat('en-CA', {
    timeZone: 'Asia/Shanghai',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).format(d)
}

function rangeDates() {
  const days = range.value === '7d' ? 6 : range.value === '90d' ? 89 : 29
  return { from: dateDaysAgo(days), to: dateDaysAgo(0) }
}

function buildGateUrl() {
  const params = new URLSearchParams({
    gateResult: 'FAIL',
    gateFrom: dateDaysAgo(6),
    gateTo: dateDaysAgo(0),
    postureScope: '1',
  })
  if (projectId.value) params.set('projectAssetId', String(projectId.value))
  return `/discovery/tasks?${params}`
}

function buildVulnUrl(extra = {}) {
  const params = new URLSearchParams(extra)
  if (projectId.value) params.set('projectAssetId', String(projectId.value))
  const qs = params.toString()
  return qs ? `/vulnerabilities?${qs}` : '/vulnerabilities'
}

function go(to) {
  router.push(to)
}

function openHighVulns(title) {
  const query = { severity: 'HIGH_PLUS', dispositionStatus: 'OPEN', stockExempt: '1' }
  if (title) query.title = title
  router.push(buildVulnUrl(query))
}

function openSystemVulns(systemId, seriesName) {
  const query =
    seriesName === '高危+'
      ? { severity: 'HIGH_PLUS', dispositionStatus: 'OPEN', stockExempt: '1' }
      : { dispositionStatus: 'PENDING', stockExempt: '1' }
  if (systemId) query.appSystemId = String(systemId)
  router.push(buildVulnUrl(query))
}

async function loadOverview() {
  loading.value = true
  errorMsg.value = ''
  try {
    overview.value = await http.get('/posture/overview', {
      params: { range: range.value, projectId: projectId.value || undefined },
    })
  } catch (err) {
    errorMsg.value = err.message || '加载失败'
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  try {
    projects.value = (await fetchProjects()) || []
  } catch {
    projects.value = []
  }
  await loadOverview()
})
</script>

<style scoped>
.posture-page {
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
.page-title-lg {
  margin: 0;
  font-size: 20px;
}
.toolbar-actions {
  display: flex;
  gap: 8px;
  align-items: center;
}
.page-hint {
  margin-bottom: 12px;
  padding: 10px 14px;
  border-radius: 8px;
  background: #fef2f2;
  color: #dc2626;
  font-size: 13px;
}
.kpi-row {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 16px;
}
.kpi-card {
  text-align: left;
  background: var(--bg-elevated);
  border: 1px solid var(--border);
  border-radius: 8px;
  padding: 14px 16px;
  cursor: pointer;
  color: var(--el-text-color-primary);
  font: inherit;
  transition: box-shadow 0.15s ease;
}
.kpi-card:hover {
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.08);
}
.kpi-card.danger {
  border-color: rgba(248, 113, 113, 0.35);
}
.kpi-card.warn {
  border-color: rgba(251, 191, 36, 0.35);
}
.kpi-label {
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
.kpi-value {
  margin-top: 6px;
  font-size: 26px;
  font-weight: 650;
}
.kpi-card.danger .kpi-value {
  color: var(--el-color-danger);
}
.kpi-card.warn .kpi-value {
  color: var(--el-color-warning);
}
.kpi-sub {
  margin-top: 6px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.mid-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
  margin-bottom: 16px;
}
.proto-card {
  background: var(--bg-elevated);
  border-radius: 8px;
}
.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.muted {
  color: var(--el-text-color-secondary);
  font-size: 12px;
  font-weight: 400;
}
.legend {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  margin-bottom: 8px;
}
.legend-dot {
  display: inline-block;
  width: 8px;
  height: 8px;
  border-radius: 50%;
  margin-right: 5px;
}
.accent-bg {
  background: #2f6fed;
}
.danger-bg {
  background: #ef4444;
}
.critical-bg {
  background: #f87171;
}
.high-bg {
  background: #fb923c;
}
.rank-list {
  min-height: 250px;
}
.rank-row {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 10px;
}
.rank-name {
  width: 110px;
  flex-shrink: 0;
  font-size: 12px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.rank-bars {
  flex: 1;
  min-width: 0;
}
.bar-line {
  display: flex;
  align-items: center;
  height: 12px;
  margin: 4px 0;
  background: var(--subtle-bg);
  border-radius: 3px;
}
.bar-line.clickable {
  cursor: pointer;
}
.bar-fill {
  display: block;
  height: 100%;
  border-radius: 3px;
  min-width: 0;
}
.bar-num {
  margin-left: 6px;
  font-size: 11px;
  color: var(--el-text-color-secondary);
  flex-shrink: 0;
}
.name-rank-list {
  min-height: 250px;
}
.name-rank-item {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  padding: 7px 4px;
  border: none;
  border-bottom: 1px dashed #f0f0f0;
  background: transparent;
  cursor: pointer;
  font: inherit;
  color: var(--el-text-color-primary);
  text-align: left;
}
.name-rank-item:hover .name-rank-text {
  color: var(--el-color-primary);
}
.name-rank-text {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
}
.name-rank-bar {
  width: 90px;
  height: 8px;
  background: var(--subtle-bg);
  border-radius: 4px;
  overflow: hidden;
  flex-shrink: 0;
}
.name-rank-count {
  width: 32px;
  text-align: right;
  font-size: 13px;
}
.svg-line-chart {
  width: 100%;
  height: 270px;
  display: block;
}
@media (max-width: 1200px) {
  .kpi-row {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
  .mid-grid {
    grid-template-columns: 1fr;
  }
}
@media (max-width: 720px) {
  .kpi-row {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
