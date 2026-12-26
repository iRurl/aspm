<script setup>
import { ref, computed, onMounted, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import { fetchScanTasks, fetchScanTaskDetail, compareScanTasks } from '@/api/discovery';
import { severityLabel, severityTagType } from '@/utils/severity';
import { hasPerm } from '@/stores/auth';

const route = useRoute();
const router = useRouter();

// ---------- 页面状态 ----------
const tasks = ref([]); // 可选择的扫描任务列表
const dimension = ref('job'); // 对比维度：job-同步作业，task-任务全量
const baseTaskId = ref();
const targetTaskId = ref();
const baseJobId = ref();
const targetJobId = ref();

const baseJobs = ref([]);
const targetJobs = ref([]);
const baseJobsLoading = ref(false);
const targetJobsLoading = ref(false);

const comparing = ref(false);
const result = ref(null);

const activeMainTab = ref('vuln');
const activeVulnTab = ref('added');
const activeFindingTab = ref('newlyReported');

// ---------- 计算属性：差异分类与汇总 ----------
/** 漏洞层差异 Tab 配置 */
const vulnTabs = computed(() => {
  const diff = result.value?.vulnDiff || {};
  return [
    { key: 'added', label: '新入库', badge: 'danger', rows: diff.added || [] },
    { key: 'fixed', label: '已修复', badge: 'success', rows: diff.fixed || [] },
    { key: 'open', label: '仍开放', badge: 'warning', rows: diff.open || [] },
    { key: 'regressed', label: '回归', badge: 'primary', rows: diff.regressed || [] },
  ];
});

/** 发现层差异 Tab 配置 */
const findingTabs = computed(() => {
  const diff = result.value?.findingDiff || {};
  return [
    { key: 'newlyReported', label: '新增上报', badge: 'danger', rows: diff.newlyReported || [] },
    { key: 'reReported', label: '再次上报', badge: 'warning', rows: diff.reReported || [] },
    { key: 'notReportedAgain', label: '本次未再上报', badge: 'success', rows: diff.notReportedAgain || [] },
    { key: 'updatedIngest', label: '更新入库', badge: 'primary', rows: diff.updatedIngest || [] },
  ];
});

/** 净变化 = 新入库 - 已修复 */
const netChangeText = computed(() => {
  const diff = result.value?.vulnDiff || {};
  const net = (diff.added || []).length - (diff.fixed || []).length;
  return (net > 0 ? '+' : '') + net;
});

// ---------- 工具方法 ----------
/** 格式化日期时间为 YYYY-MM-DD HH:mm:ss */
function formatDateTime(value) {
  if (!value) return '—';
  const d = value instanceof Date ? value : new Date(value);
  if (Number.isNaN(d.getTime())) return String(value);
  const pad = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`;
}

/** 同步作业下拉展示文案 */
function jobOptionLabel(job) {
  const time = formatDateTime(job.finishedAt || job.createdAt);
  return `#${job.id} · ${job.status} · 新增${job.insertedCount}/更新${job.updatedCount} · ${time}`;
}

/** 点击汇总卡片跳转到漏洞层对应 Tab */
function selectVulnCategory(key) {
  activeMainTab.value = 'vuln';
  activeVulnTab.value = key;
}

/** 跳转漏洞详情页 */
function goVulnDetail(vulnId) {
  if (vulnId) router.push(`/vulnerabilities/${vulnId}`);
}

// ---------- 数据加载与交互 ----------
/** 拉取指定任务的同步作业列表（side: 'base' | 'target'） */
async function loadSyncJobs(taskId, side) {
  if (!taskId) {
    if (side === 'base') {
      baseJobs.value = [];
      baseJobId.value = undefined;
    } else {
      targetJobs.value = [];
      targetJobId.value = undefined;
    }
    return;
  }
  if (side === 'base') baseJobsLoading.value = true;
  else targetJobsLoading.value = true;
  try {
    const detail = await fetchScanTaskDetail(taskId);
    const jobs = detail.syncJobs || [];
    if (side === 'base') {
      baseJobs.value = jobs;
      baseJobId.value = jobs[0]?.id;
    } else {
      targetJobs.value = jobs;
      // 与基线同一任务时优先选第二次作业，便于对比相邻两次扫描
      targetJobId.value =
        baseTaskId.value === taskId && jobs.length >= 2 ? jobs[1]?.id : jobs[0]?.id;
    }
  } catch (err) {
    ElMessage.error(err.message);
    if (side === 'base') {
      baseJobs.value = [];
      baseJobId.value = undefined;
    } else {
      targetJobs.value = [];
      targetJobId.value = undefined;
    }
  } finally {
    if (side === 'base') baseJobsLoading.value = false;
    else targetJobsLoading.value = false;
  }
}

function onBaseTaskChange() {
  result.value = null;
  if (dimension.value === 'job') loadSyncJobs(baseTaskId.value, 'base');
}

function onTargetTaskChange() {
  result.value = null;
  if (dimension.value === 'job') loadSyncJobs(targetTaskId.value, 'target');
}

async function onDimensionChange() {
  result.value = null;
  if (dimension.value === 'job') {
    await Promise.all([loadSyncJobs(baseTaskId.value, 'base'), loadSyncJobs(targetTaskId.value, 'target')]);
  } else {
    baseJobId.value = undefined;
    targetJobId.value = undefined;
  }
}

/** 执行扫描对比 */
async function runCompare() {
  if (!baseTaskId.value || !targetTaskId.value) {
    ElMessage.warning('请选择基线与对比任务');
    return;
  }
  if (dimension.value === 'job') {
    if (!baseJobId.value || !targetJobId.value) {
      ElMessage.warning('请选择基线与对比的同步作业');
      return;
    }
    if (baseJobId.value === targetJobId.value) {
      ElMessage.warning('请选择两次不同的同步作业进行对比');
      return;
    }
  }
  comparing.value = true;
  try {
    result.value = await compareScanTasks(baseTaskId.value, targetTaskId.value, 'both', {
      baseJob: dimension.value === 'job' ? baseJobId.value : undefined,
      targetJob: dimension.value === 'job' ? targetJobId.value : undefined,
    });
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    comparing.value = false;
  }
}

// ---------- 初始化与路由联动 ----------
onMounted(async () => {
  try {
    const res = await fetchScanTasks({ page: 0, size: 200 });
    const list = res.content || [];
    tasks.value = list;
    if (route.query.base) {
      baseTaskId.value = Number(route.query.base);
    } else if (list.length >= 1) {
      baseTaskId.value = list[0].id;
    }
    if (list.length >= 2) {
      targetTaskId.value = (list.find((t) => t.id !== baseTaskId.value) || list[1]).id;
    } else {
      targetTaskId.value = baseTaskId.value;
    }
    if (dimension.value === 'job') {
      await Promise.all([
        loadSyncJobs(baseTaskId.value, 'base'),
        loadSyncJobs(targetTaskId.value, 'target'),
      ]);
    }
  } catch (err) {
    ElMessage.error(err.message);
  }
});

watch(
  () => route.query.base,
  async (val) => {
    if (val) {
      baseTaskId.value = Number(val);
      if (dimension.value === 'job') await loadSyncJobs(baseTaskId.value, 'base');
    }
  },
);
</script>

<template>
  <div class="page">
    <h2 class="page-title">扫描对比</h2>

    <div class="card filter-card">
      <el-form class="compare-form" label-width="100px" @submit.prevent>
        <el-form-item label="对比维度">
          <el-radio-group v-model="dimension" @change="onDimensionChange">
            <el-radio-button value="job">同步作业</el-radio-button>
            <el-radio-button value="task">任务全量</el-radio-button>
          </el-radio-group>
        </el-form-item>

        <div class="compare-grid">
          <div class="compare-col">
            <el-form-item label="基线任务" required>
              <el-select
                v-model="baseTaskId"
                filterable
                placeholder="选择任务"
                style="width: 100%"
                @change="onBaseTaskChange"
              >
                <el-option v-for="t in tasks" :key="t.id" :label="`${t.id} - ${t.name}`" :value="t.id" />
              </el-select>
            </el-form-item>
            <el-form-item v-if="dimension === 'job'" label="基线作业" required>
              <el-select
                v-model="baseJobId"
                filterable
                :loading="baseJobsLoading"
                placeholder="选择同步作业"
                style="width: 100%"
              >
                <el-option v-for="job in baseJobs" :key="job.id" :label="jobOptionLabel(job)" :value="job.id" />
              </el-select>
            </el-form-item>
          </div>

          <div class="compare-col">
            <el-form-item label="对比任务" required>
              <el-select
                v-model="targetTaskId"
                filterable
                placeholder="选择任务"
                style="width: 100%"
                @change="onTargetTaskChange"
              >
                <el-option v-for="t in tasks" :key="t.id" :label="`${t.id} - ${t.name}`" :value="t.id" />
              </el-select>
            </el-form-item>
            <el-form-item v-if="dimension === 'job'" label="对比作业" required>
              <el-select
                v-model="targetJobId"
                filterable
                :loading="targetJobsLoading"
                placeholder="选择同步作业"
                style="width: 100%"
              >
                <el-option v-for="job in targetJobs" :key="job.id" :label="jobOptionLabel(job)" :value="job.id" />
              </el-select>
            </el-form-item>
          </div>
        </div>

        <el-form-item label-width="0">
          <el-button
            v-if="hasPerm('discovery.compare.run')"
            type="primary"
            :loading="comparing"
            @click="runCompare"
          >
            对比
          </el-button>
        </el-form-item>
      </el-form>
    </div>

    <template v-if="result">
      <!-- 差异汇总卡片 -->
      <div class="summary-cards">
        <div class="sum-card sum-added" @click="selectVulnCategory('added')">
          <div class="sum-num">{{ result.vulnDiff?.added?.length || 0 }}</div>
          <div class="sum-label">新入库</div>
        </div>
        <div class="sum-card sum-fixed" @click="selectVulnCategory('fixed')">
          <div class="sum-num">{{ result.vulnDiff?.fixed?.length || 0 }}</div>
          <div class="sum-label">已修复</div>
        </div>
        <div class="sum-card sum-open" @click="selectVulnCategory('open')">
          <div class="sum-num">{{ result.vulnDiff?.open?.length || 0 }}</div>
          <div class="sum-label">仍开放</div>
        </div>
        <div class="sum-card sum-regressed" @click="selectVulnCategory('regressed')">
          <div class="sum-num">{{ result.vulnDiff?.regressed?.length || 0 }}</div>
          <div class="sum-label">回归</div>
        </div>
        <div class="sum-card sum-net">
          <div class="sum-num">{{ netChangeText }}</div>
          <div class="sum-label">净变化</div>
        </div>
      </div>

      <div class="card">
        <el-tabs v-model="activeMainTab">
          <!-- 漏洞层 -->
          <el-tab-pane label="漏洞层" name="vuln">
            <el-tabs v-model="activeVulnTab" type="border-card">
              <el-tab-pane v-for="tab in vulnTabs" :key="tab.key" :name="tab.key">
                <template #label>
                  <span>
                    {{ tab.label }}
                    <el-badge :value="tab.rows.length" :type="tab.badge" />
                  </span>
                </template>
                <el-table :data="tab.rows" stripe>
                  <el-table-column prop="vulnerabilityId" label="漏洞 ID" width="90" />
                  <el-table-column label="标题" min-width="220">
                    <template #default="{ row }">
                      <el-link type="primary" @click="goVulnDetail(row.vulnerabilityId)">{{ row.title }}</el-link>
                    </template>
                  </el-table-column>
                  <el-table-column label="级别" width="100">
                    <template #default="{ row }">
                      <el-tag :type="severityTagType(row.severityLevel)" effect="dark" size="small">
                        {{ severityLabel(row.severityLevel) }}
                      </el-tag>
                    </template>
                  </el-table-column>
                  <el-table-column prop="vendorVulnId" label="第三方编号" width="150" />
                  <el-table-column prop="dispositionStatus" label="状态" width="120" />
                </el-table>
                <el-empty v-if="!tab.rows.length" description="无数据" :image-size="60" />
              </el-tab-pane>
            </el-tabs>
          </el-tab-pane>

          <!-- 发现层 -->
          <el-tab-pane label="发现层" name="finding">
            <el-tabs v-model="activeFindingTab" type="border-card">
              <el-tab-pane v-for="tab in findingTabs" :key="tab.key" :name="tab.key">
                <template #label>
                  <span>
                    {{ tab.label }}
                    <el-badge :value="tab.rows.length" :type="tab.badge" />
                  </span>
                </template>
                <el-table :data="tab.rows" stripe>
                  <el-table-column prop="matchKey" label="匹配键" min-width="150" show-overflow-tooltip />
                  <el-table-column label="标题" min-width="200">
                    <template #default="{ row }">
                      <el-link v-if="row.vulnerabilityId" type="primary" @click="goVulnDetail(row.vulnerabilityId)">
                        {{ row.title }}
                      </el-link>
                      <span v-else>{{ row.title }}</span>
                    </template>
                  </el-table-column>
                  <el-table-column label="级别" width="100">
                    <template #default="{ row }">
                      <el-tag :type="severityTagType(row.severityLevel)" effect="dark" size="small">
                        {{ severityLabel(row.severityLevel) }}
                      </el-tag>
                    </template>
                  </el-table-column>
                  <el-table-column prop="vendorVulnId" label="第三方编号" width="150" />
                  <el-table-column prop="ingestResult" label="入库结果" width="150" />
                </el-table>
                <el-empty v-if="!tab.rows.length" description="无数据" :image-size="60" />
              </el-tab-pane>
            </el-tabs>
          </el-tab-pane>
        </el-tabs>
      </div>
    </template>
  </div>
</template>

<style scoped>
.page {
  color: var(--el-text-color-primary);
}
.page-title {
  margin: 0 0 16px;
  font-size: 20px;
  font-weight: 600;
}
.card {
  background: var(--bg-elevated);
  border-radius: 8px;
  padding: 16px;
  margin-bottom: 16px;
  color: var(--el-text-color-primary);
}
.compare-form {
  max-width: 960px;
}
.compare-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px 24px;
}
.summary-cards {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 12px;
  margin-bottom: 16px;
}
.sum-card {
  background: var(--bg-elevated);
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
  padding: 16px 12px;
  text-align: center;
  cursor: pointer;
  transition: box-shadow 0.2s, transform 0.2s;
}
.sum-card:hover {
  box-shadow: var(--el-box-shadow-light);
  transform: translateY(-2px);
}
.sum-num {
  font-size: 28px;
  font-weight: 700;
  line-height: 1.1;
}
.sum-label {
  margin-top: 6px;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}
.sum-added .sum-num {
  color: var(--el-color-danger);
}
.sum-fixed .sum-num {
  color: var(--el-color-success);
}
.sum-open .sum-num {
  color: var(--el-color-warning);
}
.sum-regressed .sum-num {
  color: var(--el-color-primary);
}
.sum-net {
  cursor: default;
}
.sum-net:hover {
  box-shadow: none;
  transform: none;
}
.sum-net .sum-num {
  color: var(--el-text-color-primary);
}
@media (max-width: 900px) {
  .compare-grid {
    grid-template-columns: 1fr;
  }
  .summary-cards {
    grid-template-columns: repeat(2, 1fr);
  }
}
</style>
