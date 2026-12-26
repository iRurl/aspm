package com.vuln.platform.service;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class PermissionCatalog {
   public static final List<PermissionCatalog.Node> TREE = List.of(
      module("mod.posture", "漏洞态势", page("workbench.posture", "漏洞态势")),
      module(
         "mod.vuln",
         "漏洞中心",
         page(
            "vuln.list",
            "漏洞列表",
            btn("vuln.list.create", "录入漏洞"),
            btn("vuln.list.import", "Excel导入"),
            btn("vuln.list.launch", "批量发起处置"),
            btn("vuln.list.edit", "修改信息"),
            btn("vuln.list.batch", "批量处置"),
            btn("vuln.list.disposition", "行内改状态"),
            btn("vuln.list.forceDisposition", "强制改状态（绕过工单）"),
            btn("vuln.list.delete", "删除漏洞"),
            btn("vuln.list.baseline", "加入基线"),
            btn("vuln.list.whitelist", "加白"),
            btn("vuln.list.export", "生成漏洞报告")
         ),
         page("vuln.entry", "录入漏洞页", btn("vuln.entry.save", "保存入库")),
         page(
            "vuln.detail",
            "漏洞详情",
            btn("vuln.detail.edit", "修改信息"),
            btn("vuln.detail.disposition", "改状态"),
            btn("vuln.detail.forceDisposition", "强制改状态（绕过工单）"),
            btn("vuln.detail.delete", "删除漏洞"),
            btn("vuln.detail.baseline", "加入基线"),
            btn("vuln.detail.whitelist", "加白")
         ),
         page("vuln.baseline", "漏洞基线", btn("vuln.baseline.view", "查看"), btn("vuln.baseline.manage", "维护基线")),
         page("vuln.whitelist", "漏洞白名单", btn("vuln.whitelist.view", "查看"), btn("vuln.whitelist.manage", "维护加白"), btn("vuln.whitelist.permanent", "永久加白")),
         page("vuln.regulatory", "监管漏洞", btn("vuln.regulatory.manage", "维护台账"), btn("vuln.regulatory.export", "生成监管报告")),
         page("vuln.campaign", "漏洞战役", btn("vuln.campaign.manage", "维护战役")),
         page(
            "discovery.tasks",
            "任务列表",
            btn("discovery.tasks.sync", "发起检测任务"),
            btn("discovery.tasks.edit", "编辑任务"),
            btn("discovery.tasks.delete", "删除任务"),
            btn("discovery.tasks.baseline", "加入安全基线"),
            btn("discovery.tasks.pull", "拉取同步"),
            btn("discovery.tasks.export", "导出扫描报告")
         ),
         page("discovery.compare", "扫描对比", btn("discovery.compare.run", "执行对比")),
         page("discovery.gate", "任务门禁", btn("discovery.gate.manage", "维护策略")),
         page("vuln.report", "报告中心")
      ),
      module("mod.workorder", "工单中心", page("vuln.todo", "我的待办"), page("vuln.workorder", "工单办理"), page("notify.inbox", "消息")),
      module(
         "mod.asset",
         "资产库",
         page("asset.projects", "项目资产", btn("asset.projects.create", "新建"), btn("asset.projects.edit", "编辑"), btn("asset.projects.import", "Excel导入")),
         page(
            "asset.app-systems",
            "应用系统",
            btn("asset.app-systems.create", "新建"),
            btn("asset.app-systems.edit", "编辑"),
            btn("asset.app-systems.import", "Excel导入"),
            btn("asset.app-systems.versions", "版本维护")
         ),
         page(
            "asset.app-subsystems",
            "系统模块",
            btn("asset.app-subsystems.create", "新建"),
            btn("asset.app-subsystems.edit", "编辑"),
            btn("asset.app-subsystems.import", "Excel导入"),
            btn("asset.app-subsystems.versions", "版本维护")
         ),
         page("asset.repos", "仓库地址管理", btn("asset.repos.edit", "编辑"), btn("asset.repos.import", "Excel导入"))
      ),
      module("mod.profile", "漏洞画像", page("profile.security", "漏洞画像", btn("profile.security.query", "查询"))),
      module(
         "mod.system",
         "系统管理",
         page(
            "system.org",
            "组织架构",
            btn("system.org.create", "新建"),
            btn("system.org.edit", "编辑"),
            btn("system.org.delete", "删除"),
            btn("system.org.import", "Excel导入")
         ),
         page(
            "system.users",
            "人员维护",
            btn("system.users.create", "新建"),
            btn("system.users.edit", "编辑"),
            btn("system.users.status", "启停状态"),
            btn("system.users.resetPassword", "重置密码"),
            btn("system.users.import", "Excel导入")
         ),
         page(
            "system.roles",
            "角色权限",
            btn("system.roles.create", "新建角色"),
            btn("system.roles.edit", "修改角色"),
            btn("system.roles.delete", "删除角色"),
            btn("system.roles.config", "保存配置")
         ),
         page("system.logs", "日志管理", btn("system.logs.query", "查询日志"), btn("system.logs.download", "下载运维日志")),
         page(
            "system.config",
            "系统信息配置",
            btn("system.config.editProduct", "修改产品信息"),
            btn("system.config.uploadLogo", "上传Logo")
         ),
         page("system.ai-config", "大模型配置", btn("system.ai-config.edit", "保存配置与提示词")),
         page("system.vuln-config", "漏洞信息配置", btn("system.vuln-config.dedupRule", "漏洞防重复规则")),
         page("system.field-catalog", "漏洞字段目录", btn("system.field-catalog.edit", "编辑字段")),
         page("system.vuln-tags", "漏洞标签"),
         page("system.password-policy", "密码策略管理", btn("system.password-policy.edit", "保存策略")),
         page("system.notifications", "消息通知", btn("system.notifications.edit", "编辑事件文案")),
         page("discovery.tools", "工具实例", btn("discovery.tools.edit", "编辑实例"), btn("discovery.tools.test", "连接测试"), btn("discovery.tools.import", "导入报告")),
         page("discovery.cleansing", "清洗映射配置", btn("discovery.cleansing.edit", "编辑映射")),
         page("discovery.sync", "工具同步", btn("discovery.sync.run", "拉取并入库")),
         page(
            "system.workflows",
            "流程管理",
            btn("system.workflows.create", "新建流程"),
            btn("system.workflows.edit", "编辑流程"),
            btn("system.workflows.delete", "删除流程"),
            btn("system.workflows.publish", "发布版本"),
            btn("system.workflows.rules", "绑定规则")
         ),
         page("system.account", "账号与改密", btn("system.account.password", "修改密码"))
      )
   );
   private static final Map<String, List<String>> LEGACY_EXPAND = Map.of(
      "vuln",
      codesUnder("mod.vuln"),
      "discovery",
      List.of(
         "discovery.tasks",
         "discovery.tasks.sync",
         "discovery.tasks.edit",
         "discovery.tasks.delete",
         "discovery.tasks.baseline",
         "discovery.tasks.pull",
         "discovery.compare",
         "discovery.compare.run",
         "discovery.gate",
         "discovery.gate.manage",
         "discovery.sync",
         "discovery.sync.run",
         "discovery.tools",
         "discovery.tools.edit",
         "discovery.tools.test",
         "discovery.tools.import",
         "discovery.cleansing",
         "discovery.cleansing.edit"
      ),
      "profile",
      codesUnder("mod.profile"),
      "system",
      codesUnder("mod.system"),
      "asset.projects",
      codesUnderPage("asset.projects"),
      "asset.app-systems",
      codesUnderPage("asset.app-systems"),
      "asset.app-subsystems",
      codesUnderPage("asset.app-subsystems")
   );

   private PermissionCatalog() {
   }

   private static PermissionCatalog.Node module(String code, String label, PermissionCatalog.Node... children) {
      return new PermissionCatalog.Node(code, label, "module", List.of(children));
   }

   private static PermissionCatalog.Node page(String code, String label, PermissionCatalog.Node... children) {
      return new PermissionCatalog.Node(code, label, "page", children.length == 0 ? List.of() : List.of(children));
   }

   private static PermissionCatalog.Node btn(String code, String label) {
      return new PermissionCatalog.Node(code, label, "button", List.of());
   }

   public static List<Map<String, Object>> treeAsMaps() {
      return TREE.stream().map(PermissionCatalog.Node::toMap).toList();
   }

   public static Set<String> allCodes() {
      Set<String> set = new LinkedHashSet<>();
      collect(TREE, set, true);
      return set;
   }

   public static Set<String> selectableCodes() {
      Set<String> set = new LinkedHashSet<>();

      for (PermissionCatalog.Node mod : TREE) {
         collect(mod.children(), set, false);
      }

      return set;
   }

   public static List<String> allSelectableSorted() {
      return selectableCodes().stream().sorted().toList();
   }

   public static List<String> expandLegacy(Collection<String> raw) {
      Set<String> out = new LinkedHashSet<>();
      Set<String> selectable = selectableCodes();

      for (String code : raw) {
         if (code != null && !code.isBlank()) {
            String c = code.trim();
            if (selectable.contains(c)) {
               out.add(c);
            } else {
               List<String> expanded = LEGACY_EXPAND.get(c);
               if (expanded != null) {
                  out.addAll(expanded);
               }
            }
         }
      }

      return out.stream().sorted().toList();
   }

   private static List<String> codesUnder(String moduleCode) {
      for (PermissionCatalog.Node mod : TREE) {
         if (mod.code().equals(moduleCode)) {
            Set<String> set = new LinkedHashSet<>();
            collect(mod.children(), set, false);
            return set.stream().sorted().toList();
         }
      }

      return List.of();
   }

   private static List<String> codesUnderPage(String pageCode) {
      for (PermissionCatalog.Node mod : TREE) {
         for (PermissionCatalog.Node page : mod.children()) {
            if (page.code().equals(pageCode)) {
               Set<String> set = new LinkedHashSet<>();
               set.add(page.code());
               collect(page.children(), set, false);
               return set.stream().sorted().toList();
            }
         }
      }

      return List.of();
   }

   private static void collect(List<PermissionCatalog.Node> nodes, Set<String> out, boolean includeModule) {
      if (nodes != null) {
         for (PermissionCatalog.Node n : nodes) {
            if (includeModule || !"module".equals(n.type())) {
               out.add(n.code());
            }

            collect(n.children(), out, includeModule);
         }
      }
   }

   public record Node(String code, String label, String type, List<PermissionCatalog.Node> children) {
      public Map<String, Object> toMap() {
         Map<String, Object> m = new LinkedHashMap<>();
         m.put("code", this.code);
         m.put("label", this.label);
         m.put("type", this.type);
         if (this.children != null && !this.children.isEmpty()) {
            m.put("children", this.children.stream().map(PermissionCatalog.Node::toMap).toList());
         }

         return m;
      }
   }
}
