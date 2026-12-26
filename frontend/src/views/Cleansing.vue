<template>
  <div>
    <div class="page-card">
      <div class="page-header">
        <h3 class="page-title">清洗映射与脚本加工</h3>
        <div class="toolbar" style="margin-bottom:0">
          <el-button @click="helpVisible = true">脚本与字段帮助</el-button>
          <el-button type="primary" @click="openCreateProfile">新建清洗配置</el-button>
        </div>
      </div>

      <el-row :gutter="16">
        <el-col :span="7">
          <el-card shadow="never" class="profile-list">
            <template #header><span>清洗配置列表</span></template>
            <div
              v-for="p in profiles"
              :key="p.id"
              :class="['profile-item', { active: selected?.id === p.id }]"
              @click="selectProfile(p)"
            >
              <div class="p-name">{{ p.name }}</div>
              <div class="p-code">{{ p.code }}</div>
            </div>
            <el-empty v-if="!profiles.length" description="暂无清洗配置" :image-size="60" />
          </el-card>
        </el-col>

        <el-col :span="17">
          <el-card shadow="never" v-if="selected">
            <template #header>
              <div style="display:flex;justify-content:space-between;align-items:center">
                <span>{{ selected.name }}（{{ selected.code }}）</span>
                <div>
                  <el-button size="small" @click="editProfileInfo">编辑基本信息</el-button>
                  <el-button size="small" type="primary" @click="addRule">添加规则</el-button>
                  <el-button size="small" type="success" :loading="savingRules" @click="saveRules">保存全部规则</el-button>
                </div>
              </div>
            </template>

            <el-alert type="info" :closable="false" style="margin-bottom: 12px">
              按排序从小到大依次执行。脚本规则（转换类型选「自定义 JS 脚本」）源路径可填 `.`（代表整条记录）或某个字段路径，脚本内可用变量 <code>value</code>、<code>row</code>。
            </el-alert>

            <el-table :data="rules" border size="small" max-height="620">
              <el-table-column label="排序" width="80">
                <template #default="{ $index }">
                  <el-input-number v-model="rules[$index].sortOrder" :controls="false" style="width:68px" />
                </template>
              </el-table-column>
              <el-table-column label="源路径 sourcePath" min-width="150">
                <template #default="{ row }">
                  <el-input v-model="row.sourcePath" placeholder="字段路径或 ." size="small" />
                </template>
              </el-table-column>
              <el-table-column label="目标字段" width="180">
                <template #default="{ row }">
                  <el-select v-model="row.targetField" filterable size="small">
                    <el-option v-for="t in targetFields" :key="t.code" :label="t.label" :value="t.code" />
                  </el-select>
                </template>
              </el-table-column>
              <el-table-column label="转换类型" width="175">
                <template #default="{ row }">
                  <el-select v-model="row.transform" size="small" :placeholder="row.transform === '' ? '无（原样拷贝）' : '请选择'" @change="(v) => onTransformChange(row, v)">
                    <el-option v-for="tf in transforms" :key="tf.code" :label="tf.label" :value="tf.code" />
                  </el-select>
                </template>
              </el-table-column>
              <el-table-column label="参数 / 脚本" min-width="160">
                <template #default="{ row }">
                  <el-button v-if="row.transform === 'SCRIPT'" size="small" type="warning" link @click="openScriptEditor(row)">
                    编辑 JS 脚本
                  </el-button>
                  <el-button v-else-if="row.transform === 'VALUE_MAP' || row.transform === 'ARRAY_MAP'" size="small" link @click="openMapEditor(row)">
                    配置对照表
                  </el-button>
                  <span v-else class="muted">{{ row.transformConfig ? JSON.stringify(row.transformConfig) : '—' }}</span>
                </template>
              </el-table-column>
              <el-table-column label="必填" width="65">
                <template #default="{ row }"><el-switch v-model="row.requiredFlag" size="small" /></template>
              </el-table-column>
              <el-table-column label="操作" width="60">
                <template #default="{ $index }">
                  <el-button size="small" type="danger" link @click="rules.splice($index, 1)">删</el-button>
                </template>
              </el-table-column>
            </el-table>
          </el-card>
          <el-empty v-else description="请选择左侧清洗配置或新建配置" />
        </el-col>
      </el-row>
    </div>

    <!-- 脚本编辑弹窗 -->
    <el-dialog v-model="scriptDialog" title="字段清洗 JS 脚本" width="820px" top="6vh">
      <el-alert type="info" :closable="false" style="margin-bottom: 10px">
        可用变量：<code>value</code>（源路径取到的原值）、<code>row</code> / <code>payload</code>（整条原始 JSON 对象）。<br />
        两种方式：写 <code>return ...</code> 返回结果；或不写 return 时以最后一条表达式的值作为结果。禁止访问 Java 类，超时 10 秒。
      </el-alert>
      <el-input v-model="editingScript" type="textarea" :rows="16" class="mono" placeholder="// 例如：return (value || '').trim().toUpperCase();" />
      <div style="margin-top: 8px; display: flex; gap: 10px; flex-wrap: wrap">
        <el-button size="small" @click="editingScript = 'return value == null ? null : String(value).trim();'">去空白示例</el-button>
        <el-button size="small" @click="editingScript = `// 从 URL 与端口拼接位置字段\nconst proto = row.protocol || row.scheme || 'http';\nconst host = row.host || row.ip || '';\nconst port = row.port ? ':' + row.port : '';\nreturn proto + '://' + host + port;`">组合 URL 示例</el-button>
        <el-button size="small" @click="editingScript = `const map = { CRITICAL: 'CRITICAL', HIGH: 'HIGH', MAJOR: 'HIGH', MEDIUM: 'MEDIUM', LOW: 'LOW' };\nconst k = String(value || '').toUpperCase();\nreturn map[k] || 'MEDIUM';`">级别映射示例</el-button>
      </div>
      <template #footer>
        <el-button @click="scriptDialog = false">取消</el-button>
        <el-button type="primary" @click="confirmScript">应用脚本</el-button>
      </template>
    </el-dialog>

    <!-- 枚举对照弹窗 -->
    <el-dialog v-model="mapDialog" title="枚举对照表配置" width="600px">
      <el-input v-model="mapText" type="textarea" :rows="8" class="mono" placeholder='{"CRITICAL":"CRITICAL","HIGH":"HIGH"}' />
      <div class="muted" style="margin-top:6px">源值到平台值的映射（JSON 对象，可选配置 default 默认值）</div>
      <template #footer>
        <el-button @click="mapDialog = false">取消</el-button>
        <el-button type="primary" @click="confirmMap">应用</el-button>
      </template>
    </el-dialog>

    <!-- 新建 / 编辑 profile 弹窗 -->
    <el-dialog v-model="profileDialog" :title="profileForm.id ? '编辑清洗配置' : '新建清洗配置'" width="480px">
      <el-form label-width="80px">
        <el-form-item label="编码"><el-input v-model="profileForm.code" :disabled="!!profileForm.id" placeholder="如 MY_IAST_PROFILE" /></el-form-item>
        <el-form-item label="名称"><el-input v-model="profileForm.name" /></el-form-item>
        <el-form-item label="描述"><el-input v-model="profileForm.description" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="profileDialog = false">取消</el-button>
        <el-button type="primary" @click="saveProfileInfo">保存</el-button>
      </template>
    </el-dialog>

    <!-- 帮助弹窗 -->
    <el-dialog v-model="helpVisible" title="清洗映射与脚本使用说明" width="760px">
      <div class="help-doc">
        <h4>1. 字段映射流程</h4>
        <p>适配器拉取或脚本加工后得到原始 JSON 对象，清洗配置按规则把其中的字段映射为平台字段（externalId、title、severityLevel、vendorVulnId、location、cveId、componentName 等）。</p>
        <h4>2. 支持的源路径写法</h4>
        <ul>
          <li><code>data.title</code>：嵌套字段点路径</li>
          <li><code>tags[]</code>：数组展开</li>
          <li><code>.</code>：整条原始记录（常配合 SCRIPT 脚本使用）</li>
        </ul>
        <h4>3. 自定义 JS 脚本（SCRIPT）</h4>
        <p>把「转换类型」选为「自定义 JS 脚本」，点击「编辑 JS 脚本」编写逻辑。脚本计算结果会写入该行配置的「目标字段」。</p>
        <p>需要一次性清洗整个列表时，可在「工具实例」自定义 API 配置的「列表加工脚本」里处理 <code>items</code> 数组。</p>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue';
import { ElMessage } from 'element-plus';
import http from '@/api/http';

const profiles = ref([]);
const selected = ref(null);
const rules = ref([]);
const targetFields = ref([]);
const transforms = ref([]);
const savingRules = ref(false);

const helpVisible = ref(false);
const scriptDialog = ref(false);
const editingScript = ref('');
let editingRow = null;

const mapDialog = ref(false);
const mapText = ref('');
let mapRow = null;

const profileDialog = ref(false);
const profileForm = ref({ id: null, code: '', name: '', description: '' });

async function loadMeta() {
  try {
    const meta = await http.get('/cleansing-profiles/meta');
    targetFields.value = meta.targetFields || [];
    transforms.value = meta.transforms || [];
  } catch (e) { /* ignore */ }
}

async function loadProfiles(keepId) {
  try {
    profiles.value = await http.get('/cleansing-profiles');
    const target = keepId ? profiles.value.find((p) => p.id === keepId) : profiles.value[0];
    if (target) await selectProfile(target);
    else { selected.value = null; rules.value = []; }
  } catch (e) {
    ElMessage.error(e.message || '加载失败');
  }
}

async function selectProfile(p) {
  selected.value = p;
  try {
    const detail = await http.get(`/cleansing-profiles/${p.id}`);
    rules.value = (detail.rules || []).map((r) => ({
      sourcePath: r.sourcePath,
      targetField: r.targetField,
      transform: r.transform || '',
      transformConfig: r.transformConfig || null,
      requiredFlag: !!r.requiredFlag,
      sortOrder: r.sortOrder || 100
    }));
  } catch (e) {
    ElMessage.error(e.message || '加载规则失败');
  }
}

function onTransformChange(row, val) {
  if (val === 'SCRIPT') {
    if (!row.sourcePath) row.sourcePath = '.';
    if (!row.transformConfig || !row.transformConfig.script) {
      row.transformConfig = { script: 'return value;' };
    }
    openScriptEditor(row);
  }
}

function openScriptEditor(row) {
  editingRow = row;
  editingScript.value = row.transformConfig?.script || '';
  scriptDialog.value = true;
}
function confirmScript() {
  if (editingRow) {
    editingRow.transform = 'SCRIPT';
    if (!editingRow.sourcePath) editingRow.sourcePath = '.';
    editingRow.transformConfig = { ...(editingRow.transformConfig || {}), script: editingScript.value };
  }
  scriptDialog.value = false;
}

function openMapEditor(row) {
  mapRow = row;
  mapText.value = JSON.stringify(row.transformConfig?.map || {}, null, 2);
  mapDialog.value = true;
}
function confirmMap() {
  try {
    const mapObj = JSON.parse(mapText.value || '{}');
    if (mapRow) mapRow.transformConfig = { ...(mapRow.transformConfig || {}), map: mapObj };
    mapDialog.value = false;
  } catch (e) {
    ElMessage.error('JSON 格式错误');
  }
}

function addRule() {
  rules.value.push({ sourcePath: '', targetField: 'title', transform: '', transformConfig: null, requiredFlag: false, sortOrder: (rules.value.length + 1) * 10 });
}

async function saveRules() {
  if (!selected.value) return;
  savingRules.value = true;
  try {
    const payload = rules.value.map((r, i) => ({
      sourcePath: r.sourcePath || (r.transform === 'SCRIPT' ? '.' : ''),
      targetField: r.targetField,
      transform: r.transform || '',
      transformConfig: r.transformConfig || undefined,
      requiredFlag: !!r.requiredFlag,
      sortOrder: Number(r.sortOrder) || (i + 1) * 10
    }));
    await http.put(`/cleansing-profiles/${selected.value.id}/rules`, payload);
    ElMessage.success('清洗规则已保存');
    await selectProfile(selected.value);
  } catch (e) {
    ElMessage.error(e.message || '保存失败');
  } finally {
    savingRules.value = false;
  }
}

function openCreateProfile() {
  profileForm.value = { id: null, code: '', name: '', description: '' };
  profileDialog.value = true;
}
function editProfileInfo() {
  profileForm.value = { id: selected.value.id, code: selected.value.code, name: selected.value.name, description: selected.value.description || '' };
  profileDialog.value = true;
}

async function saveProfileInfo() {
  try {
    if (profileForm.value.id) {
      await http.put(`/cleansing-profiles/${profileForm.value.id}`, profileForm.value);
      await loadProfiles(profileForm.value.id);
    } else {
      // 新建时默认附一条 externalId 规则
      const defaultRules = [{ sourcePath: 'key', targetField: 'externalId', transform: '', requiredFlag: true, sortOrder: 10 }];
      const created = await http.post('/cleansing-profiles', { ...profileForm.value, rules: defaultRules });
      await loadProfiles(created.id || created.data?.id || null);
    }
    profileDialog.value = false;
    ElMessage.success('已保存清洗配置');
  } catch (e) {
    ElMessage.error(e.message || '保存失败');
  }
}

onMounted(async () => {
  await loadMeta();
  await loadProfiles();
});
</script>

<style scoped>
.profile-item { padding: 10px 12px; border-radius: 6px; cursor: pointer; margin-bottom: 4px; }
.profile-item:hover { background: var(--subtle-bg); }
.profile-item.active { background: #eaf1ff; border-left: 3px solid #2f6fed; }
.p-name { font-weight: 600; color: var(--text); font-size: 14px; }
.p-code { font-size: 12px; color: #6b7280; margin-top: 2px; }
.mono { font-family: "JetBrains Mono", Consolas, monospace; }
.muted { color: #6b7280; font-size: 12px; }
.help-doc h4 { margin: 10px 0 6px; }
.help-doc p, .help-doc li { color: var(--text-secondary); line-height: 1.7; font-size: 14px; }
</style>
