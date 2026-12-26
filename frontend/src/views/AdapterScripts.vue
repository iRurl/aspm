<template>
  <div>
    <div class="page-card">
      <div class="page-header">
        <h3 class="page-title">适配器脚本库（Python 接入扩展）</h3>
        <div class="toolbar" style="margin-bottom:0">
          <el-button @click="helpVisible = true">编写指南</el-button>
          <el-button type="primary" @click="openCreate">新建 Python 脚本</el-button>
        </div>
      </div>
      <p class="page-desc">
        用 Python 代码对接第三方安全工具（如默安雳鉴 IAST、自研 SCA/DAST 等）拉取并清洗漏洞数据。在「工具实例」中选择「Python 脚本适配器」类型即可引用这里的脚本。
      </p>
      <div class="toolbar">
        <el-input v-model="keyword" placeholder="搜索脚本名称、编码或描述" clearable style="width: 260px" />
        <el-button @click="loadList" :loading="loading">刷新</el-button>
      </div>
      <el-table :data="filtered" border stripe v-loading="loading">
        <el-table-column prop="name" label="脚本名称" min-width="180">
          <template #default="{ row }">
            <span>{{ row.name }}</span>
            <el-tag v-if="row.builtIn" size="small" type="info" effect="plain" style="margin-left:6px">内置模板</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="code" label="脚本编码" width="170" />
        <el-table-column prop="language" label="语言" width="80">
          <template #default="{ row }"><el-tag size="small" type="success" effect="plain">{{ row.language || 'python' }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="description" label="说明" min-width="300" show-overflow-tooltip />
        <el-table-column prop="updatedAt" label="更新时间" width="170" show-overflow-tooltip />
        <el-table-column label="操作" width="270" fixed="right">
          <template #default="{ row }">
            <el-button size="small" link type="primary" @click="openEdit(row)">查看 / 编辑</el-button>
            <el-button size="small" link @click="copyAsNew(row)">另存副本</el-button>
            <el-button size="small" link type="success" @click="quickTest(row)">测试</el-button>
            <el-button size="small" link type="danger" @click="removeScript(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 编辑与测试抽屉 -->
    <el-drawer v-model="drawer" :title="form.id ? `编辑脚本：${form.name}` : '新建 Python 适配器脚本'" size="980px" destroy-on-close>
      <el-form label-width="90px">
        <div style="display:flex; gap:12px">
          <el-form-item label="脚本名称" required style="flex:1"><el-input v-model="form.name" placeholder="如 默安 IAST 生产拉取" /></el-form-item>
          <el-form-item label="脚本编码" required style="flex:1">
            <el-input v-model="form.code" :disabled="!!form.id" placeholder="如 moan-iast-prod（字母数字-_）" />
          </el-form-item>
        </div>
        <el-form-item label="脚本说明"><el-input v-model="form.description" placeholder="接口版本、认证方式与注意事项说明" /></el-form-item>

        <el-form-item label="Python 代码" required>
          <div class="code-editor-wrap">
            <div class="line-numbers" ref="lineNumsRef" aria-hidden="true">
              <div v-for="n in lineCount" :key="n">{{ n }}</div>
            </div>
            <textarea
              ref="codeAreaRef"
              v-model="form.content"
              class="code-area"
              spellcheck="false"
              rows="22"
              @keydown="onCodeKeydown"
              @scroll="syncScroll"
            ></textarea>
          </div>
        </el-form-item>

        <el-divider content-position="left">在线调试（调用真实接口但不写入平台漏洞库）</el-divider>
        <div style="display:flex; gap:10px; align-items:center; flex-wrap:wrap; margin-bottom:8px">
          <el-input v-model="testBaseUrl" placeholder="测试 Base URL（如 https://iast.example.com）" style="width:340px" />
          <el-input v-model="testConfigText" placeholder='附加 config JSON（如 token）' style="flex:1; min-width:240px" />
          <el-button type="success" :loading="testing" @click="runTest">▶ 运行测试</el-button>
          <el-button type="primary" :loading="saving" @click="saveScript">保存脚本</el-button>
        </div>

        <div v-if="testResult || testError" class="test-panel">
          <template v-if="testError">
            <el-alert type="error" :title="testError" :closable="false" show-icon />
          </template>
          <template v-else>
            <el-alert type="success" :closable="false" show-icon :title="`运行成功：共返回 ${testResult.totalCount} 条数据（预览前 ${testResult.items.length} 条）`" />
            <div v-if="testResult.logs" class="log-box">
              <div class="log-title">脚本 print 调试日志</div>
              <pre>{{ testResult.logs }}</pre>
            </div>
            <div class="log-title" style="margin-top:8px">返回数据预览</div>
            <pre class="json-box">{{ prettySample }}</pre>
          </template>
        </div>
      </el-form>
    </el-drawer>

    <!-- 编写指南弹窗 -->
    <el-dialog v-model="helpVisible" title="Python 适配器脚本编写指南" width="780px">
      <div class="guide">
        <h4>1. 两种写法</h4>
        <p><strong>函数式（推荐）</strong>：定义 <code>pull(config)</code> 返回字典列表；可选定义 <code>test_connection(config)</code> 用于工具实例的「测试连接」按钮。</p>
        <p><strong>线性脚本</strong>：直接在顶层写代码，使用已注入的全局变量 <code>config</code>（dict）与 <code>action</code>（字符串），把结果赋给 <code>items</code> 变量。</p>
        <h4>2. 返回字段约定</h4>
        <p>推荐返回字典包含 <code>key</code>（唯一编号，去重用）、<code>message</code>（漏洞标题）、<code>severity</code>（CRITICAL/HIGH/MEDIUM/LOW）、<code>rule</code>（漏洞规则编号）、<code>component</code>（URL/文件位置）、<code>type</code>（如 VULNERABILITY）、<code>sourceTypeCode</code>（IAST/SCA）。返回后可在绑定的清洗配置里做进一步映射与字段清洗。</p>
        <h4>3. 调试技巧</h4>
        <p>代码里可以随意使用 <code>print(...)</code> 输出调试信息，点击「运行测试」会单独展示 print 日志，不会干扰结果解析。仅使用 Python 标准库即可（如 urllib.request），容器内已安装 python3，无需 pip 安装额外依赖。</p>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, nextTick } from 'vue';
import { ElMessage, ElMessageBox } from 'element-plus';
import http from '@/api/http';

const loading = ref(false);
const saving = ref(false);
const testing = ref(false);
const scripts = ref([]);
const keyword = ref('');
const drawer = ref(false);
const helpVisible = ref(false);
const form = reactive({ id: null, name: '', code: '', language: 'python', description: '', content: '' });

const testBaseUrl = ref('');
const testConfigText = ref('{\n  "token": ""\n}');
const testResult = ref(null);
const testError = ref('');

const codeAreaRef = ref(null);
const lineNumsRef = ref(null);

const lineCount = computed(() => (form.content || '').split('\n').length);
const filtered = computed(() => {
  const kw = keyword.value.trim().toLowerCase();
  return scripts.value.filter((s) => !kw || `${s.name} ${s.code} ${s.description || ''}`.toLowerCase().includes(kw));
});
const prettySample = computed(() => JSON.stringify(testResult.value?.items || [], null, 2).slice(0, 8000));

function onCodeKeydown(e) {
  if (e.key === 'Tab') {
    e.preventDefault();
    const el = e.target;
    const start = el.selectionStart;
    const end = el.selectionEnd;
    form.content = form.content.slice(0, start) + '    ' + form.content.slice(end);
    nextTick(() => { el.selectionStart = el.selectionEnd = start + 4; });
  }
}
function syncScroll() {
  if (lineNumsRef.value && codeAreaRef.value) lineNumsRef.value.scrollTop = codeAreaRef.value.scrollTop;
}

async function loadList() {
  loading.value = true;
  try {
    scripts.value = await http.get('/adapter-scripts');
  } catch (e) {
    ElMessage.error(e.message || '加载失败');
  } finally {
    loading.value = false;
  }
}

function openCreate() {
  Object.assign(form, {
    id: null, name: '', code: '', language: 'python', description: '',
    content: 'def pull(config):\n    # config 为实例配置字典，含 baseUrl 等参数\n    return []\n'
  });
  testResult.value = null;
  testError.value = '';
  testConfigText.value = '{\n  "token": ""\n}';
  drawer.value = true;
}

async function openEdit(row) {
  try {
    const detail = await http.get(`/adapter-scripts/${row.id}`);
    Object.assign(form, {
      id: detail.id, name: detail.name, code: detail.code, language: detail.language || 'python',
      description: detail.description || '', content: detail.content
    });
    testResult.value = null;
    testError.value = '';
    testBaseUrl.value = '';
    drawer.value = true;
  } catch (e) {
    ElMessage.error(e.message || '加载脚本失败');
  }
}

function copyAsNew(row) {
  Object.assign(form, {
    id: null, name: `${row.name}（副本）`, code: `${row.code}-copy-${Date.now() % 10000}`,
    language: 'python', description: row.description || '', content: row.content
  });
  testResult.value = null;
  testError.value = '';
  drawer.value = true;
}

function quickTest(row) {
  Object.assign(form, { id: row.id, name: row.name, code: row.code, description: row.description || '', content: row.content });
  testResult.value = null;
  testError.value = '';
  drawer.value = true;
}

async function saveScript() {
  if (!form.name || !form.code || !form.content.trim()) { ElMessage.warning('请填写名称、编码和代码'); return; }
  saving.value = true;
  try {
    if (form.id) await http.put(`/adapter-scripts/${form.id}`, { name: form.name, description: form.description, content: form.content });
    else {
      const created = await http.post('/adapter-scripts', { name: form.name, code: form.code, language: 'python', description: form.description, content: form.content });
      form.id = created.id;
    }
    ElMessage.success('脚本已保存');
    await loadList();
  } catch (e) {
    ElMessage.error(e.message || '保存失败');
  } finally {
    saving.value = false;
  }
}

async function runTest() {
  testError.value = '';
  testResult.value = null;
  let cfg = {};
  try { cfg = JSON.parse(testConfigText.value || '{}'); } catch (e) { ElMessage.warning('config JSON 格式有误'); return; }
  testing.value = true;
  try {
    testResult.value = await http.post('/adapter-scripts/test', { content: form.content, baseUrl: testBaseUrl.value, config: cfg, timeoutMs: 90000 });
  } catch (e) {
    testError.value = e.message || '脚本运行失败';
  } finally {
    testing.value = false;
  }
}

async function removeScript(row) {
  try {
    await ElMessageBox.confirm(`确认删除脚本「${row.name}」？`, '删除确认', { type: 'warning' });
    await http.delete(`/adapter-scripts/${row.id}`);
    ElMessage.success('已删除');
    await loadList();
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') ElMessage.error(e.message || '删除失败');
  }
}

onMounted(loadList);
</script>

<style scoped>
.page-desc { color: var(--muted); margin: 0 0 14px; line-height: 1.6; font-size: 13px; }
.code-editor-wrap { display: flex; width: 100%; border: 1px solid var(--border); border-radius: 6px; background: #0d1420; overflow: hidden; }
.line-numbers { width: 44px; background: #111a28; color: #64748b; font-family: Consolas, monospace; font-size: 12.5px; line-height: 20px; text-align: right; padding: 10px 8px 10px 0; user-select: none; overflow: hidden; max-height: 480px; }
.code-area { flex: 1; border: none; outline: none; resize: vertical; background: transparent; color: #e6edf5; font-family: "JetBrains Mono", Consolas, monospace; font-size: 12.5px; line-height: 20px; padding: 10px; max-height: 480px; white-space: pre; }
.test-panel { margin-top: 12px; width: 100%; }
.log-title { font-size: 12px; font-weight: 600; color: var(--muted); margin-bottom: 4px; }
.log-box pre, .json-box { background: #0d1420; color: #9ae6d9; border: 1px solid var(--border); border-radius: 6px; padding: 10px; margin: 4px 0 0; font-size: 12px; max-height: 180px; overflow: auto; white-space: pre-wrap; word-break: break-all; }
.json-box { color: #cbd5e1; max-height: 240px; }
.guide h4 { margin: 10px 0 4px; color: var(--text); }
.guide p { color: var(--text-secondary); line-height: 1.7; margin: 4px 0; }
</style>
