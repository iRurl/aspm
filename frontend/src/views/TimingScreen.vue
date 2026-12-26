<template>
  <div ref="rootEl" class="screen">
    <header class="screen-top">
      <h1>处理时效</h1>
      <div class="screen-tools">
        <div class="lens" role="group" aria-label="统计视角">
          <button
            v-for="item in lensOptions"
            :key="item.key"
            type="button"
            :class="{ active: lens === item.key }"
            @click="switchLens(item.key)"
          >{{ item.label }}</button>
        </div>
        <el-select v-model="range" style="width: 120px" @change="loadTiming">
          <el-option label="近 7 天" value="7d" />
          <el-option label="近 30 天" value="30d" />
          <el-option label="近 90 天" value="90d" />
        </el-select>
        <el-button :loading="loading" @click="loadTiming">刷新</el-button>
        <el-button @click="toggleFullscreen">{{ isFullscreen ? '退出全屏' : '全屏' }}</el-button>
      </div>
    </header>

    <p v-if="errorMsg" class="page-hint">{{ errorMsg }}</p>

    <!-- 顶部 5 个时效 KPI -->
    <section class="kpis" v-loading="loading">
      <article class="kpi">
        <span>还没开单</span>
        <strong>{{ data.notOpened }}</strong>
        <em>已等待 {{ formatDuration(data.notOpenedMedianHours) }}</em>
      </article>
      <article class="kpi">
        <span>开了还没动手</span>
        <strong>{{ data.openedIdle }}</strong>
        <em>发现到开单 {{ formatDuration(data.discoverToOpenMedianHours) }}</em>
      </article>
      <article class="kpi">
        <span>正在办理</span>
        <strong>{{ data.handling }}</strong>
        <em>开单到动手 {{ formatDuration(data.openToStartMedianHours) }}</em>
      </article>
      <article class="kpi">
        <span>期内办完</span>
        <strong>{{ data.closed }}</strong>
        <em>发现到办完 {{ formatDuration(data.discoverToCloseMedianHours) }}</em>
      </article>
      <article class="kpi accent">
        <span>动手到办完</span>
        <strong class="accent-text">{{ formatDuration(data.startToCloseMedianHours) }}</strong>
        <em>中位数 · 近 {{ data.rangeDays }} 天</em>
      </article>
    </section>

    <!-- 主面板：左图表（CSS 条形图）+ 右明细列表 -->
    <section class="board" :class="{ single: lens === 'trend' }">
      <div class="panel">
        <header>{{ leftTitle }}</header>
        <div v-if="isPairedLens" class="legend">
          <span><i class="dot accent-bg"></i>开单到动手</span>
          <span><i class="dot danger-bg"></i>动手到办完</span>
        </div>

        <!-- 双序列（优先级 / 趋势） -->
        <template v-if="isPairedLens">
          <div v-if="pairedRows.length" class="bar-list">
            <div v-for="row in pairedRows" :key="row.name" class="pair-row">
              <div class="pair-label" :title="row.name">{{ row.name }}</div>
              <div class="pair-bars">
                <div class="bar-track" :title="`开单到动手：${formatDuration(row.openToStart)}`">
                  <span class="bar-fill accent-bg" :style="{ width: barWidth(row.openToStart, pairedMax) }"></span>
                  <span class="bar-val">{{ formatDuration(row.openToStart) }}</span>
                </div>
                <div class="bar-track" :title="`动手到办完：${formatDuration(row.startToClose)}`">
                  <span class="bar-fill danger-bg" :style="{ width: barWidth(row.startToClose, pairedMax) }"></span>
                  <span class="bar-val">{{ formatDuration(row.startToClose) }}</span>
                </div>
              </div>
            </div>
          </div>
          <p v-else class="empty">暂无统计数据</p>
        </template>

        <!-- 单序列（总览 / 系统 / 处理人） -->
        <template v-else>
          <div v-if="singleRows.length" class="bar-list">
            <div
              v-for="row in singleRows"
              :key="row.key"
              class="single-row"
              :class="{ clickable: row.clickable }"
              @click="onBarClick(row)"
            >
              <div class="single-label" :title="row.label">{{ row.label }}</div>
              <div class="bar-track">
                <span
                  class="bar-fill"
                  :class="row.colorClass"
                  :style="{ width: barWidth(row.value, singleMax) }"
                ></span>
                <span class="bar-val">{{ row.text }}</span>
              </div>
            </div>
          </div>
          <p v-else class="empty">暂无统计数据</p>
        </template>
      </div>

      <div v-if="lens !== 'trend'" class="panel">
        <header>{{ rightTitle }}</header>

        <!-- 总览：当前停得最久的工单 -->
        <template v-if="lens === 'overview'">
          <button
            v-for="item in data.slowTickets || []"
            :key="item.workOrderId"
            type="button"
            class="slow"
            @click="router.push(`/work-orders/${item.workOrderId}`)"
          >
            <div class="slow-main">
              <b>{{ item.ticketNo }}</b>
              <span class="ellipsis">{{ item.title }}</span>
            </div>
            <div class="slow-meta">
              <span>{{ item.stageName }}</span>
              <strong>{{ formatDuration(item.hours) }}</strong>
            </div>
          </button>
          <p v-if="!(data.slowTickets || []).length" class="empty">当前没有停留中的工单</p>
        </template>

        <!-- 系统：模块当前停留 -->
        <template v-else-if="lens === 'system'">
          <div
            v-for="item in data.modules || []"
            :key="item.systemName + item.name"
            class="slow static"
          >
            <div class="slow-main">
              <b>{{ item.name }}</b>
              <span>{{ item.systemName }}</span>
            </div>
            <div class="slow-meta">
              <span>在办 {{ item.openCount }}</span>
              <strong>{{ formatDuration(item.currentDwellMedianHours) }}</strong>
            </div>
          </div>
          <p v-if="!(data.modules || []).length" class="empty">当前没有在办的模块</p>
        </template>

        <!-- 优先级：当前停留 -->
        <template v-else-if="lens === 'priority'">
          <div v-for="item in data.priorities || []" :key="item.name" class="slow static">
            <div class="slow-main">
              <b>{{ item.name }}</b>
              <span>在办 {{ item.openCount }} · 期内办完 {{ item.closed }}</span>
            </div>
            <div class="slow-meta">
              <span>当前停留</span>
              <strong>{{ formatDuration(item.currentDwellMedianHours) }}</strong>
            </div>
          </div>
        </template>

        <!-- 处理人：在办负荷 -->
        <template v-else>
          <button
            v-for="item in data.assignees || []"
            :key="item.name"
            type="button"
            class="slow"
            :disabled="!item.workOrderId"
            @click="item.workOrderId && router.push(`/work-orders/${item.workOrderId}`)"
          >
            <div class="slow-main">
              <b>{{ item.name }}</b>
              <span>在办 {{ item.openCount }} · 未动手 {{ item.idleCount }}</span>
            </div>
            <div class="slow-meta">
              <span>{{ item.longestStage || '当前停留' }}</span>
              <strong>{{ formatDuration(item.longestHours) }}</strong>
            </div>
          </button>
          <p v-if="!(data.assignees || []).length" class="empty">当前没有在办的处理人</p>
        </template>
      </div>
    </section>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import http from '@/api/http'

const lensOptions = [
  { key: 'overview', label: '总览' },
  { key: 'system', label: '系统' },
  { key: 'priority', label: '优先级' },
  { key: 'assignee', label: '处理人' },
  { key: 'trend', label: '趋势' },
]

const router = useRouter()
const rootEl = ref(null)
const range = ref('30d')
const lens = ref('overview')
const loading = ref(false)
const errorMsg = ref('')
const isFullscreen = ref(false)
const data = ref({
  rangeDays: 30,
  notOpened: 0,
  notOpenedMedianHours: null,
  openedIdle: 0,
  handling: 0,
  closed: 0,
  discoverToOpenMedianHours: null,
  openToStartMedianHours: null,
  startToCloseMedianHours: null,
  discoverToCloseMedianHours: null,
  stages: [],
  slowTickets: [],
  systems: [],
  modules: [],
  priorities: [],
  assignees: [],
  trends: [],
})

let refreshTimer = null

const isPairedLens = computed(() => lens.value === 'priority' || lens.value === 'trend')

const leftTitle = computed(() => {
  if (lens.value === 'system') return '系统 · 发现到办完'
  if (lens.value === 'priority') return '优先级 · 开单到动手 / 动手到办完'
  if (lens.value === 'assignee') return '处理人 · 在办张数'
  if (lens.value === 'trend') return '发现到动手、动手到办完'
  return '节点停留'
})

const rightTitle = computed(() => {
  if (lens.value === 'system') return '模块 · 当前停留'
  if (lens.value === 'priority') return '各优先级当前停留'
  if (lens.value === 'assignee') return '在办负荷'
  return '当前停得最久'
})

// 单序列条形图数据
const singleRows = computed(() => {
  if (lens.value === 'system') {
    return (data.value.systems || []).map((s, i) => ({
      key: s.id ?? `${s.name}-${i}`,
      label: s.name,
      value: s.discoverToCloseMedianHours || 0,
      text: formatDuration(s.discoverToCloseMedianHours),
      colorClass: 'accent-bg',
      clickable: false,
    }))
  }
  if (lens.value === 'assignee') {
    return (data.value.assignees || []).map((a, i) => ({
      key: a.name || i,
      label: a.name,
      value: a.openCount || 0,
      text: `${a.openCount || 0} 张`,
      colorClass: 'accent-bg',
      clickable: false,
    }))
  }
  // overview：节点停留中位数，点击跳转最慢工单
  return (data.value.stages || []).map((s, i) => ({
    key: s.code || `${s.name}-${i}`,
    label: s.name,
    value: s.medianHours || 0,
    text: formatDuration(s.medianHours),
    colorClass: 'accent-bg',
    workOrderId: s.slowWorkOrderId,
    clickable: !!s.slowWorkOrderId,
  }))
})

const singleMax = computed(() => Math.max(1, ...singleRows.value.map((r) => r.value || 0)))

const pairedRows = computed(() => {
  const source = lens.value === 'trend' ? data.value.trends : data.value.priorities
  return (source || []).map((item) => ({
    name: item.name,
    openToStart: item.openToStartMedianHours || 0,
    startToClose: item.startToCloseMedianHours || 0,
  }))
})

const pairedMax = computed(() =>
  Math.max(1, ...pairedRows.value.flatMap((r) => [r.openToStart, r.startToClose])),
)

// 时长格式化：小于 1 小时显示分钟，小于 48 小时显示小时，否则显示天
function formatDuration(hours) {
  if (hours == null) return '-'
  if (hours < 1) return `${Math.max(1, Math.round(hours * 60))} 分钟`
  if (hours < 48) return `${Math.round(hours * 10) / 10} 小时`
  return `${Math.round((hours / 24) * 10) / 10} 天`
}

function barWidth(value, max) {
  return `${Math.min(100, Math.max(0, ((value || 0) / (max || 1)) * 100))}%`
}

function switchLens(nextLens) {
  lens.value = nextLens
}

function onBarClick(row) {
  if (row.clickable && row.workOrderId) {
    router.push(`/work-orders/${row.workOrderId}`)
  }
}

async function loadTiming() {
  loading.value = true
  errorMsg.value = ''
  try {
    const res = await http.get('/work-orders/timing', { params: { range: range.value } })
    data.value = { ...data.value, ...res }
  } catch (err) {
    errorMsg.value = err.message
  } finally {
    loading.value = false
  }
}

function onFullscreenChange() {
  isFullscreen.value = document.fullscreenElement === rootEl.value
}

async function toggleFullscreen() {
  if (!rootEl.value) return
  if (document.fullscreenElement === rootEl.value) {
    await document.exitFullscreen()
  } else {
    await rootEl.value.requestFullscreen()
  }
}

onMounted(() => {
  loadTiming()
  // 每 60 秒自动刷新
  refreshTimer = window.setInterval(loadTiming, 60000)
  document.addEventListener('fullscreenchange', onFullscreenChange)
})

onBeforeUnmount(() => {
  window.clearInterval(refreshTimer)
  document.removeEventListener('fullscreenchange', onFullscreenChange)
})
</script>

<style scoped>
.screen {
  min-height: 100%;
  color: var(--el-text-color-primary);
}
.screen:fullscreen {
  overflow: auto;
  background: var(--subtle-bg);
  padding: 24px;
}
.screen-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
  margin-bottom: 18px;
  flex-wrap: wrap;
}
.screen-top h1 {
  margin: 0;
  font-size: 26px;
}
.screen-tools {
  display: flex;
  gap: 8px;
  align-items: center;
  flex-wrap: wrap;
  justify-content: flex-end;
}
.lens {
  display: inline-flex;
  padding: 2px;
  border: 1px solid #dcdfe6;
  border-radius: 999px;
  background: var(--bg-elevated);
}
.lens button {
  border: 0;
  background: transparent;
  color: var(--el-text-color-secondary);
  font: inherit;
  font-size: 13px;
  padding: 4px 12px;
  border-radius: 999px;
  cursor: pointer;
}
.lens button.active {
  background: var(--el-color-primary);
  color: #fff;
}
.page-hint {
  color: var(--el-color-danger);
  margin: 0 0 12px;
}
.kpis {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 12px;
}
.kpi {
  padding: 16px 18px 14px;
  border: 1px solid #ebeef5;
  border-radius: 8px;
  background: var(--bg-elevated);
}
.kpi span,
.kpi em {
  display: block;
  color: var(--el-text-color-secondary);
  font-style: normal;
  font-size: 13px;
}
.kpi strong {
  display: block;
  margin: 8px 0 6px;
  font-size: 34px;
  line-height: 1.2;
  font-weight: 700;
}
.kpi.accent .accent-text {
  color: var(--el-color-primary);
  font-size: 28px;
}
.board {
  display: grid;
  grid-template-columns: minmax(0, 1.4fr) minmax(320px, 0.8fr);
  gap: 12px;
  margin-top: 12px;
}
.board.single {
  grid-template-columns: 1fr;
}
.panel {
  border: 1px solid #ebeef5;
  border-radius: 8px;
  background: var(--bg-elevated);
  padding: 14px 16px 16px;
  min-height: 460px;
}
.panel > header {
  font-size: 16px;
  font-weight: 650;
  margin-bottom: 12px;
}
.legend {
  display: flex;
  gap: 16px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  margin-bottom: 12px;
}
.dot {
  display: inline-block;
  width: 8px;
  height: 8px;
  border-radius: 50%;
  margin-right: 6px;
}
.accent-bg {
  background: #2f6fed;
}
.danger-bg {
  background: #ef4444;
}
.bar-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.single-row {
  display: flex;
  align-items: center;
  gap: 12px;
}
.single-row.clickable {
  cursor: pointer;
}
.single-label {
  width: 120px;
  flex-shrink: 0;
  font-size: 12px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.bar-track {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  height: 18px;
  background: var(--subtle-bg);
  border-radius: 4px;
}
.bar-fill {
  display: block;
  height: 100%;
  border-radius: 4px;
}
.bar-val {
  margin-left: 8px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  white-space: nowrap;
}
.pair-row {
  display: flex;
  gap: 12px;
  align-items: center;
}
.pair-label {
  width: 120px;
  flex-shrink: 0;
  font-size: 13px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.pair-bars {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.slow {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  width: 100%;
  margin: 0 0 8px;
  padding: 12px;
  border: 1px solid #ebeef5;
  border-radius: 8px;
  background: var(--bg-elevated);
  color: var(--el-text-color-primary);
  text-align: left;
  cursor: pointer;
  font: inherit;
}
.slow:hover:not(:disabled):not(.static) {
  border-color: var(--el-color-primary);
}
.slow:disabled {
  cursor: default;
}
.slow.static {
  cursor: default;
}
.slow-main {
  min-width: 0;
}
.slow b {
  display: block;
  font-size: 14px;
}
.slow span {
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
.ellipsis {
  display: block;
  max-width: 360px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.slow-meta {
  text-align: right;
  flex-shrink: 0;
}
.slow-meta strong {
  display: block;
  font-size: 20px;
}
.empty {
  color: var(--el-text-color-secondary);
  font-size: 13px;
}
@media (max-width: 1100px) {
  .kpis {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .board {
    grid-template-columns: 1fr;
  }
}
</style>
