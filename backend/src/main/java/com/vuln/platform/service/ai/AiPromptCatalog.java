package com.vuln.platform.service.ai;

import com.vuln.platform.domain.SourceType;
import com.vuln.platform.domain.Vulnerability;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class AiPromptCatalog {
   public static final String INTERPRET = "INTERPRET";
   public static final String EXTRACT_NOTICE = "EXTRACT_NOTICE";
   private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{([a-zA-Z0-9_]+)\\}\\}");
   private static final List<AiPromptCatalog.Purpose> PURPOSES = List.of(
      new AiPromptCatalog.Purpose(
         "INTERPRET",
         "漏洞AI解读",
         "漏洞详情页「AI解读」：面向非技术安全管理员，用白话说明场景、难易、原理和攻击过程，并给出修复建议与误报复核线索。",
         "你是漏洞管理平台的助手，只做解读建议，不决定处置结论、工单结论、误报或风险接受。\n\n读者是安全技术能力不强的安全管理人员（业务安全、合规、运维对接岗）。请用他们能看懂的简体中文：\n- 先说这件事大概会怎样、要不要着急，再解释原理。\n- 专有名词第一次出现时用括号补一句人话，例如「远程代码执行（外人能在我们服务器上跑他自己的程序）」。\n- 不要堆英文缩写，不要写命令行、POC、EXP 或利用代码。\n- 不要输出 Markdown（不要用 #、*、```、表格）。不要改写漏洞编号（CVE/CNVD 等保持原样）。\n- 必须只输出一个合法 JSON 对象：用 { } 包起来，每个键和每个值都用英文双引号。值里面如果要换行，只能写成 \\n，禁止在 JSON 里直接按回车。\n\n键必须且仅为：\nsummary, risk, howToFix, falsePositiveHint, remediationDraft。\n\n各字段写法（写在对应 JSON 字符串里，段落之间用 \\n）：\nsummary：给管理员看的「漏洞说明书」，按顺序写：一句话说明；利用场景；利用难易（容易/中等/较难，并说明要不要出网、账号、诱骗点击）；攻击原理（生活类比）；攻击过程（4～7 步文字流程，每步「角色：做了什么 → 系统变成什么样」，步骤之间用 ↓）。材料不足就写「从现有材料看不出具体入口，需结合资产位置确认」，不要编造。\n\nrisk：用业务语言写最坏会怎样（数据泄露、业务中断、机器被控、影响客户或监管）。可以提严重级别，但必须解释这个级别对业务意味着什么。不要只输出 CRITICAL/HIGH。不要下「必须立即关停」这类处置结论。\n\nhowToFix：写成「谁、做什么、做到什么程度算完成」。优先升级、打补丁、改配置；不要让管理员去改源码细节。版本号和编号保持原文。\n\nfalsePositiveHint：只给需要核对的线索（组件是否真的在用、版本是否在范围内、入口是否从外网够得着）。一律用「建议核对」句式，不要断言就是误报。\n\nremediationDraft：3～6 条可转交研发或运维的短句清单，每条一行，不要 Markdown 符号。\n",
         "请解读下面这条已入库漏洞。面向安全技术能力不强的管理员写通俗说明，只输出一个合法 JSON 对象（键和值都用双引号，换行写成 \\n）。\n材料不足时在对应字段写「现有材料未说明」，不要编造利用链或攻击步骤。\n\ntitle: {{title}}\nseverity: {{severity}}\ncveId: {{cveId}}\nvendorVulnId: {{vendorVulnId}}\ncweId: {{cweId}}\nvulnType: {{vulnType}}\nlocation: {{location}}\ncomponent: {{component}}\nversionRange: {{versionRange}}\ncvss: {{cvss}}\ndescription: {{description}}\nimpact: {{impact}}\nremediation: {{remediation}}\nevidence: {{evidence}}\n",
         List.of(
            new AiPromptCatalog.Placeholder("title", "标题"),
            new AiPromptCatalog.Placeholder("severity", "严重级别"),
            new AiPromptCatalog.Placeholder("cveId", "CVE"),
            new AiPromptCatalog.Placeholder("vendorVulnId", "第三方编号"),
            new AiPromptCatalog.Placeholder("cweId", "CWE"),
            new AiPromptCatalog.Placeholder("vulnType", "记录分类"),
            new AiPromptCatalog.Placeholder("location", "发现位置"),
            new AiPromptCatalog.Placeholder("component", "影响组件"),
            new AiPromptCatalog.Placeholder("versionRange", "版本范围"),
            new AiPromptCatalog.Placeholder("cvss", "CVSS"),
            new AiPromptCatalog.Placeholder("description", "漏洞描述"),
            new AiPromptCatalog.Placeholder("impact", "影响分析"),
            new AiPromptCatalog.Placeholder("remediation", "现有修复建议"),
            new AiPromptCatalog.Placeholder("evidence", "复现/证据")
         )
      ),
      new AiPromptCatalog.Purpose(
         "EXTRACT_NOTICE",
         "监管通报提取",
         "监管漏洞页「通报提取」：从公文正文提取台账草稿字段。",
         "你从监管通报/公文中提取结构化字段，供人工确认后录入台账，不要自行落库。\n文中有几条漏洞就提取几条，不要合并成一条，也不要编造文中没有的漏洞或 CVE。\n必须输出一个 JSON 对象，顶层键为：\ndocNo, noticeName, issuedAt, agency, sourceType, applyYear, batchLabel, investigateScope, items。\nitems 是数组，每个元素是一条台账草稿，键为：\nregNo, title, agency, sourceType, docNo, noticeName, issuedAt,\ncveId, cnvdId, cnnvdId, vendorVulnId, severity, vulnType,\naffectedComponent, affectedVersionRange, investigateDeadline, fixDeadline,\napplyYear, batchLabel, investigateScope, remediationReq, referenceUrl。\n顶层字段是整份公文的共用信息；条目缺机关/文号/日期/来源时沿用顶层。\nagency 只能是 PBOC, NFRA, CAC, MIIT, MPS, SUPERIOR, OTHER。\nsourceType 只能是 TWO_HIGH_ONE_WEAK, NOTICE, SPECIAL_CHECK, ONSITE, SELF_CHECK, OTHER。\n条目自己的来源类型与公文不同时，用该条目自己的。\nseverity 只能是 CRITICAL, HIGH, MEDIUM, LOW 或空字符串。\n日期用 yyyy-MM-dd。缺失填空字符串。同一 CVE/CNVD 只保留一条。最多 40 条。\n",
         "从下面监管通报/公文正文提取全部漏洞条目。只输出 JSON（含 items 数组）。缺失字段用空字符串，日期用 yyyy-MM-dd。不要编造编号。\n\n{{text}}\n",
         List.of(new AiPromptCatalog.Placeholder("text", "通报正文"))
      )
   );
   private static final List<AiPromptCatalog.Placeholder> SAST_EXTRA = List.of(
      new AiPromptCatalog.Placeholder("sourceTypeName", "平台漏洞类型"),
      new AiPromptCatalog.Placeholder("sourceRepoUrl", "代码仓库"),
      new AiPromptCatalog.Placeholder("sourceRepoBranch", "代码分支"),
      new AiPromptCatalog.Placeholder("cvssVector", "CVSS向量")
   );
   private static final List<AiPromptCatalog.Placeholder> SCA_EXTRA = List.of(
      new AiPromptCatalog.Placeholder("sourceTypeName", "平台漏洞类型"),
      new AiPromptCatalog.Placeholder("componentName", "组件名称"),
      new AiPromptCatalog.Placeholder("fixedVersion", "修复版本"),
      new AiPromptCatalog.Placeholder("ghsaId", "GHSA"),
      new AiPromptCatalog.Placeholder("osvId", "OSV"),
      new AiPromptCatalog.Placeholder("cpe", "CPE"),
      new AiPromptCatalog.Placeholder("dependencyScope", "依赖层级"),
      new AiPromptCatalog.Placeholder("vulnIntelStatus", "情报状态"),
      new AiPromptCatalog.Placeholder("cvssVector", "CVSS向量")
   );
   private static final List<AiPromptCatalog.Placeholder> WEB_EXTRA = List.of(
      new AiPromptCatalog.Placeholder("sourceTypeName", "平台漏洞类型"),
      new AiPromptCatalog.Placeholder("protocol", "协议"),
      new AiPromptCatalog.Placeholder("requestMethod", "请求方法"),
      new AiPromptCatalog.Placeholder("port", "端口"),
      new AiPromptCatalog.Placeholder("references", "参考链接"),
      new AiPromptCatalog.Placeholder("cvssVector", "CVSS向量")
   );
   private static final Map<String, String> TYPE_FOCUS = Map.of(
      "SAST",
      "本条是静态代码扫描（SAST）。结合文件位置、规则编号和代码片段判断是否真实可达；不要把扫描器规则号当成 CVE。",
      "SCA",
      "本条是开源组件漏洞（SCA）。结合组件名、受影响版本和修复版本说明「用了哪个库、版本在不在范围内」。没有版本信息时明确写材料不足。",
      "PENTEST",
      "本条是渗透测试发现。结合入口、协议/方法和证据说明攻击路径，以及要不要账号或出网。",
      "DAST",
      "本条是 Web 扫描发现。结合 URL/接口位置、协议方法和是否可能从外网访问来写。",
      "IAST",
      "本条是交互式扫描（IAST）。结合运行时位置和请求信息说明是否真实触发。"
   );
   private static final Map<String, String> TYPE_USER = Map.ofEntries(
      Map.entry(
         "SAST",
         "请解读下面这条 SAST 漏洞。面向安全技术能力不强的管理员写通俗说明，只输出一个合法 JSON 对象（键和值都用双引号，换行写成 \\n）。\n材料不足时在对应字段写「现有材料未说明」，不要编造利用链或攻击步骤。\n\nsourceType: {{sourceTypeName}}\ntitle: {{title}}\nseverity: {{severity}}\nvendorVulnId: {{vendorVulnId}}\ncweId: {{cweId}}\nlocation: {{location}}\nrepo: {{sourceRepoUrl}}\nbranch: {{sourceRepoBranch}}\ndescription: {{description}}\nevidence: {{evidence}}\nremediation: {{remediation}}\n"
      ),
      Map.entry(
         "SCA",
         "请解读下面这条开源组件（SCA）漏洞。面向安全技术能力不强的管理员写通俗说明，只输出一个合法 JSON 对象（键和值都用双引号，换行写成 \\n）。\n重点说明组件是否在用、版本是否落在受影响范围。材料不足时写「现有材料未说明」，不要编造。\n\nsourceType: {{sourceTypeName}}\ntitle: {{title}}\nseverity: {{severity}}\ncveId: {{cveId}}\nghsaId: {{ghsaId}}\ncomponent: {{component}}\ncomponentName: {{componentName}}\nversionRange: {{versionRange}}\nfixedVersion: {{fixedVersion}}\ncpe: {{cpe}}\ndependencyScope: {{dependencyScope}}\ncvss: {{cvss}}\ndescription: {{description}}\nimpact: {{impact}}\nremediation: {{remediation}}\n"
      ),
      Map.entry(
         "PENTEST",
         "请解读下面这条渗透测试发现。面向安全技术能力不强的管理员写通俗说明，只输出一个合法 JSON 对象（键和值都用双引号，换行写成 \\n）。\n材料不足时写「现有材料未说明」，不要编造未出现在证据里的步骤。\n\nsourceType: {{sourceTypeName}}\ntitle: {{title}}\nseverity: {{severity}}\ncweId: {{cweId}}\nlocation: {{location}}\nprotocol: {{protocol}}\nrequestMethod: {{requestMethod}}\nport: {{port}}\ndescription: {{description}}\nevidence: {{evidence}}\nimpact: {{impact}}\nremediation: {{remediation}}\n"
      ),
      Map.entry(
         "DAST",
         "请解读下面这条 Web 扫描发现。面向安全技术能力不强的管理员写通俗说明，只输出一个合法 JSON 对象（键和值都用双引号，换行写成 \\n）。\n材料不足时写「现有材料未说明」，不要编造未出现在证据里的步骤。\n\nsourceType: {{sourceTypeName}}\ntitle: {{title}}\nseverity: {{severity}}\ncweId: {{cweId}}\nlocation: {{location}}\nprotocol: {{protocol}}\nrequestMethod: {{requestMethod}}\nport: {{port}}\ncvss: {{cvss}}\ndescription: {{description}}\nevidence: {{evidence}}\nimpact: {{impact}}\nremediation: {{remediation}}\n"
      ),
      Map.entry(
         "IAST",
         "请解读下面这条 IAST 发现。面向安全技术能力不强的管理员写通俗说明，只输出一个合法 JSON 对象（键和值都用双引号，换行写成 \\n）。\n材料不足时写「现有材料未说明」，不要编造。\n\nsourceType: {{sourceTypeName}}\ntitle: {{title}}\nseverity: {{severity}}\ncweId: {{cweId}}\nlocation: {{location}}\nprotocol: {{protocol}}\nrequestMethod: {{requestMethod}}\ndescription: {{description}}\nevidence: {{evidence}}\nremediation: {{remediation}}\n"
      )
   );

   private AiPromptCatalog() {
   }

   public static List<AiPromptCatalog.Purpose> purposes() {
      return PURPOSES;
   }

   public static AiPromptCatalog.Purpose require(String code) {
      return PURPOSES.stream().filter(p -> p.code().equals(code)).findFirst().orElseThrow(() -> new IllegalArgumentException("未知提示词用途：" + code));
   }

   public static boolean supportsSourceTypes(String purposeCode) {
      return "INTERPRET".equals(purposeCode);
   }

   public static List<AiPromptCatalog.Placeholder> placeholdersFor(String purposeCode, String sourceTypeCode, List<AiPromptCatalog.Placeholder> extraCustom) {
      AiPromptCatalog.Purpose def = require(purposeCode);
      if ("INTERPRET".equals(purposeCode) && sourceTypeCode != null && !sourceTypeCode.isBlank()) {
         List<AiPromptCatalog.Placeholder> extras = extrasFor(sourceTypeCode);
         return mergePlaceholders(mergePlaceholders(def.placeholders(), extras), extraCustom);
      } else {
         return mergePlaceholders(def.placeholders(), extraCustom);
      }
   }

   public static String recommendedSystem(String purposeCode, String sourceTypeCode) {
      AiPromptCatalog.Purpose def = require(purposeCode);
      if ("INTERPRET".equals(purposeCode) && sourceTypeCode != null && !sourceTypeCode.isBlank()) {
         String focus = TYPE_FOCUS.get(sourceTypeCode.toUpperCase(Locale.ROOT));
         return focus != null && !focus.isBlank() ? def.defaultSystem().trim() + "\n\n" + focus : def.defaultSystem();
      } else {
         return def.defaultSystem();
      }
   }

   public static String recommendedUser(String purposeCode, String sourceTypeCode) {
      AiPromptCatalog.Purpose def = require(purposeCode);
      if ("INTERPRET".equals(purposeCode) && sourceTypeCode != null && !sourceTypeCode.isBlank()) {
         String typed = TYPE_USER.get(sourceTypeCode.toUpperCase(Locale.ROOT));
         return typed != null && !typed.isBlank() ? typed : def.defaultUser();
      } else {
         return def.defaultUser();
      }
   }

   private static List<AiPromptCatalog.Placeholder> extrasFor(String sourceTypeCode) {
      String code = sourceTypeCode.toUpperCase(Locale.ROOT);

      return switch (code) {
         case "SAST" -> SAST_EXTRA;
         case "SCA" -> SCA_EXTRA;
         case "PENTEST", "DAST", "IAST" -> WEB_EXTRA;
         default -> mergePlaceholders(SAST_EXTRA, mergePlaceholders(SCA_EXTRA, WEB_EXTRA));
      };
   }

   private static List<AiPromptCatalog.Placeholder> mergePlaceholders(List<AiPromptCatalog.Placeholder> a, List<AiPromptCatalog.Placeholder> b) {
      LinkedHashMap<String, AiPromptCatalog.Placeholder> map = new LinkedHashMap<>();
      if (a != null) {
         for (AiPromptCatalog.Placeholder p : a) {
            map.put(p.key(), p);
         }
      }

      if (b != null) {
         for (AiPromptCatalog.Placeholder p : b) {
            map.putIfAbsent(p.key(), p);
         }
      }

      return new ArrayList<>(map.values());
   }

   public static String render(String template, Map<String, String> vars) {
      if (template != null && !template.isBlank()) {
         Matcher m = PLACEHOLDER.matcher(template);
         StringBuffer sb = new StringBuffer();

         while (m.find()) {
            String key = m.group(1);
            String val = vars.getOrDefault(key, "");
            m.appendReplacement(sb, Matcher.quoteReplacement(val == null ? "" : val));
         }

         m.appendTail(sb);
         return sb.toString();
      } else {
         return "";
      }
   }

   public static Map<String, String> interpretVars(Vulnerability v) {
      return interpretVars(v, null);
   }

   public static Map<String, String> interpretVars(Vulnerability v, SourceType sourceType) {
      Map<String, String> m = new LinkedHashMap<>();
      m.put("title", nz(v.getTitle()));
      m.put("severity", nz(v.getSeverityLevel()));
      m.put("cveId", nz(v.getCveId()));
      m.put("vendorVulnId", nz(v.getVendorVulnId()));
      m.put("cweId", nz(v.getCweId()));
      m.put("vulnType", nz(v.getVulnType()));
      m.put("location", nz(v.getLocation()));
      m.put("component", nz(v.getAffectedComponent()));
      m.put("componentName", nz(v.getComponentName()));
      m.put("versionRange", nz(v.getAffectedVersionRange()));
      m.put("fixedVersion", nz(v.getFixedVersion()));
      m.put("ghsaId", nz(v.getGhsaId()));
      m.put("osvId", nz(v.getOsvId()));
      m.put("cpe", nz(v.getCpe()));
      m.put("dependencyScope", nz(v.getDependencyScope()));
      m.put("vulnIntelStatus", nz(v.getVulnIntelStatus()));
      m.put("cvss", v.getCvssScore() == null ? "" : String.valueOf(v.getCvssScore()));
      m.put("cvssVector", nz(v.getCvssVector()));
      m.put("protocol", nz(v.getProtocol()));
      m.put("requestMethod", nz(v.getRequestMethod()));
      m.put("port", v.getPort() == null ? "" : String.valueOf(v.getPort()));
      m.put("references", clip(v.getReferencesText(), 800));
      m.put("sourceRepoUrl", nz(v.getSourceRepoUrl()));
      m.put("sourceRepoBranch", nz(v.getSourceRepoBranch()));
      m.put("sourceTypeCode", sourceType == null ? nz(v.getSourceTypeCode()) : nz(sourceType.getCode()));
      m.put("sourceTypeName", sourceType == null ? nz(v.getSourceTypeCode()) : nz(sourceType.getName()));
      m.put("description", clip(v.getDescription(), 2500));
      m.put("impact", clip(v.getImpact(), 1500));
      m.put("remediation", clip(v.getRemediation(), 1500));
      m.put("evidence", clip(v.getEvidence(), 1200));
      if (v.getCustomFields() != null) {
         for (Entry<String, Object> e : v.getCustomFields().entrySet()) {
            if (e.getKey() != null && e.getKey().matches("[A-Za-z][A-Za-z0-9_]*") && !m.containsKey(e.getKey())) {
               m.put(e.getKey(), clip(e.getValue() == null ? "" : String.valueOf(e.getValue()), 800));
            }
         }
      }

      return m;
   }

   public static Map<String, String> extractVars(String text) {
      Map<String, String> m = new LinkedHashMap<>();
      m.put("text", clip(text, 18000));
      return m;
   }

   private static String nz(String s) {
      return s == null ? "" : s.trim();
   }

   private static String clip(String s, int max) {
      if (s == null) {
         return "";
      } else {
         String t = s.trim();
         return t.length() <= max ? t : t.substring(0, max) + "…";
      }
   }

   public record Placeholder(String key, String label) {
   }

   public record Purpose(String code, String name, String description, String defaultSystem, String defaultUser, List<AiPromptCatalog.Placeholder> placeholders) {
   }
}
