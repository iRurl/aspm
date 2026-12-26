<template>
  <div class="page">
    <div class="page-header">
      <h2 class="page-title">消息通知</h2>
    </div>

    <div v-loading="loading">
      <!-- SMTP 邮件配置 -->
      <div class="card">
        <div class="card-head">邮件</div>
        <el-form label-width="110px">
          <el-form-item label="启用">
            <el-switch v-model="mail.enabled" :disabled="!canEdit" />
          </el-form-item>
          <el-form-item label="主机">
            <el-input v-model="mail.host" :disabled="!canEdit" placeholder="smtp.example.com" />
          </el-form-item>
          <el-form-item label="端口">
            <el-input-number v-model="mail.port" :min="1" :max="65535" :disabled="!canEdit" />
          </el-form-item>
          <el-form-item label="加密">
            <el-switch v-model="mail.starttls" :disabled="!canEdit" active-text="TLS" />
          </el-form-item>
          <el-form-item label="账号">
            <el-input v-model="mail.username" :disabled="!canEdit" />
          </el-form-item>
          <el-form-item label="密码">
            <el-input
              v-model="mail.password"
              type="password"
              show-password
              :disabled="!canEdit"
              :placeholder="mail.passwordSet ? '已保存，留空表示不改' : '请填写密码'"
            />
          </el-form-item>
          <el-form-item label="发件人">
            <el-input v-model="mail.from" :disabled="!canEdit" placeholder="留空则用账号" />
          </el-form-item>
          <el-form-item v-if="canEdit" label="试发送">
            <el-input v-model="testRecipient" placeholder="收件邮箱" style="width: 280px" />
            <el-button style="margin-left: 8px" :loading="testingMail" @click="sendTestMail">试发送</el-button>
          </el-form-item>
          <el-form-item v-if="canEdit">
            <el-button type="primary" :loading="savingMail" @click="saveMail">保存</el-button>
          </el-form-item>
        </el-form>
        <p class="hint">
          启用后，已启用的站内信事件会同时发到收件人邮箱。邮箱为空则跳过。发信失败不影响站内信和工单。
        </p>
      </div>

      <!-- 通知事件列表 -->
      <div class="card">
        <div class="card-head">
          <span class="card-title">
            <span>工单站内信事件</span>
            <el-popover placement="bottom-start" :width="420" trigger="hover">
              <template #reference>
                <button type="button" class="help-btn" aria-label="工单站内信说明">
                  <el-icon :size="16"><QuestionFilled /></el-icon>
                </button>
              </template>
              <div class="help-pop">
                花括号为发送时替换的变量。白名单到期提醒可设置提前天数、提醒次数和通知对象。
              </div>
            </el-popover>
          </span>
        </div>

        <el-table :data="events" stripe border size="small">
          <el-table-column prop="name" label="事件" min-width="160" show-overflow-tooltip />
          <el-table-column prop="code" label="编码" width="220" show-overflow-tooltip />
          <el-table-column label="启用" width="80">
            <template #default="{ row }">{{ row.enabled ? '是' : '否' }}</template>
          </el-table-column>
          <el-table-column label="自己操作不通知" width="140">
            <template #default="{ row }">{{ row.skipSelf ? '是' : '否' }}</template>
          </el-table-column>
          <el-table-column prop="titleTemplate" label="标题" min-width="160" show-overflow-tooltip />
          <el-table-column label="提前提醒" width="100">
            <template #default="{ row }">{{ row.leadDays != null ? row.leadDays + ' 天' : '—' }}</template>
          </el-table-column>
          <el-table-column label="提醒次数" width="90">
            <template #default="{ row }">{{ row.remindTimes != null ? row.remindTimes : '—' }}</template>
          </el-table-column>
          <el-table-column label="通知对象" min-width="180" show-overflow-tooltip>
            <template #default="{ row }">{{ formatTargets(row.remindTargets) }}</template>
          </el-table-column>
          <el-table-column prop="bodyTemplate" label="正文" min-width="280" show-overflow-tooltip />
          <el-table-column label="操作" width="100" fixed="right">
            <template #default="{ row }">
              <el-button v-if="canEdit" link type="primary" @click="openEdit(row)">编辑</el-button>
              <span v-else class="muted">只读</span>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </div>

    <!-- 编辑通知文案弹窗 -->
    <el-dialog v-model="editDialogVisible" title="编辑通知文案" width="640px" destroy-on-close>
      <el-form label-width="140px">
        <el-form-item label="事件">
          <div>
            <div>{{ editForm.name }}（{{ editForm.code }}）</div>
            <p class="hint">{{ editForm.description }}</p>
          </div>
        </el-form-item>
        <el-form-item label="启用">
          <el-switch v-model="editForm.enabled" />
        </el-form-item>
        <el-form-item label="自己操作不通知">
          <el-switch v-model="editForm.skipSelf" />
        </el-form-item>
        <template v-if="editForm.code === 'WHITELIST_EXPIRING'">
          <el-form-item label="提前提醒">
            <el-input-number v-model="editForm.leadDays" :min="1" :max="90" />
            <span class="hint-inline">天</span>
          </el-form-item>
          <el-form-item label="提醒次数">
            <div>
              <el-input-number v-model="editForm.remindTimes" :min="1" :max="30" />
              <p class="hint">到期前这段时间内最多提醒这么多次，每天最多一次。次数多于天数时，按每天一次直到到期。</p>
            </div>
          </el-form-item>
          <el-form-item label="通知对象" required>
            <div>
              <el-checkbox-group v-model="editForm.targets">
                <el-checkbox value="OWNER">系统/模块负责人</el-checkbox>
                <el-checkbox value="ADMIN">管理员</el-checkbox>
                <el-checkbox value="CREATOR">规则创建人</el-checkbox>
              </el-checkbox-group>
              <p class="hint">模块没有负责人时，改通知所属系统负责人。可多选。</p>
            </div>
          </el-form-item>
        </template>
        <el-form-item label="标题模板" required>
          <el-input v-model="editForm.titleTemplate" maxlength="256" show-word-limit />
        </el-form-item>
        <el-form-item label="正文模板" required>
          <el-input v-model="editForm.bodyTemplate" type="textarea" :rows="5" maxlength="2048" show-word-limit />
        </el-form-item>
        <el-form-item label="可用变量">
          <template #label>
            <span class="label-with-help">
              <span>可用变量</span>
              <el-popover placement="bottom-start" :width="360" trigger="hover">
                <template #reference>
                  <button type="button" class="help-btn" aria-label="可用变量说明">
                    <el-icon :size="14"><QuestionFilled /></el-icon>
                  </button>
                </template>
                <div class="help-pop">
                  发送时会替换成实际内容。悬停标签查看含义；描边表示已在标题或正文中使用，未用可点击插入正文。
                </div>
              </el-popover>
            </span>
          </template>
          <div class="var-list">
            <el-tooltip v-for="item in variableTags" :key="item.name" :content="item.hint" placement="top">
              <el-tag
                size="small"
                :type="item.used ? '' : 'info'"
                :effect="item.used ? 'plain' : 'light'"
                class="var-tag"
                @click="insertPlaceholder(item.name)"
              >
                {{ item.label }}<span class="var-code">{{ item.token }}</span>
              </el-tag>
            </el-tooltip>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingEvent" @click="saveEvent">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue';
import { ElMessage } from 'element-plus';
import http from '@/api/http';
import { hasPerm } from '@/stores/auth';

const canEdit = computed(() => hasPerm('system.notifications.edit'));

const loading = ref(false);
const savingMail = ref(false);
const testingMail = ref(false);
const savingEvent = ref(false);
const testRecipient = ref('');
const events = ref([]);

const mail = reactive({
  enabled: false,
  host: '',
  port: 587,
  username: '',
  password: '',
  from: '',
  starttls: true,
  passwordSet: false,
});

const editDialogVisible = ref(false);
const editForm = reactive({
  code: '',
  name: '',
  description: '',
  enabled: true,
  skipSelf: true,
  titleTemplate: '',
  bodyTemplate: '',
  placeholders: '',
  leadDays: 7,
  remindTimes: 3,
  targets: ['OWNER'],
});

// 模板可用占位符的中文说明
const PLACEHOLDER_META = {
  ticketNo: { label: '工单号', hint: '工单号，如 WO-20260910-1' },
  title: { label: '工单标题', hint: '工单标题。单条发起用漏洞名称，批量用「处置工单 · N 条」' },
  stageName: { label: '当前阶段', hint: '工单当前流程阶段名称，如「修复中」' },
  itemCount: { label: '漏洞条数', hint: '本工单内的漏洞条数' },
  actorName: { label: '操作人', hint: '本次操作人（发起、转派或审批的人）' },
  newAssigneeName: { label: '新处理人', hint: '转派后的新处理人姓名' },
  submitterName: { label: '提交人', hint: '提交本次流转审批的人' },
  fromStageName: { label: '源阶段', hint: '流转前所在阶段名称' },
  toStageName: { label: '目标阶段', hint: '流转后进入的阶段名称' },
  remark: { label: '备注原文', hint: '操作时填写的备注原文；没有则为空' },
  remarkLine: { label: '备注行', hint: '有备注时为「备注：xxx。」，没有备注则为空，适合放在句末' },
  ruleNo: { label: '规则编号', hint: '白名单规则编号' },
  expiresAt: { label: '到期时间', hint: '白名单到期时间' },
  daysLeft: { label: '剩余天数', hint: '距离到期的天数，到期当天为 0' },
  daysLeftText: { label: '剩余说明', hint: '「N 天」或「今天到期」' },
  reason: { label: '加白原因', hint: '这条白名单规则的原因' },
};

const variableTags = computed(() => {
  const names = (editForm.placeholders || '')
    .split(',')
    .map((item) => item.trim())
    .filter(Boolean);
  const matches = `${editForm.titleTemplate}\n${editForm.bodyTemplate}`.match(/\{([a-zA-Z0-9_]+)\}/g) || [];
  const usedSet = new Set(matches.map((token) => token.slice(1, -1)));
  return names.map((name) => {
    const meta = PLACEHOLDER_META[name];
    return {
      name,
      used: usedSet.has(name),
      label: meta?.label || name,
      hint: meta?.hint || `{${name}}`,
      token: `{${name}}`,
    };
  });
});

function formatTargets(value) {
  if (!value) return '—';
  const labels = { OWNER: '系统/模块负责人', ADMIN: '管理员', CREATOR: '规则创建人' };
  return value.split(',').map((item) => labels[item.trim()] || item.trim()).filter(Boolean).join('、') || '—';
}

function insertPlaceholder(name) {
  if (!canEdit.value) return;
  const token = `{${name}}`;
  if (editForm.bodyTemplate.includes(token) || editForm.titleTemplate.includes(token)) return;
  const body = editForm.bodyTemplate;
  editForm.bodyTemplate = body && !/\s$/.test(body) ? `${body} ${token}` : `${body}${token}`;
}

async function loadAll() {
  loading.value = true;
  try {
    const [eventList, mailConfig] = await Promise.all([
      http.get('/notification-events'),
      http.get('/system/mail'),
    ]);
    events.value = eventList || [];
    mail.enabled = !!mailConfig.enabled;
    mail.host = mailConfig.host || '';
    mail.port = mailConfig.port || 587;
    mail.username = mailConfig.username || '';
    mail.from = mailConfig.from || '';
    mail.starttls = mailConfig.starttls !== false;
    mail.passwordSet = !!mailConfig.passwordSet;
    mail.password = '';
  } catch (e) {
    ElMessage.error(e.message);
  } finally {
    loading.value = false;
  }
}

async function saveMail() {
  savingMail.value = true;
  try {
    const data = await http.put('/system/mail', {
      enabled: mail.enabled,
      host: mail.host.trim(),
      port: mail.port,
      username: mail.username.trim(),
      from: mail.from.trim(),
      starttls: mail.starttls,
      password: mail.password,
    });
    mail.passwordSet = !!data.passwordSet;
    mail.password = '';
    ElMessage.success('已保存');
  } catch (e) {
    ElMessage.error(e.message);
  } finally {
    savingMail.value = false;
  }
}

async function sendTestMail() {
  if (!testRecipient.value.trim()) {
    ElMessage.warning('请填写收件邮箱');
    return;
  }
  testingMail.value = true;
  try {
    await http.post('/system/mail/test', { to: testRecipient.value.trim() });
    ElMessage.success('已发送');
  } catch (e) {
    ElMessage.error(e.message);
  } finally {
    testingMail.value = false;
  }
}

function openEdit(row) {
  Object.assign(editForm, {
    code: row.code,
    name: row.name,
    description: row.description || '',
    enabled: row.enabled,
    skipSelf: row.skipSelf,
    titleTemplate: row.titleTemplate || '',
    bodyTemplate: row.bodyTemplate || '',
    placeholders: row.placeholders || '',
    leadDays: row.leadDays ?? 7,
    remindTimes: row.remindTimes ?? 3,
    targets: (row.remindTargets || 'OWNER').split(',').map((item) => item.trim()).filter(Boolean),
  });
  editDialogVisible.value = true;
}

async function saveEvent() {
  if (!editForm.titleTemplate.trim() || !editForm.bodyTemplate.trim()) {
    ElMessage.warning('请填写标题和正文模板');
    return;
  }
  const isWhitelistExpiring = editForm.code === 'WHITELIST_EXPIRING';
  if (isWhitelistExpiring && !editForm.targets.length) {
    ElMessage.warning('请至少选择一类通知对象');
    return;
  }

  savingEvent.value = true;
  try {
    await http.put(`/notification-events/${encodeURIComponent(editForm.code)}`, {
      enabled: editForm.enabled,
      skipSelf: editForm.skipSelf,
      titleTemplate: editForm.titleTemplate.trim(),
      bodyTemplate: editForm.bodyTemplate.trim(),
      leadDays: isWhitelistExpiring ? editForm.leadDays : undefined,
      remindTimes: isWhitelistExpiring ? editForm.remindTimes : undefined,
      remindTargets: isWhitelistExpiring ? editForm.targets.join(',') : undefined,
    });
    ElMessage.success('已保存');
    editDialogVisible.value = false;
    await loadAll();
  } catch (e) {
    ElMessage.error(e.message);
  } finally {
    savingEvent.value = false;
  }
}

onMounted(loadAll);
</script>

<style scoped>
.page {
  min-width: 0;
  color: var(--el-text-color-primary);
}
.page-title {
  font-size: 18px;
}
.card {
  background: var(--bg-elevated);
  border-radius: 8px;
  padding: 16px;
  color: var(--el-text-color-primary);
  margin-bottom: 16px;
}
.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
  font-weight: 600;
}
.card-title {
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
  margin: 6px 0 0;
  color: var(--el-text-color-secondary);
  font-size: 12px;
  line-height: 1.5;
}
.hint-inline {
  margin-left: 8px;
  color: var(--el-text-color-secondary);
}
.label-with-help {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}
.var-list {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.var-tag {
  cursor: pointer;
}
.var-code {
  margin-left: 4px;
  font-size: 11px;
  opacity: 0.7;
}
.muted {
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
</style>
