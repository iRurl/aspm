package com.vuln.platform.ops;

import java.util.Map;

public final class OpsCategories {
   public static final String TOOL = "tool";
   public static final String IMPORT = "import";
   public static final String EXPORT = "export";
   public static final String QUERY = "query";
   public static final String VULN = "vuln";
   public static final String ASSET = "asset";
   public static final String WORKORDER = "workorder";
   public static final String AI = "ai";
   public static final String AUTH = "auth";
   public static final String SYSTEM = "system";
   public static final String TOOL_WIRE = "tool-wire";
   private static final Map<String, String> LABELS = Map.ofEntries(
      Map.entry("tool", "工具对接"),
      Map.entry("import", "数据导入"),
      Map.entry("export", "查询导出"),
      Map.entry("query", "条件查询"),
      Map.entry("vuln", "漏洞处置"),
      Map.entry("asset", "资产维护"),
      Map.entry("workorder", "工单流转"),
      Map.entry("ai", "大模型"),
      Map.entry("auth", "登录认证"),
      Map.entry("system", "系统配置"),
      Map.entry("tool-wire", "工具报文")
   );

   private OpsCategories() {
   }

   public static boolean allowed(String category) {
      return LABELS.containsKey(category);
   }

   public static String label(String category) {
      return LABELS.getOrDefault(category, category);
   }
}
