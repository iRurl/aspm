<template>
  <div class="page">
    <div class="page-topbar">
      <h1 class="page-title">漏洞信息配置</h1>
      <el-button v-if="canEdit" type="primary" :loading="saving" @click="handleSaveCurrentTab">
        保存
      </el-button>
    </div>

    <div v-loading="loading" class="page-body">
      <section class="config-card">
        <el-tabs v-model="activeTab">
          <!-- 1. 漏洞类型与工具映射 -->
          <el-tab-pane name="types">
            <template #label>
              <span class="tab-label">
                漏洞类型
                <el-popover placement="bottom-start" :width="440" trigger="hover">
                  <template #reference>
                    <button type="button" class="help-btn" aria-label="漏洞类型说明" @click.stop>
                      <el-icon :size="16"><QuestionFilled /></el-icon>
                    </button>
                  </template>
                  <div class="help-pop">
                    在此维护平台漏洞类型（预置 SAST、SCA、渗透测试、Web扫描，可增删自定义类型、改名称、停用）。手工录入和下拉选项来自启用中的类型。Excel「来源类型」填类型编码或名称。任务扫描按下方工具映射落到对应类型；扫描结果若自带类型字段，须与此处编码或名称一致。
                  </div>
                </el-popover>
              </span>
            </template>

            <p class="hint top-hint">
              {{ importHint || '导入填写已启用类型的编码或名称；扫描按工具映射对应到平台类型。' }}
            </p>

            <el-table :data="sourceTypeItems" size="small" class="type-table">
              <el-table-column label="编码" min-width="120">
                <template #default="{ row }">
                  <el-input
                    v-model="row.code"
                    :disabled="!canEdit || row.builtIn"
                    placeholder="如 SAST"
                  />
                </template>
              </el-table-column>
              <el-table-column label="名称" min-width="160">
                <template #default="{ row }">
                  <el-input v-model="row.name" :disabled="!canEdit" placeholder="如 Web扫描" />
                </template>
              </el-table-column>
              <el-table-column label="排序" width="88">
                <template #default="{ row }">
                  <el-input-number
                    v-model="row.sortOrder"
                    :disabled="!canEdit"
                    :min="0"
                    :max="9999"
                    controls-position="right"
                    style="width: 76px"
                  />
                </template>
              </el-table-column>
              <el-table-column label="启用" width="80">
                <template #default="{ row }">
                  <el-switch v-model="row.enabled" :disabled="!canEdit" />
                </template>
              </el-table-column>
              <el-table-column v-if="canEdit" label="" width="56">
                <template #default="{ row, $index }">
                  <el-button
                    v-if="!row.builtIn"
                    type="danger"
                    link
                    :disabled="(row.usedByVulns || 0) > 0 || (row.usedByTools || 0) > 0"
                    @click="sourceTypeItems.splice($index, 1)"
                  >
                    删
                  </el-button>
                </template>
              </el-table-column>
            </el-table>

            <el-button v-if="canEdit" class="add-type-btn" @click="addSourceType">新增类型</el-button>

            <p class="section-label">扫描工具 → 平台漏洞类型</p>
            <p class="hint">
              任务扫描默认按工具类型落到对应平台类型。结果中若带了类型字段，须与上面配置的编码或名称一致。
            </p>
            <el-table :data="toolMaps" size="small" class="type-table">
              <el-table-column prop="name" label="工具类型" min-width="180" />
              <el-table-column prop="code" label="编码" width="140" />
              <el-table-column label="对应漏洞类型" min-width="200">
                <template #default="{ row }">
                  <el-select
                    v-model="row.sourceTypeId"
                    :disabled="!canEdit"
                    clearable
                    placeholder="未映射"
                    style="width: 100%"
                  >
                    <el-option
                      v-for="item in savedSourceTypes"
                      :key="item.id"
                      :label="item.name"
                      :value="item.id"
                    />
                  </el-select>
                </template>
              </el-table-column>
            </el-table>
          </el-tab-pane>

          <!-- 2. 监管漏洞自动关联 -->
          <el-tab-pane name="regulatory">
            <template #label>
              <span class="tab-label">
                监管漏洞自动关联
                <el-popover placement="bottom-start" :width="420" trigger="hover">
                  <template #reference>
                    <button
                      type="button"
                      class="help-btn"
                      aria-label="监管漏洞自动关联说明"
                      @click.stop
                    >
                      <el-icon :size="16"><QuestionFilled /></el-icon>
                    </button>
                  </template>
                  <div class="help-pop">
                    台账与资产漏洞按启用字段比对。编号类为完全相同（忽略大小写）。「影响组件」比对台账影响组件与资产漏洞的组件名/受影响组件。「版本范围」判断资产漏洞的组件版本或系统模块版本是否落在台账范围内，如 &gt;=2.0.0,&lt;2.17.0。两项都启用时须同时满足。同时命中多项时只记录列表中最靠前的类型。关闭自动关联后仅保留手工关联。保存后会对现有台账重新匹配。
                  </div>
                </el-popover>
              </span>
            </template>

            <el-form label-width="110px" class="dedup-form">
              <el-form-item label="启用规则">
                <el-switch v-model="regForm.enabled" :disabled="!canEdit" />
              </el-form-item>
              <el-form-item label="匹配字段" required>
                <div class="col-draft-list" :class="{ readonly: !canEdit }">
                  <div
                    v-for="(item, index) in regDraft"
                    :key="item.key"
                    class="col-draft-row"
                    :class="{
                      'is-dragging': dragIndex === index,
                      'is-hidden-col': !item.visible,
                      'drop-before': overIndex === index && overPosition === 'before',
                      'drop-after': overIndex === index && overPosition === 'after',
                    }"
                    :draggable="canEdit"
                    @dragstart="onDragStart(index, $event)"
                    @dragover.prevent="onDragOver(index, $event)"
                    @drop.prevent="onDrop"
                    @dragend="onDragEnd"
                  >
                    <span class="col-drag-handle">
                      <el-icon :size="16"><Rank /></el-icon>
                    </span>
                    <span class="col-draft-label">{{ item.label }}</span>
                    <div class="col-vis" @mousedown.stop @click.stop>
                      <el-switch
                        v-model="item.visible"
                        :disabled="!canEdit"
                        inline-prompt
                        active-text="启用"
                        inactive-text="停用"
                      />
                    </div>
                  </div>
                </div>
              </el-form-item>
            </el-form>
          </el-tab-pane>

          <!-- 3. 漏洞防重复 -->
          <el-tab-pane name="dedup">
            <template #label>
              <span class="tab-label">
                漏洞防重复
                <el-popover placement="bottom-start" :width="420" trigger="hover">
                  <template #reference>
                    <button type="button" class="help-btn" aria-label="漏洞防重复说明" @click.stop>
                      <el-icon :size="16"><QuestionFilled /></el-icon>
                    </button>
                  </template>
                  <div class="help-pop">
                    同一系统模块且同一版本下，所选字段取值均相同（且均非空）时视为同一条：工具同步更新已有记录，手工录入与 Excel 导入则禁止新增。不另做来源身份比对。勾选「同一工具实例」后，仅同一工具实例才算重复；勾选「代码分支」后，还须来源仓库与分支都一致。即使外部 ID 相同，也不得跨系统、跨模块或跨版本合并。若已关闭漏洞再次导入/同步，将自动重开为「未处置」并刷新发现时间。
                  </div>
                </el-popover>
              </span>
            </template>

            <el-form label-width="110px" class="dedup-form">
              <el-form-item label="启用规则">
                <el-switch v-model="dedupForm.enabled" :disabled="!canEdit" />
              </el-form-item>
              <el-form-item label="匹配字段" required>
                <el-checkbox-group v-model="dedupForm.matchFields" :disabled="!canEdit">
                  <el-checkbox v-for="item in dedupFieldOptions" :key="item.code" :value="item.code">
                    {{ item.label }}
                  </el-checkbox>
                </el-checkbox-group>
              </el-form-item>
            </el-form>
          </el-tab-pane>

          <!-- 4. 自动关闭 -->
          <el-tab-pane name="autoClose">
            <template #label>
              <span class="tab-label">
                自动关闭
                <el-popover placement="bottom-start" :width="420" trigger="hover">
                  <template #reference>
                    <button type="button" class="help-btn" aria-label="自动关闭说明" @click.stop>
                      <el-icon :size="16"><QuestionFilled /></el-icon>
                    </button>
                  </template>
                  <div class="help-pop">
                    针对同一扫描任务（已绑定系统模块与版本）：任务历史上发现过、且本次按所选字段均未再出现的未关闭漏洞，将自动关闭。多字段为同时匹配（均非空）。默认勾选「外部ID」。勾选「代码分支」后才会按来源仓库与分支限定：只关闭当前仓库+当前分支上未再出现的漏洞，改扫其他代码线不会误关。关闭后若再次同步发现，仍可按防重复规则自动重开。
                  </div>
                </el-popover>
              </span>
            </template>

            <el-form label-width="110px" class="dedup-form">
              <el-form-item label="启用规则">
                <el-switch v-model="autoCloseForm.enabled" :disabled="!canEdit" />
              </el-form-item>
              <el-form-item label="匹配字段" required>
                <el-checkbox-group v-model="autoCloseForm.matchFields" :disabled="!canEdit">
                  <el-checkbox v-for="item in dedupFieldOptions" :key="item.code" :value="item.code">
                    {{ item.label }}
                  </el-checkbox>
                </el-checkbox-group>
              </el-form-item>
            </el-form>
          </el-tab-pane>

          <!-- 5. 处置优先级（VPT 评分模型） -->
          <el-tab-pane name="vpt">
            <template #label>
              <span class="tab-label">
                处置优先级
                <el-popover placement="bottom-start" :width="440" trigger="hover">
                  <template #reference>
                    <button type="button" class="help-btn" aria-label="处置优先级说明" @click.stop>
                      <el-icon :size="16"><QuestionFilled /></el-icon>
                    </button>
                  </template>
                  <div class="help-pop">
                    每个领域只取一档，胶囊上的数字是该领域最高分。合计超过总分上限时，计算仍按上限封顶。有 CVSS 时按分数乘倍数；没有 CVSS 时用严重级别分值。暴露面优先用系统模块。保存后全量重算。
                  </div>
                </el-popover>
              </span>
            </template>

            <section class="vpt-card">
              <div class="vpt-card-head">
                <span>计算计划</span>
                <span class="vpt-note">到点后更新清单并全量重算。手动计算不受限制。</span>
              </div>
              <div class="vpt-schedule">
                <span class="vpt-inline-label">启用</span>
                <el-switch v-model="vptForm.scheduleEnabled" :disabled="!canEdit" />
                <span class="vpt-inline-label">周期</span>
                <el-select v-model="vptForm.scheduleCycle" :disabled="!canEdit" style="width: 108px">
                  <el-option label="每天" value="DAILY" />
                  <el-option label="每周" value="WEEKLY" />
                </el-select>
                <template v-if="vptForm.scheduleCycle === 'WEEKLY'">
                  <span class="vpt-inline-label">星期</span>
                  <el-select v-model="vptForm.scheduleWeekday" :disabled="!canEdit" style="width: 108px">
                    <el-option
                      v-for="item in WEEKDAY_OPTIONS"
                      :key="item.value"
                      :label="item.label"
                      :value="item.value"
                    />
                  </el-select>
                </template>
                <span class="vpt-inline-label">时间</span>
                <el-time-picker
                  v-model="scheduleTime"
                  :disabled="!canEdit"
                  format="HH:mm"
                  value-format="HH:mm"
                  placeholder="选择时间"
                  style="width: 128px"
                />
              </div>
            </section>

            <div class="vpt-capsules">
              <div v-for="item in capsules" :key="item.name" class="vpt-capsule">
                <span class="vpt-capsule-name">{{ item.name }}</span>
                <span class="vpt-capsule-score">{{ item.points }}</span>
              </div>
              <div class="vpt-capsule vpt-capsule-sum" :class="{ 'is-over': capsuleTotal > vptForm.scoreCap }">
                <span class="vpt-capsule-name">合计 / 上限</span>
                <span class="vpt-capsule-score">
                  {{ capsuleTotal }}
                  <span class="vpt-capsule-cap">/ {{ vptForm.scoreCap }}</span>
                </span>
              </div>
            </div>
            <p class="vpt-note vpt-note-block">每个领域只取一档。合计超过上限时，计算仍按总分上限封顶。</p>

            <section v-for="group in weightGroups" :key="group.title" class="vpt-card">
              <div class="vpt-card-head">
                <span>{{ group.title }}</span>
                <span class="vpt-note">{{ group.desc }}</span>
              </div>
              <div class="vpt-fields">
                <label v-for="field in group.fields" :key="field.key" class="vpt-field">
                  <span>{{ field.label }}</span>
                  <el-input-number
                    v-model="vptForm[field.key]"
                    :disabled="!canEdit"
                    :min="field.min"
                    :max="field.max"
                    size="small"
                    controls-position="right"
                  />
                </label>
              </div>
            </section>

            <section class="vpt-card">
              <div class="vpt-card-head">
                <span>等级线</span>
                <span class="vpt-note">达到分数线即定级。在野利用命中不低于 P1，外网则为 P0。</span>
              </div>
              <div class="vpt-fields">
                <label v-for="field in LEVEL_FIELDS" :key="field.key" class="vpt-field">
                  <span>{{ field.label }}</span>
                  <el-input-number
                    v-model="vptForm[field.key]"
                    :disabled="!canEdit"
                    :min="field.min"
                    :max="field.max"
                    size="small"
                    controls-position="right"
                  />
                </label>
              </div>
              <div class="vpt-card-head vpt-subhead">
                <span>白名单临期</span>
                <span class="vpt-note">窗口内加分并回到待办。到期后加分消失。天数填 0 则不提前处理。</span>
              </div>
              <div class="vpt-fields">
                <label v-for="field in WHITELIST_FIELDS" :key="field.key" class="vpt-field">
                  <span>{{ field.label }}</span>
                  <el-input-number
                    v-model="vptForm[field.key]"
                    :disabled="!canEdit"
                    :min="field.min"
                    :max="field.max"
                    size="small"
                    controls-position="right"
                  />
                </label>
              </div>
            </section>

            <section class="vpt-card">
              <div class="vpt-card-head">
                <span>处置时限</span>
                <span class="vpt-note">从第一次定级当天起算。未计算不计时限。等级变化后仍从第一次定级起算。</span>
              </div>
              <div class="vpt-schedule">
                <span class="vpt-inline-label">到期自动推进待办</span>
                <el-switch v-model="vptForm.slaPushEnabled" :disabled="!canEdit" />
                <span class="vpt-note">同一模块同时到期的合并成一张工单。已有进行中工单的不再另开。</span>
              </div>
              <div class="vpt-fields">
                <label v-for="field in SLA_FIELDS" :key="field.key" class="vpt-field">
                  <span>{{ field.label }}</span>
                  <el-input-number
                    v-model="vptForm[field.key]"
                    :disabled="!canEdit"
                    :min="field.min"
                    :max="field.max"
                    size="small"
                    controls-position="right"
                  />
                </label>
              </div>
            </section>

            <section class="vpt-card">
              <div class="vpt-card-head">
                <span>外部数据</span>
                <span class="vpt-note">填网址或上传文件。服务器不能上网时用上传。</span>
              </div>
              <div class="vpt-feed">
                <span class="vpt-feed-name">EPSS</span>
                <el-input
                  v-model="vptForm.epssUrl"
                  :disabled="!canEdit"
                  placeholder="https:// 开头的 CSV 或 .gz"
                />
                <el-button :disabled="!canEdit" :loading="importingEpssUrl" @click="importEpssByUrl">
                  从网址导入
                </el-button>
                <el-button :disabled="!canEdit" @click="epssFileRef?.click()">上传文件</el-button>
                <span class="vpt-note">{{ epssStatusText }}</span>
              </div>
              <input
                ref="epssFileRef"
                class="vpt-file"
                type="file"
                accept=".csv,.gz,.txt"
                @change="onEpssFileChange"
              />

              <div class="vpt-feed">
                <span class="vpt-feed-name">在野利用</span>
                <el-input
                  v-model="vptForm.kevUrl"
                  :disabled="!canEdit"
                  placeholder="https:// 开头的 JSON 或 CSV"
                />
                <el-button :disabled="!canEdit" :loading="importingKevUrl" @click="importKevByUrl">
                  从网址导入
                </el-button>
                <el-button :disabled="!canEdit" @click="kevFileRef?.click()">上传文件</el-button>
                <span class="vpt-note">{{ kevStatusText }}</span>
              </div>
              <input
                ref="kevFileRef"
                class="vpt-file"
                type="file"
                accept=".json,.csv,.gz"
                @change="onKevFileChange"
              />
            </section>
          </el-tab-pane>
        </el-tabs>

        <p v-if="!canEdit" class="hint">当前账号无修改权限，仅可查看。</p>
      </section>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue';
import { ElMessage } from 'element-plus';
import { QuestionFilled, Rank } from '@element-plus/icons-vue';
import http from '@/api/http';
import { hasPerm } from '@/stores/auth';
import {
  importEpssFromUrl,
  importKevFromUrl,
  importEpssFeed,
  importKevFeed,
} from '@/api/vuln';

// ---------- 常量定义 ----------
const REG_NUMBER_FIELDS = [
  { code: 'cve_id', label: 'CVE' },
  { code: 'vendor_vuln_id', label: '厂商编号' },
  { code: 'cnvd_id', label: 'CNVD' },
  { code: 'cnnvd_id', label: 'CNNVD' },
];

const REG_DEFAULT_OPTIONS = [
  ...REG_NUMBER_FIELDS,
  { code: 'affected_component', label: '影响组件' },
  { code: 'affected_version_range', label: '版本范围' },
];

const LEVEL_FIELDS = [
  { key: 'scoreCap', label: '总分上限', min: 1, max: 100 },
  { key: 'levelP0', label: 'P0', min: 1, max: 100 },
  { key: 'levelP1', label: 'P1', min: 1, max: 100 },
  { key: 'levelP2', label: 'P2', min: 1, max: 100 },
  { key: 'kevFloorScore', label: '在野利用最低分', min: 0, max: 100 },
  { key: 'kevExposedFloorScore', label: '在野且外网最低分', min: 0, max: 100 },
];

const WHITELIST_FIELDS = [
  { key: 'whitelistSoonDays', label: '窗口天数', min: 0, max: 90 },
  { key: 'whitelistSoonPoints', label: '临期加分', min: 0, max: 100 },
];

const SLA_FIELDS = [
  { key: 'slaP0Days', label: 'P0 天数', min: 1, max: 365 },
  { key: 'slaP1Days', label: 'P1 天数', min: 1, max: 365 },
  { key: 'slaP2Days', label: 'P2 天数', min: 1, max: 365 },
  { key: 'slaP3Days', label: 'P3 天数', min: 1, max: 365 },
];

const WEEKDAY_OPTIONS = [
  { value: 1, label: '周一' },
  { value: 2, label: '周二' },
  { value: 3, label: '周三' },
  { value: 4, label: '周四' },
  { value: 5, label: '周五' },
  { value: 6, label: '周六' },
  { value: 7, label: '周日' },
];

const DEFAULT_VPT_FORM = {
  cvssMultiplier: 5,
  cvssCap: 50,
  severityCritical: 50,
  severityHigh: 38,
  severityMedium: 25,
  severityLow: 12,
  exposurePublic: 20,
  exposureInternal: 8,
  certLevel4: 15,
  certLevel3: 12,
  certLevel2: 9,
  certLevel1: 6,
  certOther: 3,
  regulatoryHit: 10,
  epssMultiplier: 15,
  epssCap: 15,
  scoreCap: 100,
  levelP0: 85,
  levelP1: 65,
  levelP2: 40,
  kevFloorScore: 65,
  kevExposedFloorScore: 85,
  whitelistSoonDays: 7,
  whitelistSoonPoints: 15,
  slaPushEnabled: false,
  slaP0Days: 7,
  slaP1Days: 15,
  slaP2Days: 30,
  slaP3Days: 90,
  scheduleEnabled: true,
  scheduleCycle: 'DAILY',
  scheduleHour: 2,
  scheduleMinute: 40,
  scheduleWeekday: 1,
  epssUrl: 'https://epss.cyentia.com/epss_scores-current.csv.gz',
  kevUrl: 'https://www.cisa.gov/sites/default/files/feeds/known_exploited_vulnerabilities.json',
};

// ---------- 通用状态与权限 ----------
const canEdit = computed(() => hasPerm('system.vuln-config.dedupRule'));
const activeTab = ref('types');
const loading = ref(false);
const saving = ref(false);

// ---------- 漏洞类型与工具映射 ----------
const sourceTypeItems = ref([]);
const toolMaps = ref([]);
const importHint = ref('');

const savedSourceTypes = computed(() => sourceTypeItems.value.filter((item) => item.id != null));

// ---------- 防重复与自动关闭 ----------
const dedupForm = reactive({ enabled: true, matchFields: ['vendor_vuln_id'] });
const autoCloseForm = reactive({ enabled: false, matchFields: ['external_id'] });

const dedupFieldOptions = ref([
  { code: 'tool_instance_id', label: '同一工具实例' },
  { code: 'external_id', label: '外部ID' },
  { code: 'vendor_vuln_id', label: '第三方漏洞编号' },
  { code: 'cve_id', label: 'CVE' },
  { code: 'title', label: '标题' },
  { code: 'fingerprint', label: '指纹' },
  { code: 'repo_branch', label: '代码分支' },
]);

// ---------- 监管漏洞自动关联（支持拖拽排序与启用开关） ----------
const regForm = reactive({
  enabled: true,
  matchFields: REG_NUMBER_FIELDS.map((item) => item.code),
});
const regOptions = ref([...REG_DEFAULT_OPTIONS]);
const regDraft = ref(buildFieldDraft(regForm.matchFields, regOptions.value));

const dragIndex = ref(null);
const overIndex = ref(null);
const overPosition = ref(null);

/** 根据已选字段顺序与候选字段生成草稿列表 */
function buildFieldDraft(selectedCodes, options) {
  const labelMap = new Map(options.map((item) => [item.code, item.label]));
  const seen = new Set();
  const draft = [];
  for (const code of selectedCodes || []) {
    if (!labelMap.has(code) || seen.has(code)) continue;
    seen.add(code);
    draft.push({ key: code, label: labelMap.get(code) || code, visible: true });
  }
  for (const item of options) {
    if (!seen.has(item.code)) {
      draft.push({ key: item.code, label: item.label, visible: false });
    }
  }
  return draft;
}

function enabledDraftKeys(list) {
  return list.filter((item) => item.visible).map((item) => item.key);
}

function resetDragState() {
  dragIndex.value = null;
  overIndex.value = null;
  overPosition.value = null;
}

function onDragStart(index, event) {
  if (!canEdit.value) {
    event.preventDefault();
    return;
  }
  dragIndex.value = index;
  overIndex.value = null;
  overPosition.value = null;
  if (event.dataTransfer) {
    event.dataTransfer.setData('text/plain', regDraft.value[index]?.key || String(index));
    event.dataTransfer.effectAllowed = 'move';
  }
}

/** 计算插入位置（before/after），若与原地相同则不显示插入指示条 */
function getDropTarget(index, event) {
  const rect = event.currentTarget.getBoundingClientRect();
  const pos = event.clientY < rect.top + rect.height / 2 ? 'before' : 'after';
  let target = index + (pos === 'after' ? 1 : 0);
  const from = dragIndex.value;
  if (from < target) target -= 1;
  if (from === target) return null;
  return { index, pos };
}

function onDragOver(index, event) {
  if (dragIndex.value == null) return;
  if (event.dataTransfer) event.dataTransfer.dropEffect = 'move';
  const target = getDropTarget(index, event);
  if (!target) {
    overIndex.value = null;
    overPosition.value = null;
    return;
  }
  overIndex.value = target.index;
  overPosition.value = target.pos;
}

function onDrop() {
  const from = dragIndex.value;
  const to = overIndex.value;
  const pos = overPosition.value;
  if (from == null || to == null || !pos) {
    resetDragState();
    return;
  }
  let insertAt = to + (pos === 'after' ? 1 : 0);
  if (from < insertAt) insertAt -= 1;
  if (from !== insertAt) {
    const next = [...regDraft.value];
    const [moved] = next.splice(from, 1);
    next.splice(insertAt, 0, moved);
    regDraft.value = next;
  }
  resetDragState();
}

function onDragEnd() {
  resetDragState();
}

// ---------- 处置优先级（VPT） ----------
const vptForm = reactive({ ...DEFAULT_VPT_FORM });
const importingEpssUrl = ref(false);
const importingKevUrl = ref(false);
const epssFileRef = ref(null);
const kevFileRef = ref(null);

const scheduleTime = computed({
  get() {
    const hour = String(vptForm.scheduleHour ?? 0).padStart(2, '0');
    const minute = String(vptForm.scheduleMinute ?? 0).padStart(2, '0');
    return `${hour}:${minute}`;
  },
  set(val) {
    const [hour, minute] = (val || '00:00').split(':');
    vptForm.scheduleHour = Number(hour);
    vptForm.scheduleMinute = Number(minute);
  },
});

const weightGroups = computed(() => [
  {
    title: '漏洞本身',
    weight: vptForm.cvssCap,
    desc: '有 CVSS 时按分数乘倍数，不超过上限。没有 CVSS 时用严重级别。',
    fields: [
      { key: 'cvssCap', label: '上限', min: 0, max: 100 },
      { key: 'cvssMultiplier', label: 'CVSS 倍数', min: 0, max: 100 },
      { key: 'severityCritical', label: '严重', min: 0, max: 100 },
      { key: 'severityHigh', label: '高危', min: 0, max: 100 },
      { key: 'severityMedium', label: '中危', min: 0, max: 100 },
      { key: 'severityLow', label: '低危', min: 0, max: 100 },
    ],
  },
  {
    title: '暴露面',
    weight: Math.max(vptForm.exposurePublic, vptForm.exposureInternal),
    desc: '只取外网或内网一档。模块填了互联网暴露就用模块，否则用所属系统。',
    fields: [
      { key: 'exposurePublic', label: '外网', min: 0, max: 100 },
      { key: 'exposureInternal', label: '内网', min: 0, max: 100 },
    ],
  },
  {
    title: '等保级别',
    weight: Math.max(
      vptForm.certLevel4,
      vptForm.certLevel3,
      vptForm.certLevel2,
      vptForm.certLevel1,
      vptForm.certOther,
    ),
    desc: '按所属应用系统的等保级别取一档。',
    fields: [
      { key: 'certLevel4', label: '四级', min: 0, max: 100 },
      { key: 'certLevel3', label: '三级', min: 0, max: 100 },
      { key: 'certLevel2', label: '二级', min: 0, max: 100 },
      { key: 'certLevel1', label: '一级', min: 0, max: 100 },
      { key: 'certOther', label: '未定级', min: 0, max: 100 },
    ],
  },
  {
    title: '监管',
    weight: vptForm.regulatoryHit,
    desc: '命中监管漏洞时加上这一档。',
    fields: [{ key: 'regulatoryHit', label: '命中', min: 0, max: 100 }],
  },
  {
    title: '利用概率',
    weight: vptForm.epssCap,
    desc: 'EPSS 乘倍数后不超过上限。没有 EPSS 时这一档为 0。',
    fields: [
      { key: 'epssCap', label: '上限', min: 0, max: 100 },
      { key: 'epssMultiplier', label: '倍数', min: 0, max: 100 },
    ],
  },
]);

const capsules = computed(() =>
  weightGroups.value.map((group) => ({ name: group.title, points: group.weight })),
);

const capsuleTotal = computed(() =>
  capsules.value.reduce((sum, item) => sum + (Number(item.points) || 0), 0),
);

const epssStatusText = computed(() =>
  vptForm.epssImportedAt
    ? `最近 ${formatDateTime(vptForm.epssImportedAt)}，更新 ${vptForm.epssUpdatedCount ?? 0} 条`
    : '尚未导入',
);

const kevStatusText = computed(() =>
  vptForm.kevImportedAt
    ? `最近 ${formatDateTime(vptForm.kevImportedAt)}，共 ${vptForm.kevCount ?? 0} 条`
    : '尚未导入',
);

/** 格式化日期时间为 YYYY-MM-DD HH:mm:ss */
function formatDateTime(value) {
  if (value == null || value === '') return '—';
  const date = value instanceof Date ? value : new Date(value);
  if (Number.isNaN(date.getTime())) return String(value);
  const pad = (n) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`;
}

// ---------- 数据加载与保存 ----------
async function loadAll() {
  loading.value = true;
  try {
    const [dedupRes, autoCloseRes, regRes, sourceTypeRes, vptRes] = await Promise.all([
      http.get('/system/ingest-skip-rules/primary'),
      http.get('/system/vuln-auto-close-rule'),
      http.get('/system/regulatory-match-rule'),
      http.get('/system/source-types'),
      http.get('/vpt/model'),
    ]);

    applySourceTypeCatalog(sourceTypeRes);

    dedupForm.enabled = !!dedupRes.enabled;
    dedupForm.matchFields = [...(dedupRes.matchFields?.length ? dedupRes.matchFields : ['vendor_vuln_id'])];

    autoCloseForm.enabled = !!autoCloseRes.enabled;
    autoCloseForm.matchFields = [...(autoCloseRes.matchFields?.length ? autoCloseRes.matchFields : ['external_id'])];

    const serverFieldOptions = autoCloseRes.fieldOptions?.length
      ? autoCloseRes.fieldOptions
      : dedupRes.fieldOptions;
    if (serverFieldOptions?.length) {
      dedupFieldOptions.value = serverFieldOptions;
    }

    // 合并默认监管匹配字段与后端补充字段
    const mergedRegOptions = [...REG_DEFAULT_OPTIONS];
    for (const item of regRes.fieldOptions || []) {
      if (!mergedRegOptions.some((opt) => opt.code === item.code)) {
        mergedRegOptions.push(item);
      }
    }
    regOptions.value = mergedRegOptions;
    regForm.enabled = regRes.enabled !== false;
    regForm.matchFields = [
      ...(regRes.matchFields?.length ? regRes.matchFields : REG_NUMBER_FIELDS.map((item) => item.code)),
    ];
    regDraft.value = buildFieldDraft(regForm.matchFields, regOptions.value);

    Object.assign(vptForm, vptRes);
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    loading.value = false;
  }
}

function applySourceTypeCatalog(data) {
  sourceTypeItems.value = (data.items || []).map((item) => ({
    ...item,
    sortOrder: item.sortOrder ?? 0,
    enabled: item.enabled !== false,
  }));
  toolMaps.value = (data.toolMaps || []).map((item) => ({ ...item }));
  importHint.value = data.importHint || '';
}

function addSourceType() {
  const maxSort = sourceTypeItems.value.reduce((max, item) => Math.max(max, item.sortOrder || 0), 0);
  sourceTypeItems.value.push({
    code: '',
    name: '',
    sortOrder: maxSort + 10,
    enabled: true,
    builtIn: false,
  });
}

function buildSourceTypePayload() {
  return {
    items: sourceTypeItems.value.map((item) => ({
      id: item.id,
      code: item.code.trim(),
      name: item.name.trim(),
      sortOrder: item.sortOrder ?? 0,
      enabled: item.enabled !== false,
    })),
    toolMaps: toolMaps.value.map((item) => ({
      id: item.id,
      code: item.code,
      name: item.name,
      sourceTypeId: item.sourceTypeId ?? null,
    })),
  };
}

/** 顶栏保存按钮按当前激活页签分发保存逻辑 */
async function handleSaveCurrentTab() {
  saving.value = true;
  try {
    if (activeTab.value === 'types') {
      await saveSourceTypes();
    } else if (activeTab.value === 'regulatory') {
      await saveRegulatoryRule();
    } else if (activeTab.value === 'dedup') {
      await saveDedupRule();
    } else if (activeTab.value === 'vpt') {
      await saveVptModel();
    } else {
      await saveAutoCloseRule();
    }
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    saving.value = false;
  }
}

async function saveSourceTypes() {
  if (!sourceTypeItems.value.length) {
    ElMessage.warning('至少保留一种漏洞类型');
    return;
  }
  if (sourceTypeItems.value.some((item) => !item.code?.trim() || !item.name?.trim())) {
    ElMessage.warning('请填写漏洞类型的编码和名称');
    return;
  }
  if (!sourceTypeItems.value.some((item) => item.enabled !== false)) {
    ElMessage.warning('至少启用一种漏洞类型');
    return;
  }
  const saved = await http.put('/system/source-types', buildSourceTypePayload());
  applySourceTypeCatalog(saved);
  ElMessage.success('已保存');
}

async function saveDedupRule() {
  if (!dedupForm.matchFields.length) {
    ElMessage.warning('请为防重复至少选择一个匹配字段');
    return;
  }
  const saved = await http.put('/system/ingest-skip-rules/primary', {
    enabled: dedupForm.enabled,
    matchFields: [...dedupForm.matchFields],
  });
  dedupForm.enabled = !!saved.enabled;
  dedupForm.matchFields = [...(saved.matchFields || [])];
  ElMessage.success('已保存');
}

async function saveAutoCloseRule() {
  if (!autoCloseForm.matchFields.length) {
    ElMessage.warning('请为自动关闭至少选择一个匹配字段');
    return;
  }
  const saved = await http.put('/system/vuln-auto-close-rule', {
    enabled: autoCloseForm.enabled,
    matchFields: [...autoCloseForm.matchFields],
  });
  autoCloseForm.enabled = !!saved.enabled;
  autoCloseForm.matchFields = [...(saved.matchFields || [])];
  ElMessage.success('已保存');
}

async function saveRegulatoryRule() {
  const fields = enabledDraftKeys(regDraft.value);
  if (!fields.length) {
    ElMessage.warning('请为监管漏洞自动关联至少启用一个匹配字段');
    return;
  }
  const saved = await http.put(
    '/system/regulatory-match-rule',
    { enabled: regForm.enabled, matchFields: fields },
    { timeout: 120000 },
  );
  regForm.enabled = saved.enabled !== false;
  regForm.matchFields = [...(saved.matchFields || [])];
  regDraft.value = buildFieldDraft(regForm.matchFields, regOptions.value);

  if (saved.rematch) {
    ElMessage.success(
      `已保存，并按新规则重匹配（新增 ${saved.rematch.added ?? 0}，移除 ${saved.rematch.removed ?? 0}）`,
    );
  } else {
    ElMessage.success('已保存');
  }
}

async function saveVptModel() {
  const saved = await http.put('/vpt/model', { ...vptForm });
  Object.assign(vptForm, saved);
  ElMessage.success(saved.message || '已保存');
}

async function refreshVptModel() {
  const latest = await http.get('/vpt/model');
  Object.assign(vptForm, latest);
}

// ---------- EPSS / 在野利用情报导入 ----------
async function importEpssByUrl() {
  importingEpssUrl.value = true;
  try {
    const res = await importEpssFromUrl(vptForm.epssUrl || '');
    ElMessage.success(res.message || `已更新 ${res.updated} 条 EPSS`);
    await refreshVptModel();
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    importingEpssUrl.value = false;
  }
}

async function importKevByUrl() {
  importingKevUrl.value = true;
  try {
    const res = await importKevFromUrl(vptForm.kevUrl || '');
    ElMessage.success(res.message || `已导入 ${res.updated} 条在野利用记录`);
    await refreshVptModel();
  } catch (err) {
    ElMessage.error(err.message);
  } finally {
    importingKevUrl.value = false;
  }
}

async function onEpssFileChange(event) {
  const input = event.target;
  const file = input.files?.[0];
  input.value = '';
  if (!file) return;
  try {
    const res = await importEpssFeed(file);
    ElMessage.success(res.message || `已更新 ${res.updated} 条 EPSS`);
    await refreshVptModel();
  } catch (err) {
    ElMessage.error(err.message);
  }
}

async function onKevFileChange(event) {
  const input = event.target;
  const file = input.files?.[0];
  input.value = '';
  if (!file) return;
  try {
    const res = await importKevFeed(file);
    ElMessage.success(res.message || `已导入 ${res.updated} 条在野利用记录`);
    await refreshVptModel();
  } catch (err) {
    ElMessage.error(err.message);
  }
}

onMounted(loadAll);
</script>

<style scoped>
.page {
  padding: 16px;
  color: var(--el-text-color-primary);
}

.page-topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 16px;
}

.page-title {
  margin: 0;
  font-size: 18px;
  font-weight: 600;
}

.config-card {
  background: var(--bg-elevated);
  border-radius: 8px;
  padding: 16px;
  color: var(--el-text-color-primary);
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.06);
}

.config-card :deep(.el-tabs__header) {
  margin-bottom: 12px;
}

.tab-label {
  display: inline-flex;
  align-items: center;
  gap: 6px;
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

.help-pop {
  font-size: 13px;
  line-height: 1.55;
  color: var(--el-text-color-regular);
}

.hint {
  margin: 12px 0 0;
  color: #6b7280;
  font-size: 13px;
  line-height: 1.5;
}

.top-hint {
  margin-top: 0;
  margin-bottom: 8px;
}

.dedup-form {
  max-width: 860px;
}

.dedup-form :deep(.el-checkbox-group) {
  display: flex;
  flex-wrap: nowrap;
  white-space: nowrap;
  gap: 4px 16px;
}

.col-draft-list {
  width: 100%;
  max-width: 420px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 6px;
}

.col-draft-list.readonly .col-draft-row {
  cursor: default;
}

.col-draft-row {
  position: relative;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 12px 8px 8px;
  border-bottom: 1px solid var(--el-border-color-extra-light);
  cursor: grab;
}

.col-draft-row:last-child {
  border-bottom: 0;
}

.col-draft-row:active {
  cursor: grabbing;
}

.col-draft-row.is-dragging {
  opacity: 0.35;
}

.col-draft-row.is-hidden-col .col-draft-label {
  color: var(--el-text-color-secondary);
}

.col-draft-row.drop-before::before,
.col-draft-row.drop-after::after {
  content: '';
  position: absolute;
  left: 6px;
  right: 6px;
  height: 4px;
  background: var(--el-color-primary);
  border-radius: 4px;
  z-index: 2;
  pointer-events: none;
}

.col-draft-row.drop-before::before {
  top: -2px;
}

.col-draft-row.drop-after::after {
  bottom: -2px;
}

.col-drag-handle {
  display: inline-flex;
  align-items: center;
  color: var(--el-text-color-secondary);
  flex-shrink: 0;
  padding: 2px;
}

.col-draft-label {
  flex: 1;
  min-width: 0;
  font-size: 14px;
}

.col-vis {
  flex-shrink: 0;
  cursor: default;
}

.col-vis :deep(.el-switch__core) {
  min-width: 52px;
}

.type-table {
  width: 100%;
}

.add-type-btn {
  margin: 12px 0 4px;
}

.section-label {
  margin: 20px 0 4px;
  font-weight: 600;
  font-size: 14px;
}

.vpt-note {
  color: var(--el-text-color-secondary);
  font-size: 12px;
  font-weight: 400;
  line-height: 1.5;
}

.vpt-note-block {
  margin: 0 0 12px;
}

.vpt-card {
  margin-bottom: 12px;
  padding: 12px 16px;
  border: 1px solid var(--el-border-color);
  border-radius: 8px;
}

.vpt-card-head {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  justify-content: space-between;
  gap: 4px 16px;
  font-weight: 650;
}

.vpt-schedule {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px 12px;
  margin-top: 10px;
}

.vpt-inline-label {
  color: var(--el-text-color-regular);
  font-size: 13px;
}

.vpt-capsules {
  display: flex;
  gap: 8px;
  margin-bottom: 8px;
  flex-wrap: wrap;
}

.vpt-capsule {
  flex: 1;
  min-width: 120px;
  padding: 8px 12px 10px;
  border: 1px solid var(--el-border-color);
  border-radius: 8px;
  background: var(--el-fill-color-blank);
}

.vpt-capsule-name {
  display: block;
  color: var(--el-text-color-secondary);
  font-size: 12px;
}

.vpt-capsule-score {
  display: block;
  margin-top: 2px;
  font-size: 22px;
  font-weight: 700;
  line-height: 1.2;
}

.vpt-capsule-cap {
  margin-left: 2px;
  color: var(--el-text-color-secondary);
  font-size: 14px;
  font-weight: 500;
}

.vpt-capsule-sum.is-over {
  border-color: var(--el-color-warning);
}

.vpt-capsule-sum.is-over .vpt-capsule-score {
  color: var(--el-color-warning);
}

.vpt-fields {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 18px;
  margin-top: 10px;
}

.vpt-field {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 168px;
  color: var(--el-text-color-regular);
  font-size: 13px;
}

.vpt-field :deep(.el-input-number) {
  width: 108px;
}

.vpt-subhead {
  margin-top: 14px;
}

.vpt-feed {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin-top: 10px;
}

.vpt-feed-name {
  width: 64px;
  flex: none;
  font-size: 13px;
  font-weight: 650;
}

.vpt-feed .el-input {
  flex: 1;
  min-width: 240px;
}

.vpt-file {
  display: none;
}
</style>
