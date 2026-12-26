import { createRouter, createWebHistory } from 'vue-router';
import { authState, fetchMe, hasPerm } from '@/stores/auth';

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', name: 'login', component: () => import('@/views/Login.vue'), meta: { public: true } },
    {
      path: '/',
      component: () => import('@/components/AppLayout.vue'),
      redirect: '/workbench/posture',
      children: [
      { path: "vulnerabilities", name: "vuln-list", component: () => import("@/views/VulnList.vue"), meta: {"module": "vuln", "title": "漏洞列表", "perm": "vuln.list"} },
      { path: "vulnerabilities/entry", name: "vuln-entry", component: () => import("@/views/VulnEntry.vue"), meta: {"module": "vuln", "title": "录入漏洞", "perm": "vuln.entry"} },
      { path: "vulnerabilities/reports", name: "vuln-reports", component: () => import("@/views/ReportList.vue"), meta: {"module": "vuln", "title": "报告中心", "perm": "vuln.report"} },
      { path: "vulnerabilities/baseline", name: "vuln-baseline", component: () => import("@/views/Baseline.vue"), meta: {"module": "vuln", "title": "漏洞基线", "perm": "vuln.baseline"} },
      { path: "vulnerabilities/whitelist", name: "vuln-whitelist", component: () => import("@/views/Whitelist.vue"), meta: {"module": "vuln", "title": "漏洞白名单", "perm": "vuln.whitelist"} },
      { path: "vulnerabilities/regulatory", name: "vuln-regulatory", component: () => import("@/views/RegulatoryList.vue"), meta: {"module": "vuln", "title": "监管漏洞", "perm": "vuln.regulatory"} },
      { path: "vulnerabilities/campaigns", name: "vuln-campaigns", component: () => import("@/views/CampaignList.vue"), meta: {"module": "vuln", "title": "漏洞战役", "perm": "vuln.campaign"} },
      { path: "vulnerabilities/campaigns/:id", name: "vuln-campaign-detail", component: () => import("@/views/CampaignDetail.vue"), meta: {"module": "vuln", "title": "战役详情", "perm": "vuln.campaign"} },
      { path: "vulnerabilities/risk", name: "vuln-risk", component: () => import("@/views/RiskAnalysis.vue"), meta: {"module": "vuln", "title": "风险排查", "perm": "vuln.list"} },
      { path: "workbench/posture", name: "workbench-posture", component: () => import("@/views/Posture.vue"), meta: {"module": "posture", "title": "漏洞态势", "perm": "workbench.posture"} },
      { path: "work-orders/todos", name: "work-order-todos", component: () => import("@/views/TodoCenter.vue"), meta: {"module": "workorder", "title": "我的待办", "perm": "vuln.todo"} },
      { path: "work-orders/timing", name: "work-order-timing", component: () => import("@/views/TimingScreen.vue"), meta: {"module": "workorder", "title": "处理时效", "perm": "vuln.todo"} },
      { path: "notifications", name: "notify-inbox", component: () => import("@/views/Inbox.vue"), meta: {"module": "workorder", "title": "消息"} },
      { path: "work-orders/:id", name: "work-order-detail", component: () => import("@/views/WorkOrderDetail.vue"), meta: {"module": "workorder", "title": "工单详情", "perm": "vuln.workorder"} },
      { path: "vulnerabilities/:id", name: "vuln-detail", component: () => import("@/views/VulnDetail.vue"), meta: {"module": "vuln", "title": "漏洞详情", "perm": "vuln.detail"} },
      { path: "assets/projects", name: "asset-projects", component: () => import("@/views/Projects.vue"), meta: {"module": "asset", "title": "项目资产", "perm": "asset.projects"} },
      { path: "assets/app-systems", name: "asset-systems", component: () => import("@/views/AppSystems.vue"), meta: {"module": "asset", "title": "应用系统", "perm": "asset.app-systems"} },
      { path: "assets/app-subsystems", name: "asset-subsystems", component: () => import("@/views/Subsystems.vue"), meta: {"module": "asset", "title": "系统模块", "perm": "asset.app-subsystems"} },
      { path: "assets/repos", name: "asset-repos", component: () => import("@/views/AssetRepos.vue"), meta: {"module": "asset", "title": "仓库地址管理", "perm": "asset.repos"} },
      { path: "discovery/tasks", name: "scan-tasks", component: () => import("@/views/ScanTasks.vue"), meta: {"module": "vuln", "title": "任务列表", "perm": "discovery.tasks"} },
      { path: "discovery/compare", name: "scan-compare", component: () => import("@/views/Compare.vue"), meta: {"module": "vuln", "title": "扫描对比", "perm": "discovery.compare"} },
      { path: "discovery/gate", name: "scan-gate", component: () => import("@/views/GatePolicies.vue"), meta: {"module": "vuln", "title": "任务门禁", "perm": "discovery.gate"} },
      { path: "discovery/sync", name: "tool-sync", component: () => import("@/views/Sync.vue"), meta: {"module": "vuln", "title": "发起检测任务", "perm": "discovery.tasks.sync", "hidden": true} },
      { path: "discovery/tools", name: "discovery-tools", component: () => import("@/views/Tools.vue"), meta: {"module": "system", "title": "工具实例", "perm": "discovery.tools"} },
      { path: "discovery/cleansing", name: "discovery-cleansing", component: () => import("@/views/Cleansing.vue"), meta: {"module": "system", "title": "清洗映射配置", "perm": "discovery.cleansing"} },
      { path: "discovery/scripts", name: "discovery-scripts", component: () => import("@/views/AdapterScripts.vue"), meta: {"module": "system", "title": "接入脚本", "perm": "discovery.tools"} },
      { path: "profiles/security", name: "security-profile", component: () => import("@/views/SecurityProfile.vue"), meta: {"module": "asset", "title": "漏洞画像", "perm": "profile.security"} },
      { path: "system/org", name: "system-org", component: () => import("@/views/Org.vue"), meta: {"module": "system", "title": "组织架构", "perm": "system.org"} },
      { path: "system/users", name: "system-users", component: () => import("@/views/Users.vue"), meta: {"module": "system", "title": "人员维护", "perm": "system.users"} },
      { path: "system/roles", name: "system-roles", component: () => import("@/views/Roles.vue"), meta: {"module": "system", "title": "角色权限", "perm": "system.roles"} },
      { path: "system/logs", name: "system-logs", component: () => import("@/views/Logs.vue"), meta: {"module": "system", "title": "日志管理", "perm": "system.logs"} },
      { path: "system/ops-logs", name: "system-ops-logs", component: () => import("@/views/OpsLogs.vue"), meta: {"module": "system", "title": "运维日志", "perm": "system.logs"} },
      { path: "system/config", name: "system-config", component: () => import("@/views/Config.vue"), meta: {"module": "system", "title": "系统信息配置", "perm": "system.config"} },
      { path: "system/ai-config", name: "system-ai-config", component: () => import("@/views/AiModelConfig.vue"), meta: {"module": "system", "title": "大模型配置", "perm": "system.ai-config"} },
      { path: "system/vuln-config", name: "system-vuln-config", component: () => import("@/views/VulnConfig.vue"), meta: {"module": "system", "title": "漏洞信息配置", "perm": "system.vuln-config"} },
      { path: "system/field-catalog", name: "system-field-catalog", component: () => import("@/views/FieldCatalog.vue"), meta: {"module": "system", "title": "漏洞字段目录", "perm": "system.field-catalog"} },
      { path: "system/vuln-tags", name: "system-vuln-tags", component: () => import("@/views/VulnTags.vue"), meta: {"module": "system", "title": "漏洞标签", "perm": "system.vuln-tags"} },
      { path: "system/update", name: "system-update", component: () => import("@/views/PlatformUpdate.vue"), meta: {"module": "system", "title": "平台更新", "perm": "system.update"} },
      { path: "system/password-policy", name: "system-password-policy", component: () => import("@/views/PasswordPolicy.vue"), meta: {"module": "system", "title": "密码策略管理", "perm": "system.password-policy"} },
      { path: "system/notifications", name: "system-notifications", component: () => import("@/views/NotificationEvents.vue"), meta: {"module": "system", "title": "消息通知", "perm": "system.notifications"} },
      { path: "system/workflows", name: "system-workflows", component: () => import("@/views/Workflows.vue"), meta: {"module": "system", "title": "流程管理", "perm": "system.workflows"} },
      { path: "system/account", name: "system-account", component: () => import("@/views/Account.vue"), meta: {"module": "system", "title": "账号与改密", "perm": "system.account"} }
      ]
    }
  ]
});

router.beforeEach(async (to) => {
  const token = localStorage.getItem('vuln.token');
  if (to.meta && to.meta.public) return true;
  if (!token) return { path: '/login', query: { redirect: to.fullPath } };
  if (!authState.me) {
    try { await fetchMe(); } catch (e) { return { path: '/login', query: { redirect: to.fullPath } }; }
  }
  const perm = to.meta && to.meta.perm;
  if (perm && !hasPerm(perm)) return { path: '/workbench/posture' };
  return true;
});

export default router;
