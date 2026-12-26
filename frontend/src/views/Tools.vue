<template>
  <div>
    <div class="page-card">
      <div class="page-header">
        <h3 class="page-title">接入工具与自定义数据源</h3>
        <div class="toolbar" style="margin-bottom: 0">
          <el-button @click="openSourceHint">来源类型配置</el-button>
          <el-button type="primary" @click="openCreateInstance">新建工具实例</el-button>
        </div>
      </div>
      <el-tabs v-model="activeTab">
        <!-- ================= 工具实例 ================= -->
        <el-tab-pane label="工具实例" name="instances">
          <div class="toolbar">
            <el-select v-model="filterTypeId" placeholder="全部工具类型" clearable style="width: 240px">
              <el-option v-for="t in toolTypes" :key="t.id" :label="`${t.name} (${t.code})`" :value="t.id" />
            </el-select>
            <el-input v-model="filterKeyword" placeholder="搜索名称或编码" clearable style="width: 220px" />
            <el-checkbox v-model="showDisabled" label="显示已停用实例" />
            <el-button @click="loadAll" :loading="loading">刷新</el-button>
          </div>
          <el-table :data="filteredInstances" border stripe v-loading="loading">
            <el-table-column prop="name" label="实例名称" min-width="160" />
            <el-table-column prop="code" label="实例编码" width="140" />
            <el-table-column label="工具类型" min-width="160">
              <template #default="{ row }">
                <div>{{ typeMap[row.toolTypeId]?.name || row.toolTypeCode || row.toolTypeId }}</div>
                <div class="muted small">{{ row.adapterCode }}</div>
              </template>
            </el-table-column>
            <el-table-column label="来源类型" width="100">
              <template #default="{ row }">{{ sourceTypeName(typeMap[row.toolTypeId]?.sourceTypeId) }}</template>
            </el-table-column>
            <el-table-column prop="integrationMethod" label="接入方式" width="105" />
            <el-table-column label="状态" width="90">
              <template #default="{ row }">
                <el-tag :type="row.status === 'ACTIVE' ? 'success' : 'info'" size="small">{{ row.status === 'ACTIVE' ? '启用' : '停用' }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="lastSyncedAt" label="最近拉取" width="155" show-overflow-tooltip />
            <el-table-column label="操作" width="245" fixed="right">
              <template #default="{ row }">
                <el-button size="small" link type="primary" @click="openEditInstance(row)">配置</el-button>
                <el-button size="small" link @click="testConnection(row)">测试连接</el-button>
                <el-dropdown trigger="click" style="margin-left:10px" @command="(cmd) => onRowCmd(cmd, row)">
                  <el-button size="small" link type="success">拉取 <el-icon><ArrowDown /></el-icon></el-button>
                  <template #dropdown>
                    <el-dropdown-menu>
                      <el-dropdown-item command="preview">预览拉取映射</el-dropdown-item>
                      <el-dropdown-item command="sync">执行拉取入库</el-dropdown-item>
                      <el-dropdown-item divided command="disable" style="color:var(--danger)">停用实例</el-dropdown-item>
                    </el-dropdown-menu>
                  </template>
                </el-dropdown>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- ================= 工具类型 ================= -->
        <el-tab-pane label="自定义工具类型" name="types">
          <div class="toolbar">
            <el-button type="primary" @click="openCreateType">新建工具类型</el-button>
            <span class="muted">工具类型决定适配器与来源类型；自定义 REST 接口请选择适配器 custom-api。</span>
          </div>
          <el-table :data="toolTypes" border stripe>
            <el-table-column prop="id" label="ID" width="70" />
            <el-table-column prop="code" label="类型编码" width="180" />
            <el-table-column prop="name" label="类型名称" min-width="180" />
            <el-table-column prop="adapterCode" label="适配器" width="160">
              <template #default="{ row }"><el-tag size="small" effect="plain">{{ row.adapterCode }}</el-tag></template>
            </el-table-column>
            <el-table-column label="来源类型" width="120">
              <template #default="{ row }">{{ sourceTypeName(row.sourceTypeId) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="150">
              <template #default="{ row }">
                <el-button size="small" link type="primary" @click="openEditType(row)">编辑</el-button>
                <el-button size="small" link type="danger" @click="removeType(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </div>

    <!-- 工具实例编辑抽屉 -->
    <el-drawer v-model="instDrawer" :title="instForm.id ? '配置工具实例' : '新建工具实例'" size="860px" destroy-on-close>
      <el-form label-width="125px" label-position="left">
        <el-divider content-position="left">基础信息</el-divider>
        <el-form-item label="实例名称" required><el-input v-model="instForm.name" placeholder="例如：XX-IAST 生产平台" /></el-form-item>
        <el-form-item label="实例编码" required>
          <el-input v-model="instForm.code" :disabled="!!instForm.id" placeholder="唯一编码，如 iast-prod-01" />
        </el-form-item>
        <el-form-item label="工具类型" required>
          <el-select v-model="instForm.toolTypeId" filterable style="width: 100%" @change="onInstanceTypeChange">
            <el-option v-for="t in toolTypes" :key="t.id" :label="`${t.name} (${t.code})`" :value="t.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="接入方式">
          <el-select v-model="instForm.integrationMethod" style="width: 240px">
            <el-option label="API 定时/手动拉取 (API_PULL)" value="API_PULL" />
            <el-option label="Webhook 回调 (WEBHOOK)" value="WEBHOOK" />
            <el-option label="文件导入 (FILE_IMPORT)" value="FILE_IMPORT" />
            <el-option label="CI/CD 推送 (CICD)" value="CICD" />
          </el-select>
        </el-form-item>
        <el-form-item label="Base URL">
          <el-input v-model="instForm.baseUrl" placeholder="工具平台根地址，例如 https://iast.example.com" />
        </el-form-item>
        <el-form-item label="清洗映射配置" required>
          <div style="display: flex; gap: 8px; width: 100%">
            <el-select v-model="instForm.cleansingProfileId" filterable style="flex: 1" placeholder="选择清洗配置（用于字段映射与清洗脚本）">
              <el-option v-for="p in profiles" :key="p.id" :label="`${p.name} (${p.code})`" :value="p.id" />
            </el-select>
            <el-button @click="goCleansing">管理</el-button>
          </div>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="instForm.status" style="width: 160px">
            <el-option label="启用" value="ACTIVE" /><el-option label="停用" value="DISABLED" />
          </el-select>
        </el-form-item>

        <!-- 自定义 API 结构化配置 -->
        <template v-if="isCustomApi">
          <el-divider content-position="left">自定义 API 接口配置</el-divider>
          <el-form-item label="接口地址 url" required>
            <el-input v-model="api.url" placeholder="完整 http(s) 地址，或相对 baseUrl 的路径如 /api/v1/vulns" />
          </el-form-item>
          <el-form-item label="请求方式">
            <el-radio-group v-model="api.method">
              <el-radio-button value="GET">GET</el-radio-button>
              <el-radio-button value="POST">POST</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="认证方式">
            <el-select v-model="api.authType" style="width: 200px">
              <el-option label="无认证 (NONE)" value="NONE" />
              <el-option label="Bearer Token" value="BEARER" />
              <el-option label="Basic 认证" value="BASIC" />
              <el-option label="API Key" value="API_KEY" />
            </el-select>
          </el-form-item>
          <el-form-item v-if="api.authType === 'BEARER'" label="Token">
            <el-input v-model="api.token" type="password" show-password placeholder="Bearer Token（编辑时不改保留原值）" />
          </el-form-item>
          <template v-if="api.authType === 'BASIC'">
            <el-form-item label="用户名"><el-input v-model="api.username" /></el-form-item>
            <el-form-item label="密码"><el-input v-model="api.password" type="password" show-password placeholder="编辑时不改保留原值" /></el-form-item>
          </template>
          <template v-if="api.authType === 'API_KEY'">
            <el-form-item label="API Key"><el-input v-model="api.apiKey" type="password" show-password placeholder="API Key 值" /></el-form-item>
            <el-form-item label="Key 名称"><el-input v-model="api.apiKeyHeader" placeholder="默认 X-API-Key" /></el-form-item>
            <el-form-item label="传递位置">
              <el-radio-group v-model="api.apiKeyIn"><el-radio value="header">请求头</el-radio><el-radio value="query">URL 参数</el-radio></el-radio-group>
            </el-form-item>
          </template>

          <el-form-item label="请求头 headers">
            <el-input v-model="headersText" type="textarea" :rows="3" placeholder='JSON 对象，如 {"X-Custom":"1"}' @blur="validateJsonText('headersText')" />
          </el-form-item>
          <el-form-item label="查询参数 params">
            <el-input v-model="paramsText" type="textarea" :rows="3" placeholder='JSON 对象，如 {"projectId":"1001","status":"open"}' @blur="validateJsonText('paramsText')" />
          </el-form-item>
          <el-form-item v-if="api.method !== 'GET'" label="请求体 body">
            <el-input v-model="api.body" type="textarea" :rows="4" placeholder='支持变量 {{page}}、{{size}}、{{pageSize}}、{{offset}}' />
          </el-form-item>
          <el-form-item label="记录数组路径">
            <el-input v-model="api.recordsPath" placeholder="响应中漏洞列表所在路径，如 data.list；留空自动识别常见字段" />
          </el-form-item>

          <el-form-item label="分页拉取">
            <div style="display: flex; align-items: center; gap: 10px">
              <el-switch v-model="api.pageEnabled" />
              <span class="muted">开启后按页循环拉取直到拉完或达到最大页数</span>
            </div>
          </el-form-item>
          <template v-if="api.pageEnabled">
            <el-form-item label="分页方式">
              <el-radio-group v-model="api.pageType"><el-radio value="page">页码 (page)</el-radio><el-radio value="offset">偏移 (offset)</el-radio></el-radio-group>
            </el-form-item>
            <el-form-item label="分页参数名">
              <div style="display: flex; gap: 8px">
                <el-input v-model="api.pageParam" placeholder="page 参数名" /><el-input v-model="api.sizeParam" placeholder="size 参数名" />
              </div>
            </el-form-item>
            <el-form-item label="分页参数">
              <div style="display: flex; gap: 8px">
                <el-input-number v-model="api.pageSize" :min="1" :max="1000" placeholder="每页条数" />
                <el-input-number v-model="api.startPage" :min="0" placeholder="起始页" />
                <el-input-number v-model="api.maxPages" :min="1" :max="100" placeholder="最大页数" />
              </div>
            </el-form-item>
            <el-form-item label="总条数路径">
              <el-input v-model="api.totalPath" placeholder="可选，如 data.total；填写后拉够总条数即停止" />
            </el-form-item>
          </template>

          <el-form-item label="字段重命名">
            <el-input v-model="mappingText" type="textarea" :rows="2" placeholder='可选 JSON：{"id":"key","vulnName":"message","level":"severity"}' @blur="validateJsonText('mappingText')" />
          </el-form-item>

          <el-form-item label="列表加工脚本">
            <div style="width: 100%">
              <el-input
                v-model="api.script"
                type="textarea"
                :rows="8"
                class="mono"
                placeholder="可选 JS 脚本：处理 items 数组（变量 items、config）"
              />
              <div class="script-help">
                <span>JS 引擎执行（默认 10 秒超时）。可直接修改/重赋值 <code>items</code>，或定义 <code>function transform(items){ ... return items; }</code>。脚本禁止访问 Java 类。</span>
                <el-button size="small" link type="primary" @click="fillScriptExample">填入示例脚本</el-button>
              </div>
            </div>
          </el-form-item>
        </template>

        <!-- Python 脚本适配器配置 -->
        <template v-if="isPythonScript">
          <el-divider content-position="left">Python 脚本适配器配置</el-divider>
          <el-form-item label="脚本来源">
            <el-radio-group v-model="pyMode">
              <el-radio-button value="library">引用脚本库脚本</el-radio-button>
              <el-radio-button value="inline">内联 Python 代码</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <template v-if="pyMode === 'library'">
            <el-form-item label="选择脚本" required>
              <div style="display:flex; gap:8px; width:100%">
                <el-select v-model="pyScriptId" filterable placeholder="从适配器脚本库选择" style="flex:1">
                  <el-option v-for="s in scriptLibrary" :key="s.id" :label="s.name + ' (' + s.code + ')'" :value="s.id" />
                </el-select>
                <el-button @click="goScripts">管理脚本库</el-button>
              </div>
            </el-form-item>
            <el-form-item v-if="selectedLibScript" label="脚本预览">
              <el-collapse style="width:100%">
                <el-collapse-item :title="selectedLibScript.description || '展开查看代码'" name="code">
                  <pre class="code-preview">{{ selectedLibScript.content }}</pre>
                </el-collapse-item>
              </el-collapse>
            </el-form-item>
          </template>
          <template v-else>
            <el-form-item label="加载模板">
              <div style="display:flex; gap:8px; width:100%">
                <el-select v-model="loadTemplateId" placeholder="选择脚本库模板填入下方编辑器" style="flex:1" @change="applyTemplateToEditor">
                  <el-option v-for="s in scriptLibrary" :key="s.id" :label="s.name" :value="s.id" />
                </el-select>
                <el-button @click="goScripts">脚本库</el-button>
              </div>
            </el-form-item>
            <el-form-item label="Python 代码" required>
              <div style="width:100%">
                <el-input v-model="pyScript" type="textarea" :rows="14" class="mono" placeholder="def pull(config): ..." @keydown="onPyKeydown" />
                <div class="script-help">
                  <span>可用全局 <code>config</code> 字典（含 baseUrl 及 authConfig 参数）。定义 <code>pull(config)</code> 返回列表；可选 <code>test_connection(config)</code> 用于测试连接。</span>
                </div>
              </div>
            </el-form-item>
          </template>
          <el-form-item label="超时时间">
            <div style="display:flex; align-items:center; gap:10px">
              <el-input-number v-model="pyTimeoutMs" :min="5000" :max="600000" :step="5000" />
              <span class="muted">毫秒（默认 60000 = 60 秒）</span>
            </div>
          </el-form-item>
          <el-form-item label="配置说明">
            <div class="muted" style="line-height:1.7">
              脚本建议返回含 <code>key</code>、<code>message</code>、<code>severity</code>、<code>rule</code>、<code>component</code> 的字典列表，配合 IAST_DEFAULT 等清洗模板即可直接入库。更多 config 参数可在「高级 authConfig JSON」中添加。
            </div>
          </el-form-item>
        </template>

        <!-- 通用 authConfig 高级编辑 -->
        <el-collapse style="margin-top: 12px">
          <el-collapse-item title="高级：原始 authConfig JSON（所有适配器通用）" name="raw">
            <el-input v-model="rawAuthText" type="textarea" :rows="6" class="mono" @blur="syncRawToApi" />
          </el-collapse-item>
        </el-collapse>

        <div style="margin-top: 20px; display: flex; gap: 10px; justify-content: flex-end">
          <el-button @click="instDrawer = false">取消</el-button>
          <el-button type="primary" :loading="saving" @click="saveInstance">保存实例</el-button>
        </div>
      </el-form>
    </el-drawer>

    <!-- 工具类型弹窗 -->
    <el-dialog v-model="typeDialog" :title="typeForm.id ? '编辑工具类型' : '新建工具类型'" width="480px">
      <el-form label-width="100px">
        <el-form-item label="类型编码" required>
          <el-input v-model="typeForm.code" :disabled="!!typeForm.id" placeholder="如 MY_IAST、MY_SCA" />
        </el-form-item>
        <el-form-item label="类型名称" required><el-input v-model="typeForm.name" placeholder="如 自研 IAST" /></el-form-item>
        <el-form-item label="适配器">
          <el-select v-model="typeForm.adapterCode" filterable allow-create style="width: 100%">
            <el-option label="custom-api（自定义 API 接口）" value="custom-api" />
            <el-option label="contrast-iast" value="contrast-iast" />
            <el-option label="trivy-sca" value="trivy-sca" />
            <el-option label="sarif" value="sarif" />
            <el-option label="sonarqube" value="sonarqube" />
            <el-option label="dependency-track" value="dependency-track" />
          </el-select>
        </el-form-item>
        <el-form-item label="来源类型">
          <el-select v-model="typeForm.sourceTypeId" clearable style="width: 100%" placeholder="选择来源类型（IAST/SCA/SAST 等）">
            <el-option v-for="s in sourceTypes" :key="s.id" :label="`${s.name} (${s.code})`" :value="s.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="typeDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveType">保存</el-button>
      </template>
    </el-dialog>

    <!-- 拉取弹窗（预览 / 执行） -->
    <el-dialog v-model="pullDialog" :title="pullMode === 'preview' ? '预览拉取与映射' : '执行数据拉取'" width="860px" top="8vh">
      <el-form label-width="110px">
        <el-form-item label="工具实例"><el-input :model-value="pullTarget?.name + ' (' + pullTarget?.code + ')'" disabled /></el-form-item>
        <el-form-item label="任务名称" v-if="pullMode === 'sync'">
          <el-input v-model="pullTaskName" placeholder="留空自动命名" />
        </el-form-item>
        <el-form-item label="归属项目资产">
          <el-select v-model="pullScope.projectAssetId" clearable filterable style="width: 100%">
            <el-option v-for="p in projects" :key="p.id" :label="p.name" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="归属应用系统">
          <el-select v-model="pullScope.appSystemId" clearable filterable style="width: 100%">
            <el-option v-for="s in appSystems" :key="s.id" :label="s.name" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="归属系统模块">
          <el-select v-model="pullScope.appSubsystemId" clearable filterable style="width: 100%">
            <el-option v-for="s in subsystems" :key="s.id" :label="s.name" :value="s.id" />
          </el-select>
        </el-form-item>
      </el-form>

      <template v-if="previewResult">
        <el-alert type="success" :closable="false" show-icon
          :title="`共拉取 ${previewResult.totalPulled} 条，展示前 ${previewResult.previewCount} 条映射预览`" style="margin-bottom: 12px" />
        <el-table :data="previewResult.samples || []" border max-height="380" size="small">
          <el-table-column label="标题 / 映射结果" min-width="260">
            <template #default="{ row }">{{ row.mapped?.title || '-' }} <el-tag size="small" style="margin-left: 4px">{{ row.mapped?.severityLevel }}</el-tag></template>
          </el-table-column>
          <el-table-column label="位置 / 规则" min-width="200">
            <template #default="{ row }">{{ row.mapped?.location || '-' }} · {{ row.mapped?.vendorVulnId || '-' }}</template>
          </el-table-column>
          <el-table-column label="原始字段（JSON）" min-width="280">
            <template #default="{ row }"><span class="mono small">{{ shortJson(row.raw) }}</span></template>
          </el-table-column>
        </el-table>
      </template>

      <template #footer>
        <el-button @click="pullDialog = false">关闭</el-button>
        <el-button v-if="pullMode === 'preview'" type="primary" :loading="pulling" @click="runPull('preview')">预览拉取</el-button>
        <el-button v-else type="success" :loading="pulling" @click="runPull('sync')">确认拉取入库</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue';
import { useRouter } from 'vue-router';
import { ElMessage, ElMessageBox } from 'element-plus';
import http from '@/api/http';

const router = useRouter();
const activeTab = ref('instances');
const loading = ref(false);
const saving = ref(false);
const pulling = ref(false);

const toolTypes = ref([]);
const instances = ref([]);
const sourceTypes = ref([]);
const profiles = ref([]);
const scriptLibrary = ref([]);

const filterTypeId = ref(null);
const filterKeyword = ref('');
const showDisabled = ref(false);

const typeMap = computed(() => {
  const m = {};
  for (const t of toolTypes.value) m[t.id] = t;
  return m;
});

const filteredInstances = computed(() => {
  return instances.value.filter((i) => {
    if (!showDisabled.value && i.status !== 'ACTIVE') return false;
    if (filterTypeId.value && i.toolTypeId !== filterTypeId.value) return false;
    const kw = filterKeyword.value.trim().toLowerCase();
    if (kw && !(`${i.name} ${i.code}`.toLowerCase().includes(kw))) return false;
    return true;
  });
});

function sourceTypeName(id) {
  if (!id) return '-';
  const s = sourceTypes.value.find((x) => x.id === id);
  return s ? s.name : String(id);
}

async function loadAll() {
  loading.value = true;
  try {
    const [types, insts, sources, profs, scripts] = await Promise.all([
      http.get('/tool-types'),
      http.get('/tool-instances'),
      http.get('/source-types').catch(() => []),
      http.get('/cleansing-profiles').catch(() => []),
      http.get('/adapter-scripts').catch(() => [])
    ]);
    toolTypes.value = types || [];
    instances.value = insts || [];
    sourceTypes.value = sources || [];
    profiles.value = profs || [];
    scriptLibrary.value = scripts || [];
  } catch (e) {
    ElMessage.error(e.message || '加载失败');
  } finally {
    loading.value = false;
  }
}

// ---------------- 工具类型 CRUD ----------------
const typeDialog = ref(false);
const typeForm = reactive({ id: null, code: '', name: '', adapterCode: 'custom-api', sourceTypeId: null });

function openCreateType() {
  Object.assign(typeForm, { id: null, code: '', name: '', adapterCode: 'custom-api', sourceTypeId: null });
  typeDialog.value = true;
}
function openEditType(row) {
  Object.assign(typeForm, { id: row.id, code: row.code, name: row.name, adapterCode: row.adapterCode, sourceTypeId: row.sourceTypeId });
  typeDialog.value = true;
}
async function saveType() {
  if (!typeForm.code || !typeForm.name) { ElMessage.warning('请填写类型编码和名称'); return; }
  saving.value = true;
  try {
    if (typeForm.id) await http.put(`/tool-types/${typeForm.id}`, typeForm);
    else await http.post('/tool-types', typeForm);
    ElMessage.success('已保存工具类型');
    typeDialog.value = false;
    await loadAll();
  } catch (e) {
    ElMessage.error(e.message || '保存失败');
  } finally {
    saving.value = false;
  }
}
async function removeType(row) {
  try {
    await ElMessageBox.confirm(`确认删除工具类型「${row.name}」？`, '删除确认', { type: 'warning' });
    await http.delete(`/tool-types/${row.id}`);
    ElMessage.success('已删除');
    await loadAll();
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') ElMessage.error(e.message || '删除失败');
  }
}

// ---------------- 工具实例 CRUD 与 API 配置 ----------------
const instDrawer = ref(false);
const instForm = reactive({ id: null, name: '', code: '', toolTypeId: null, baseUrl: '', authConfig: {}, cleansingProfileId: null, status: 'ACTIVE', integrationMethod: 'API_PULL' });
const api = reactive({
  url: '', method: 'GET', authType: 'NONE', token: '', username: '', password: '', apiKey: '',
  apiKeyHeader: 'X-API-Key', apiKeyIn: 'header', recordsPath: '', pageEnabled: false, pageType: 'page',
  pageParam: 'page', sizeParam: 'size', pageSize: 100, startPage: 1, maxPages: 10, totalPath: '', script: '', scriptTimeoutMs: 10000
});
const headersText = ref('{}');
const paramsText = ref('{}');
const mappingText = ref('');
const rawAuthText = ref('{}');

const selectedType = computed(() => typeMap.value[instForm.toolTypeId] || {});
const isCustomApi = computed(() => selectedType.value.adapterCode === 'custom-api');
const isPythonScript = computed(() => selectedType.value.adapterCode === 'python-script');
const pyMode = ref('library');
const pyScript = ref('');
const pyScriptId = ref(null);
const pyTimeoutMs = ref(60000);
const loadTemplateId = ref(null);

const selectedLibScript = computed(() => scriptLibrary.value.find((s) => s.id === pyScriptId.value) || null);

function goScripts() { router.push('/discovery/scripts'); }

function applyTemplateToEditor(id) {
  const t = scriptLibrary.value.find((s) => s.id === id);
  if (t) pyScript.value = t.content || '';
}

function onPyKeydown(e) {
  if (e.key === 'Tab') {
    e.preventDefault();
    const target = e.target;
    const start = target.selectionStart, end = target.selectionEnd;
    pyScript.value = pyScript.value.slice(0, start) + '    ' + pyScript.value.slice(end);
    setTimeout(() => { target.selectionStart = target.selectionEnd = start + 4; }, 0);
  }
}

function resetApiFields() {
  Object.assign(api, {
    url: '', method: 'GET', authType: 'NONE', token: '', username: '', password: '', apiKey: '',
    apiKeyHeader: 'X-API-Key', apiKeyIn: 'header', recordsPath: '', pageEnabled: false, pageType: 'page',
    pageParam: 'page', sizeParam: 'size', pageSize: 100, startPage: 1, maxPages: 10, totalPath: '', script: '', scriptTimeoutMs: 10000
  });
  headersText.value = '{}';
  paramsText.value = '{}';
  mappingText.value = '';
}

function fillApiFromConfig(cfg) {
  resetApiFields();
  if (!cfg) return;
  for (const k of Object.keys(api)) {
    if (cfg[k] !== undefined && cfg[k] !== null) api[k] = cfg[k];
  }
  headersText.value = JSON.stringify(cfg.headers || {}, null, 2);
  paramsText.value = JSON.stringify(cfg.params || {}, null, 2);
  mappingText.value = cfg.payloadMapping ? JSON.stringify(cfg.payloadMapping, null, 2) : '';
  pyMode.value = cfg.script ? 'inline' : (cfg.scriptId ? 'library' : (pyMode.value || 'library'));
  pyScript.value = cfg.script || '';
  pyScriptId.value = cfg.scriptId || scriptLibrary.value[0]?.id || null;
  pyTimeoutMs.value = Number(cfg.pythonTimeoutMs || 60000);
  loadTemplateId.value = null;
}

function syncRawToApi() {
  try {
    const obj = JSON.parse(rawAuthText.value || '{}');
    fillApiFromConfig(obj);
  } catch (e) {
    ElMessage.warning('authConfig JSON 格式有误');
  }
}

function validateJsonText(which) {
  const refs = { headersText, paramsText, mappingText };
  const r = refs[which];
  try { JSON.parse(r.value || '{}'); } catch (e) { ElMessage.warning('JSON 格式错误，请检查'); }
}

function buildAuthConfig() {
  let raw = {};
  try { raw = JSON.parse(rawAuthText.value || '{}') || {}; } catch (e) { /* use form fields */ }
  let headers = {}, params = {};
  try { headers = JSON.parse(headersText.value || '{}'); } catch (e) { throw new Error('headers 不是合法 JSON'); }
  try { params = JSON.parse(paramsText.value || '{}'); } catch (e) { throw new Error('params 不是合法 JSON'); }
  let mapping = null;
  if (mappingText.value.trim()) {
    try { mapping = JSON.parse(mappingText.value); } catch (e) { throw new Error('字段重命名 JSON 不合法'); }
  }

  const out = { ...raw };
  if (isCustomApi.value) {
    Object.assign(out, {
      url: api.url, method: api.method, authType: api.authType,
      token: api.token, username: api.username, password: api.password,
      apiKey: api.apiKey, apiKeyHeader: api.apiKeyHeader, apiKeyIn: api.apiKeyIn,
      headers, params, body: api.body || '', recordsPath: api.recordsPath,
      pageEnabled: api.pageEnabled, pageType: api.pageType, pageParam: api.pageParam, sizeParam: api.sizeParam,
      pageSize: api.pageSize, startPage: api.startPage, maxPages: api.maxPages, totalPath: api.totalPath,
      script: api.script, scriptTimeoutMs: api.scriptTimeoutMs
    });
    if (mapping) out.payloadMapping = mapping; else delete out.payloadMapping;
  }
  if (isPythonScript.value) {
    if (pyMode.value === 'library' && pyScriptId.value) {
      out.scriptId = pyScriptId.value;
      delete out.script;
    } else {
      out.script = pyScript.value || '';
      delete out.scriptId;
    }
    out.pythonTimeoutMs = Number(pyTimeoutMs.value) || 60000;
  }
  return out;
}

function openCreateInstance() {
  const customType = toolTypes.value.find((t) => t.adapterCode === 'custom-api');
  Object.assign(instForm, {
    id: null, name: '', code: '', toolTypeId: (customType || toolTypes.value[0])?.id || null,
    baseUrl: '', authConfig: {}, cleansingProfileId: profiles.value[0]?.id || null,
    status: 'ACTIVE', integrationMethod: 'API_PULL'
  });
  fillApiFromConfig({});
  rawAuthText.value = '{}';
  instDrawer.value = true;
}

function openEditInstance(row) {
  Object.assign(instForm, {
    id: row.id, name: row.name, code: row.code, toolTypeId: row.toolTypeId, baseUrl: row.baseUrl || '',
    authConfig: row.authConfig || {}, cleansingProfileId: row.cleansingProfileId,
    status: row.status || 'ACTIVE', integrationMethod: row.integrationMethod || 'API_PULL'
  });
  // 详情接口取完整 authConfig（列表也返回脱敏值，编辑保存由后端合并保留）
  http.get(`/tool-instances/${row.id}`).then((detail) => {
    instForm.authConfig = detail.authConfig || instForm.authConfig;
    fillApiFromConfig(instForm.authConfig);
    rawAuthText.value = JSON.stringify(instForm.authConfig, null, 2);
  }).catch(() => {
    fillApiFromConfig(instForm.authConfig);
    rawAuthText.value = JSON.stringify(instForm.authConfig, null, 2);
  });
  instDrawer.value = true;
}

function onInstanceTypeChange() {
  rawAuthText.value = JSON.stringify(buildAuthConfigSafe(), null, 2);
}

function buildAuthConfigSafe() {
  try { return buildAuthConfig(); } catch (e) { return {}; }
}

async function saveInstance() {
  if (!instForm.name || !instForm.code || !instForm.toolTypeId) { ElMessage.warning('请填写名称、编码并选择工具类型'); return; }
  saving.value = true;
  try {
    const authConfig = buildAuthConfig();
    const body = {
      name: instForm.name, code: instForm.code, toolTypeId: instForm.toolTypeId,
      baseUrl: instForm.baseUrl, authConfig, cleansingProfileId: instForm.cleansingProfileId,
      status: instForm.status, integrationMethod: instForm.integrationMethod
    };
    if (instForm.id) await http.put(`/tool-instances/${instForm.id}`, body);
    else await http.post('/tool-instances', body);
    ElMessage.success('已保存工具实例');
    instDrawer.value = false;
    await loadAll();
  } catch (e) {
    ElMessage.error(e.message || '保存失败');
  } finally {
    saving.value = false;
  }
}

async function testConnection(row) {
  try {
    const res = await http.post(`/tool-instances/${row.id}/test-connection`);
    ElMessage.success(res.message || '连接正常');
  } catch (e) {
    ElMessage.error(e.message || '连接失败');
  }
}

async function disableInstance(row) {
  try {
    await ElMessageBox.confirm(`确认停用实例「${row.name}」？`, '提示', { type: 'warning' });
    await http.delete(`/tool-instances/${row.id}`);
    ElMessage.success('已停用');
    await loadAll();
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') ElMessage.error(e.message || '操作失败');
  }
}

function fillScriptExample() {
  api.script = `// 示例：把平台接口返回的数据清洗成统一结构
// 可用变量 items（数组）、config（配置对象）
items = items
  .filter(it => it.status !== 'ignored')
  .map(it => ({
    key: String(it.id || it.uuid),
    message: it.title || it.name || '未命名漏洞',
    severity: String(it.severity || 'MEDIUM').toUpperCase(),
    rule: it.ruleId || it.cve || '',
    component: (it.url || it.file || '') + (it.line ? ':' + it.line : ''),
    description: it.description || '',
    remediation: it.solution || ''
  }));`;
}

// ---------------- 预览 / 执行拉取 ----------------
const pullDialog = ref(false);
const pullMode = ref('preview');
const pullTarget = ref(null);
const pullTaskName = ref('');
const pullScope = reactive({ projectAssetId: null, appSystemId: null, appSubsystemId: null });
const projects = ref([]);
const appSystems = ref([]);
const subsystems = ref([]);
const previewResult = ref(null);

function asList(res) {
  if (Array.isArray(res)) return res;
  if (res && Array.isArray(res.content)) return res.content;
  return [];
}

async function openPullDialog(row, mode) {
  pullTarget.value = row;
  pullMode.value = mode;
  pullTaskName.value = `${row.name} 拉取`;
  previewResult.value = null;
  Object.assign(pullScope, { projectAssetId: null, appSystemId: null, appSubsystemId: null });
  pullDialog.value = true;
  try {
    const [p, a, s] = await Promise.all([
      http.get('/assets/projects', { params: { page: 0, size: 200 } }).catch(() => []),
      http.get('/assets/app-systems', { params: { page: 0, size: 200 } }).catch(() => []),
      http.get('/assets/app-subsystems', { params: { page: 0, size: 500 } }).catch(() => [])
    ]);
    projects.value = asList(p);
    appSystems.value = asList(a);
    subsystems.value = asList(s);
  } catch (e) { /* ignore */ }
}
function openPreview(row) { openPullDialog(row, 'preview'); }
function onRowCmd(cmd, row) {
  if (cmd === 'preview') openPreview(row);
  else if (cmd === 'sync') openSync(row);
  else if (cmd === 'disable') disableInstance(row);
}
function openSync(row) { openPullDialog(row, 'sync'); }

async function runPull(mode) {
  if (!pullTarget.value) return;
  pulling.value = true;
  try {
    const body = {
      toolInstanceCode: pullTarget.value.code,
      taskName: pullTaskName.value || undefined,
      defaultProjectAssetId: pullScope.projectAssetId || undefined,
      defaultAppSystemId: pullScope.appSystemId || undefined,
      defaultAppSubsystemId: pullScope.appSubsystemId || undefined
    };
    if (mode === 'preview') {
      previewResult.value = await http.post('/sync/preview', body, { params: { limit: 20 } });
    } else {
      const res = await http.post('/sync/pull', body);
      ElMessage.success(`拉取完成：新增 ${res.inserted ?? 0}，更新 ${res.updated ?? 0}，跳过 ${res.skipped ?? 0}`);
      pullDialog.value = false;
      await loadAll();
    }
  } catch (e) {
    ElMessage.error(e.message || '拉取失败');
  } finally {
    pulling.value = false;
  }
}

function shortJson(obj) {
  const s = JSON.stringify(obj);
  return s.length > 160 ? s.slice(0, 160) + '...' : s;
}

function goCleansing() {
  router.push('/discovery/cleansing');
}

function openSourceHint() {
  router.push('/system/vuln-config');
}

onMounted(loadAll);
</script>

<style scoped>
.muted { color: #6b7280; font-size: 13px; }
.small { font-size: 12px; }
.code-preview { background: #0d1420; color: #cbd5e1; padding: 10px; border-radius: 6px; font-family: Consolas, monospace; font-size: 12px; max-height: 260px; overflow: auto; margin: 0; white-space: pre-wrap; }
.mono { font-family: "JetBrains Mono", Consolas, monospace; }
.script-help { display: flex; justify-content: space-between; align-items: center; margin-top: 4px; font-size: 12px; color: #6b7280; line-height: 1.5; gap: 8px; }
</style>
