package com.vuln.platform.service;

import com.vuln.platform.auth.AuthService;
import com.vuln.platform.domain.AppSubsystem;
import com.vuln.platform.domain.AppSystem;
import com.vuln.platform.domain.AssetRepo;
import com.vuln.platform.domain.OrgUnit;
import com.vuln.platform.domain.ProjectAppSystem;
import com.vuln.platform.domain.ProjectAsset;
import com.vuln.platform.domain.Role;
import com.vuln.platform.domain.SysUser;
import com.vuln.platform.excel.ExcelTheme;
import com.vuln.platform.repository.AppSubsystemRepository;
import com.vuln.platform.repository.AppSystemRepository;
import com.vuln.platform.repository.AssetRepoRepository;
import com.vuln.platform.repository.OrgUnitRepository;
import com.vuln.platform.repository.ProjectAppSystemRepository;
import com.vuln.platform.repository.ProjectAssetRepository;
import com.vuln.platform.repository.RegulatoryVulnRepository;
import com.vuln.platform.repository.RoleRepository;
import com.vuln.platform.repository.SysUserRepository;
import com.vuln.platform.repository.VulnerabilityRepository;
import com.vuln.platform.web.dto.VulnCreateRequest;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.Map.Entry;
import lombok.Generated;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ExcelImportService {
   private final OrgUnitRepository orgUnitRepository;
   private final SysUserRepository sysUserRepository;
   private final RoleRepository roleRepository;
   private final RoleConfigService roleConfigService;
   private final AuthService authService;
   private final ProjectAssetRepository projectAssetRepository;
   private final AppSystemRepository appSystemRepository;
   private final AppSubsystemRepository appSubsystemRepository;
   private final ProjectAppSystemRepository projectAppSystemRepository;
   private final SourceTypeService sourceTypeService;
   private final VulnerabilityRepository vulnerabilityRepository;
   private final VulnManagementService vulnManagementService;
   private final RegulatoryVulnService regulatoryVulnService;
   private final RegulatoryVulnRepository regulatoryVulnRepository;
   private final AssetRepoRepository assetRepoRepository;
   public static final String VULN_IMPORT_TOOL = "excel-import";
   private static final List<String> REGULATORY_HEADERS = List.of(
      "监管编号*",
      "标题*",
      "监管机构*",
      "来源类型*",
      "文号",
      "通报名称",
      "通报日期",
      "CVE",
      "CNVD",
      "CNNVD",
      "厂商编号",
      "监管口径等级",
      "漏洞类型",
      "影响组件",
      "版本范围",
      "排查截止日期",
      "修复截止日期",
      "适用年度",
      "专项批次",
      "台账状态",
      "排查范围",
      "整改要求",
      "参考链接"
   );
   private static final List<String> VULN_HEADERS = List.of(
      "导入键",
      "标题*",
      "严重级别*",
      "第三方编号",
      "CVE",
      "漏洞类型",
      "发现位置",
      "CWE",
      "CVSS评分",
      "CVSS向量",
      "受影响组件",
      "漏洞描述",
      "影响分析",
      "修复建议",
      "复现证据",
      "参考链接",
      "协议",
      "请求方法",
      "端口",
      "项目资产编码",
      "应用系统编码",
      "系统模块编码",
      "来源类型",
      "组件名称",
      "受影响版本范围",
      "修复版本",
      "CPE",
      "依赖层级",
      "GHSA",
      "OSV",
      "披露时间",
      "情报状态",
      "攻击向量"
   );

   public byte[] buildOrgTemplate() {
      return buildStyledTemplate(
         "部门数据",
         "组织架构导入",
         "从表头下一行开始填写，勿修改表头；示例行可删除或改后导入",
         new String[]{"部门编码*", "部门名称*", "上级部门编码", "排序"},
         List.<String[]>of(
            new String[]{"DEMO_HQ", "示例总行", "", "10"},
            new String[]{"DEMO_SEC", "示例信息安全部", "DEMO_HQ", "20"},
            new String[]{"DEMO_RD", "示例研发中心", "DEMO_HQ", "30"},
            new String[]{"DEMO_RD_APP", "示例应用研发组", "DEMO_RD", "10"}
         ),
         new int[]{4200, 5200, 4200, 2400},
         new String[]{
            "从表头下一行开始填写，勿修改表头。",
            "带 * 为必填：部门编码、部门名称。",
            "部门编码全局唯一；同一上级下部门名称不可重复。",
            "上级部门编码留空表示根部门；也可填写本文件中已有编码或系统中已存在编码。",
            "建议先导入上级，再导入下级；系统也会自动按依赖多轮导入。",
            "排序为整数，可留空，默认 0。",
            "已存在相同编码的部门将跳过，不会覆盖。"
         }
      );
   }

   public byte[] buildUserTemplate() {
      return buildStyledTemplate(
         "人员数据",
         "人员导入",
         "从表头下一行开始填写，勿修改表头；示例行可删除或改后导入",
         new String[]{"用户名*", "显示名*", "邮箱", "部门编码", "状态", "初始密码", "角色编码"},
         List.<String[]>of(
            new String[]{"zhangsan", "张三", "zhangsan@example.com", "SEC", "ACTIVE", "Vuln@2026", "APP_OWNER"},
            new String[]{"lisi", "李四", "lisi@example.com", "DEV", "ACTIVE", "", "SUBSYSTEM_OWNER"}
         ),
         new int[]{3600, 3600, 5600, 3600, 2800, 3600, 4800},
         new String[]{
            "从表头下一行开始填写，勿修改表头。",
            "带 * 为必填：用户名、显示名。",
            "用户名全局唯一；已存在则跳过。",
            "部门编码须已存在。",
            "状态可选 ACTIVE（启用）或 DISABLED（停用），默认 ACTIVE。",
            "初始密码可留空，默认 Vuln@2026（至少 6 位）。",
            "角色编码可多个，用英文逗号分隔，如 APP_OWNER,SEC_ANALYST；需为系统已有角色编码。"
         }
      );
   }

   public byte[] buildVulnTemplate() {
      return buildStyledTemplate(
         "漏洞数据",
         "漏洞导入",
         "从表头下一行开始填写，勿修改表头；示例行可删除或改后导入",
         VULN_HEADERS.toArray(new String[0]),
         List.<String[]>of(
            new String[]{
               "demo-log4j-1",
               "SCA 示例 · Log4j RCE",
               "严重",
               "GHSA-jfh8-c2jp-5v3q",
               "CVE-2021-44228",
               "开源组件漏洞",
               "pom.xml > log4j-core",
               "CWE-502",
               "10.0",
               "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:C/C:H/I:H/A:H",
               "log4j-core",
               "Log4j JNDI 注入可导致远程代码执行。",
               "可导致业务主机被接管。",
               "升级 log4j-core 至 2.17.1 及以上。",
               "",
               "https://nvd.nist.gov/vuln/detail/CVE-2021-44228",
               "",
               "",
               "",
               "PJT12342607",
               "SYS-MOBILE",
               "SUB-TRANSFER",
               "SCA",
               "org.apache.logging.log4j:log4j-core",
               ">=2.0.0,<2.17.0",
               "2.17.1",
               "cpe:2.3:a:apache:log4j:2.14.1:*:*:*:*:*:*:*",
               "DIRECT",
               "GHSA-jfh8-c2jp-5v3q",
               "GHSA-jfh8-c2jp-5v3q",
               "2021-12-10",
               "IN_THE_WILD",
               "N"
            },
            new String[]{
               "demo-xss-1",
               "手工示例 · 反射型 XSS",
               "高危",
               "MANUAL-XSS-001",
               "",
               "跨站脚本",
               "/search?q=",
               "CWE-79",
               "7.1",
               "",
               "",
               "搜索参数未编码输出。",
               "可窃取会话或执行恶意脚本。",
               "输出编码并启用 CSP。",
               "",
               "",
               "HTTPS",
               "GET",
               "443",
               "PJT12342607",
               "SYS-MOBILE",
               "SUB-TRANSFER",
               "PENTEST",
               "",
               "",
               "",
               "",
               "",
               "",
               "",
               "",
               "",
               ""
            }
         ),
         null,
         new String[]{
            "从表头下一行开始填写，勿修改「漏洞数据」表头。",
            "带 * 为必填：标题、严重级别。",
            "严重级别可填：严重/高危/中危/低危，或 CRITICAL/HIGH/MEDIUM/LOW。",
            "导入键可选：填写后用于去重（同一导入键已存在则跳过）；留空则每次生成新记录。",
            "项目/系统/系统模块请填系统中已有编码；不存在则该行失败。",
            this.sourceTypeService.importHint(),
            "SCA 相关列（组件名称、版本范围、修复版本、CPE、依赖层级、GHSA/OSV、披露时间、情报状态）可按需填写。",
            "依赖层级：DIRECT（直接）/ TRANSITIVE（传递）；情报状态：PUBLIC/FIXED/HAS_POC/IN_THE_WILD。",
            "披露时间格式：yyyy-MM-dd 或 ISO-8601；与系统「发现时间」不同。"
         }
      );
   }

   public ExcelImportService.ImportResult importVulnerabilities(MultipartFile file, SysUser creator) {
      List<Map<String, String>> rows = this.readSheet(file, "漏洞数据", VULN_HEADERS);
      if (rows.isEmpty()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "没有可导入的漏洞数据行");
      } else {
         Map<String, Long> projectCodes = new HashMap<>();

         for (ProjectAsset p : this.projectAssetRepository.findAll()) {
            projectCodes.put(p.getCode(), p.getId());
         }

         Map<String, Long> systemCodes = this.systemCodeMap();
         Map<String, Long> subsystemCodes = new HashMap<>();
         Map<Long, Long> subsystemToSystem = new HashMap<>();

         for (AppSubsystem s : this.appSubsystemRepository.findAll()) {
            subsystemCodes.put(s.getCode(), s.getId());
            subsystemToSystem.put(s.getId(), s.getAppSystemId());
         }

         int success = 0;
         int skipped = 0;
         List<String> errors = new ArrayList<>();

         for (int i = 0; i < rows.size(); i++) {
            Map<String, String> row = rows.get(i);
            int excelRow = i + 2;

            try {
               String title = val(row, "标题*");
               String severityRaw = val(row, "严重级别*");
               if (title != null && severityRaw != null) {
                  String severity = normalizeSeverity(severityRaw);
                  if (severity == null) {
                     errors.add("第" + excelRow + "行：严重级别无效：" + severityRaw);
                  } else {
                     String importKey = val(row, "导入键");
                     String externalId = importKey != null ? importKey : "import-" + System.currentTimeMillis() + "-" + excelRow;
                     String projectCode = val(row, "项目资产编码");
                     String systemCode = val(row, "应用系统编码");
                     String subsystemCode = valAny(row, "系统模块编码", "子系统编码");
                     Long projectId = null;
                     Long systemId = null;
                     Long subsystemId = null;
                     if (projectCode != null) {
                        projectId = projectCodes.get(projectCode);
                        if (projectId == null) {
                           errors.add("第" + excelRow + "行：项目资产编码不存在：" + projectCode);
                           continue;
                        }
                     }

                     if (systemCode != null) {
                        systemId = systemCodes.get(systemCode);
                        if (systemId == null) {
                           errors.add("第" + excelRow + "行：应用系统编码不存在：" + systemCode);
                           continue;
                        }
                     }

                     if (subsystemCode != null) {
                        subsystemId = subsystemCodes.get(subsystemCode);
                        if (subsystemId == null) {
                           errors.add("第" + excelRow + "行：系统模块编码不存在：" + subsystemCode);
                           continue;
                        }

                        Long expectedSys = subsystemToSystem.get(subsystemId);
                        if (systemId != null && expectedSys != null && !expectedSys.equals(systemId)) {
                           errors.add("第" + excelRow + "行：系统模块不属于该应用系统");
                           continue;
                        }

                        if (systemId == null) {
                           systemId = expectedSys;
                        }
                     }

                     String sourceRaw = val(row, "来源类型");
                     Long sourceTypeId = null;
                     if (sourceRaw != null) {
                        sourceTypeId = this.sourceTypeService.resolveEnabledId(sourceRaw).orElse(null);
                        if (sourceTypeId == null) {
                           errors.add("第" + excelRow + "行：来源类型无效（须为已启用的平台漏洞类型编码或名称）：" + sourceRaw);
                           continue;
                        }
                     }

                     VulnCreateRequest req = new VulnCreateRequest();
                     req.setTitle(title);
                     req.setSeverityLevel(severity);
                     req.setVendorVulnId(val(row, "第三方编号"));
                     req.setCveId(val(row, "CVE"));
                     req.setVulnType(val(row, "漏洞类型"));
                     req.setLocation(val(row, "发现位置"));
                     req.setCweId(val(row, "CWE"));
                     req.setCvssScore(parseDecimal(val(row, "CVSS评分"), excelRow, errors));
                     if (!hasRowError(errors, excelRow)) {
                        req.setCvssVector(val(row, "CVSS向量"));
                        req.setAffectedComponent(val(row, "受影响组件"));
                        req.setDescription(val(row, "漏洞描述"));
                        req.setImpact(val(row, "影响分析"));
                        req.setRemediation(val(row, "修复建议"));
                        req.setEvidence(val(row, "复现证据"));
                        req.setReferencesText(val(row, "参考链接"));
                        req.setProtocol(val(row, "协议"));
                        req.setRequestMethod(val(row, "请求方法"));
                        req.setPort(parsePort(val(row, "端口"), excelRow, errors));
                        if (!hasRowError(errors, excelRow)) {
                           req.setProjectAssetId(projectId);
                           req.setAppSystemId(systemId);
                           req.setAppSubsystemId(subsystemId);
                           req.setSourceTypeId(sourceTypeId);
                           req.setComponentName(val(row, "组件名称"));
                           req.setAffectedVersionRange(val(row, "受影响版本范围"));
                           req.setFixedVersion(val(row, "修复版本"));
                           req.setCpe(val(row, "CPE"));
                           req.setDependencyScope(val(row, "依赖层级"));
                           req.setGhsaId(val(row, "GHSA"));
                           req.setOsvId(val(row, "OSV"));
                           req.setPublishedAt(parsePublishedAt(val(row, "披露时间"), excelRow, errors));
                           if (!hasRowError(errors, excelRow)) {
                              req.setVulnIntelStatus(val(row, "情报状态"));
                              req.setAttackVector(val(row, "攻击向量"));
                              if ("SCA".equalsIgnoreCase(sourceRaw) && req.getComponentName() == null && req.getAffectedComponent() == null) {
                                 errors.add("第" + excelRow + "行：SCA 来源建议填写组件名称或受影响组件");
                              } else {
                                 this.vulnManagementService.create(req, creator, "excel-import", externalId);
                                 success++;
                              }
                           }
                        }
                     }
                  }
               } else {
                  errors.add("第" + excelRow + "行：标题/严重级别不能为空");
               }
            } catch (Exception var28) {
               errors.add("第" + excelRow + "行：导入失败：" + importErrorMessage(var28));
            }
         }

         return new ExcelImportService.ImportResult(success, skipped, errors.size(), errors);
      }
   }

   public byte[] buildRegulatoryTemplate() {
      return buildStyledTemplate(
         "监管漏洞",
         "监管漏洞导入",
         "从表头下一行开始填写，勿修改表头；示例行可删除或改后导入",
         REGULATORY_HEADERS.toArray(new String[0]),
         List.<String[]>of(
            new String[]{
               "REG-2021-LOG4J",
               "Apache Log4j 远程代码执行",
               "人行",
               "两高一弱",
               "银保监发〔2021〕xx 号",
               "Log4j 专项排查",
               "2021-12-15",
               "CVE-2021-44228",
               "",
               "",
               "GHSA-jfh8-c2jp-5v3q",
               "超危",
               "组件 RCE",
               "log4j-core",
               ">=2.0.0,<2.17.0",
               "2021-12-20",
               "2022-01-15",
               "2021",
               "2021 两高一弱",
               "生效",
               "互联网暴露及内部系统中间件",
               "升级至 2.17.1 及以上并复核 JNDI",
               "https://nvd.nist.gov/vuln/detail/CVE-2021-44228"
            },
            new String[]{
               "REG-2024-001",
               "管理后台弱口令",
               "金监总局",
               "专项排查",
               "",
               "2024 一季度通报",
               "2024-03-01",
               "",
               "",
               "",
               "",
               "高危",
               "弱口令",
               "",
               "",
               "2024-03-20",
               "2024-04-15",
               "2024",
               "2024 一季度",
               "生效",
               "对外管理端与测试环境",
               "禁用默认口令并启用多因素",
               ""
            }
         ),
         null,
         new String[]{
            "从表头下一行开始填写，勿修改「监管漏洞」表头。",
            "带 * 为必填：监管编号、标题、监管机构、来源类型。",
            "监管编号全局唯一；已存在则跳过，不会覆盖。",
            "监管机构可填：人行 / 金监总局 / 网信办 / 工信部 / 公安 / 上级行/省联社 / 其他，或 PBOC/NFRA/CAC/MIIT/MPS/SUPERIOR/OTHER。",
            "来源类型可填：两高一弱 / 监管通报 / 专项排查 / 现场检查 / 自查整改 / 其他，或对应英文编码。",
            "监管口径等级可填：超危/高危/中危/低危，或 CRITICAL/HIGH/MEDIUM/LOW。",
            "台账状态可填：生效 / 已废止 / 已替代，默认生效。",
            "日期格式：yyyy-MM-dd。导入后按 CVE、厂商编号、CNVD/CNNVD 自动匹配资产漏洞。"
         }
      );
   }

   public ExcelImportService.ImportResult importRegulatoryVulns(MultipartFile file, SysUser actor) {
      List<Map<String, String>> rows = this.readSheet(file, "监管漏洞", REGULATORY_HEADERS);
      if (rows.isEmpty()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "没有可导入的监管漏洞数据行");
      } else {
         int success = 0;
         int skipped = 0;
         List<String> errors = new ArrayList<>();

         for (int i = 0; i < rows.size(); i++) {
            Map<String, String> row = rows.get(i);
            int excelRow = i + 2;

            try {
               String regNo = val(row, "监管编号*");
               String title = val(row, "标题*");
               String agencyRaw = val(row, "监管机构*");
               String sourceRaw = val(row, "来源类型*");
               if (regNo == null || title == null || agencyRaw == null || sourceRaw == null) {
                  errors.add("第" + excelRow + "行：监管编号/标题/监管机构/来源类型不能为空");
               } else if (this.regulatoryVulnRepository.findByRegNoIgnoreCase(regNo).isPresent()) {
                  skipped++;
               } else {
                  String agency = RegulatoryCatalog.resolveAgency(agencyRaw);
                  if (agency == null) {
                     errors.add("第" + excelRow + "行：监管机构无效：" + agencyRaw);
                  } else {
                     String sourceType = RegulatoryCatalog.resolveSourceType(sourceRaw);
                     if (sourceType == null) {
                        errors.add("第" + excelRow + "行：来源类型无效：" + sourceRaw);
                     } else {
                        String severityRaw = val(row, "监管口径等级");
                        String severity = null;
                        if (severityRaw != null) {
                           severity = RegulatoryCatalog.resolveSeverity(severityRaw);
                           if (severity == null) {
                              errors.add("第" + excelRow + "行：监管口径等级无效：" + severityRaw);
                              continue;
                           }
                        }

                        String statusRaw = val(row, "台账状态");
                        String status = "ACTIVE";
                        if (statusRaw != null) {
                           status = RegulatoryCatalog.resolveStatus(statusRaw);
                           if (status == null) {
                              errors.add("第" + excelRow + "行：台账状态无效：" + statusRaw);
                              continue;
                           }
                        }

                        Integer applyYear = parseYear(val(row, "适用年度"), excelRow, errors);
                        if (!hasRowError(errors, excelRow)) {
                           Map<String, Object> body = new LinkedHashMap<>();
                           body.put("regNo", regNo);
                           body.put("title", title);
                           body.put("agency", agency);
                           body.put("sourceType", sourceType);
                           body.put("docNo", val(row, "文号"));
                           body.put("noticeName", val(row, "通报名称"));
                           body.put("issuedAt", val(row, "通报日期"));
                           body.put("cveId", val(row, "CVE"));
                           body.put("cnvdId", val(row, "CNVD"));
                           body.put("cnnvdId", val(row, "CNNVD"));
                           body.put("vendorVulnId", val(row, "厂商编号"));
                           body.put("severity", severity);
                           body.put("vulnType", val(row, "漏洞类型"));
                           body.put("affectedComponent", val(row, "影响组件"));
                           body.put("affectedVersionRange", val(row, "版本范围"));
                           body.put("investigateDeadline", val(row, "排查截止日期"));
                           body.put("fixDeadline", val(row, "修复截止日期"));
                           body.put("applyYear", applyYear);
                           body.put("batchLabel", val(row, "专项批次"));
                           body.put("status", status);
                           body.put("investigateScope", val(row, "排查范围"));
                           body.put("remediationReq", val(row, "整改要求"));
                           body.put("referenceUrl", val(row, "参考链接"));
                           this.regulatoryVulnService.create(body, actor);
                           success++;
                        }
                     }
                  }
               }
            } catch (ResponseStatusException var22) {
               errors.add("第" + excelRow + "行：" + (var22.getReason() == null ? "导入失败" : var22.getReason()));
            } catch (Exception var23) {
               errors.add("第" + excelRow + "行：导入失败");
            }
         }

         return new ExcelImportService.ImportResult(success, skipped, errors.size(), errors);
      }
   }

   private static Integer parseYear(String raw, int excelRow, List<String> errors) {
      if (raw != null && !raw.isBlank()) {
         try {
            int y = Integer.parseInt(raw.trim());
            if (y >= 2000 && y <= 2100) {
               return y;
            } else {
               errors.add("第" + excelRow + "行：适用年度范围无效");
               return null;
            }
         } catch (NumberFormatException var4) {
            errors.add("第" + excelRow + "行：适用年度必须是整数");
            return null;
         }
      } else {
         return null;
      }
   }

   private static String importErrorMessage(Throwable e) {
      if (e instanceof ResponseStatusException rse) {
         String reason = rse.getReason();
         if (reason != null && !reason.isBlank()) {
            return reason;
         }
      }

      String msg = e.getMessage();
      return msg != null && !msg.isBlank() ? msg : e.getClass().getSimpleName();
   }

   private static String normalizeSeverity(String raw) {
      if (raw == null) {
         return null;
      } else {
         String v = raw.trim().toUpperCase(Locale.ROOT);

         return switch (v) {
            case "CRITICAL", "严重", "超危" -> "CRITICAL";
            case "HIGH", "高危", "高" -> "HIGH";
            case "MEDIUM", "中危", "中" -> "MEDIUM";
            case "LOW", "低危", "低" -> "LOW";
            default -> null;
         };
      }
   }

   private static BigDecimal parseDecimal(String raw, int excelRow, List<String> errors) {
      if (raw == null) {
         return null;
      } else {
         try {
            return new BigDecimal(raw.trim());
         } catch (NumberFormatException var4) {
            errors.add("第" + excelRow + "行：CVSS评分格式无效");
            return null;
         }
      }
   }

   private static Integer parsePort(String raw, int excelRow, List<String> errors) {
      if (raw == null) {
         return null;
      } else {
         try {
            int p = Integer.parseInt(raw.trim());
            if (p >= 1 && p <= 65535) {
               return p;
            } else {
               errors.add("第" + excelRow + "行：端口范围无效");
               return null;
            }
         } catch (NumberFormatException var4) {
            errors.add("第" + excelRow + "行：端口必须是整数");
            return null;
         }
      }
   }

   private static OffsetDateTime parsePublishedAt(String raw, int excelRow, List<String> errors) {
      if (raw == null) {
         return null;
      } else {
         String v = raw.trim();

         try {
            return v.length() == 10 ? LocalDate.parse(v).atStartOfDay().atOffset(ZoneOffset.ofHours(8)) : OffsetDateTime.parse(v);
         } catch (DateTimeParseException var5) {
            errors.add("第" + excelRow + "行：披露时间格式无效（yyyy-MM-dd）");
            return null;
         }
      }
   }

   @Transactional
   public ExcelImportService.ImportResult importOrgUnits(MultipartFile file) {
      List<Map<String, String>> rows = this.readSheet(file, "部门数据", List.of("部门编码*", "部门名称*", "上级部门编码", "排序"));
      if (rows.isEmpty()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "没有可导入的部门数据行");
      } else {
         Map<String, Long> codeToId = new HashMap<>();

         for (OrgUnit ou : this.orgUnitRepository.findAll()) {
            codeToId.put(ou.getCode(), ou.getId());
         }

         int success = 0;
         int skipped = 0;
         List<String> errors = new ArrayList<>();
         Set<Integer> pending = new LinkedHashSet<>();

         for (int i = 0; i < rows.size(); i++) {
            pending.add(i);
         }

         boolean progress = true;

         label90:
         while (!pending.isEmpty() && progress) {
            progress = false;
            Iterator<Integer> it = pending.iterator();

            while (true) {
               int excelRow;
               String code;
               String name;
               String sortRaw;
               Long parentId;
               while (true) {
                  if (!it.hasNext()) {
                     continue label90;
                  }

                  int idx = it.next();
                  Map<String, String> row = rows.get(idx);
                  excelRow = idx + 2;
                  code = trim(row.get("部门编码*"));
                  name = trim(row.get("部门名称*"));
                  String parentCode = trim(row.get("上级部门编码"));
                  sortRaw = trim(row.get("排序"));
                  if (code == null || name == null) {
                     errors.add("第" + excelRow + "行：部门编码/名称不能为空");
                     it.remove();
                  } else if (!codeToId.containsKey(code) && !this.orgUnitRepository.findByCode(code).isPresent()) {
                     parentId = null;
                     if (parentCode == null) {
                        break;
                     }

                     parentId = codeToId.get(parentCode);
                     if (parentId != null) {
                        break;
                     }

                     Optional<OrgUnit> parent = this.orgUnitRepository.findByCode(parentCode);
                     if (parent.isPresent()) {
                        parentId = parent.get().getId();
                        codeToId.put(parentCode, parentId);
                        break;
                     }
                  } else {
                     this.orgUnitRepository.findByCode(code).ifPresent(o -> codeToId.put(o.getCode(), o.getId()));
                     skipped++;
                     it.remove();
                     progress = true;
                  }
               }

               if (this.orgUnitRepository.existsSiblingWithSameName(parentId, name, null)) {
                  errors.add("第" + excelRow + "行：同一上级下已存在同名部门「" + name + "」");
                  it.remove();
               } else {
                  int sort = 0;
                  if (sortRaw != null) {
                     try {
                        sort = Integer.parseInt(sortRaw);
                     } catch (NumberFormatException var22) {
                        errors.add("第" + excelRow + "行：排序必须是整数");
                        it.remove();
                        continue;
                     }
                  }

                  OffsetDateTime now = OffsetDateTime.now();
                  OrgUnit ou = new OrgUnit();
                  ou.setCode(code);
                  ou.setName(name);
                  ou.setParentId(parentId);
                  ou.setSortOrder(sort);
                  ou.setStatus("ACTIVE");
                  ou.setSource("IMPORT");
                  ou.setCreatedAt(now);
                  ou.setUpdatedAt(now);
                  OrgUnit saved = (OrgUnit)this.orgUnitRepository.save(ou);
                  codeToId.put(saved.getCode(), saved.getId());
                  success++;
                  it.remove();
                  progress = true;
               }
            }
         }

         for (Integer idx : pending) {
            Map<String, String> row = rows.get(idx);
            String parentCode = trim(row.get("上级部门编码"));
            errors.add("第" + (idx + 2) + "行：无法解析上级部门编码「" + (parentCode == null ? "" : parentCode) + "」");
         }

         return new ExcelImportService.ImportResult(success, skipped, errors.size(), errors);
      }
   }

   @Transactional
   public ExcelImportService.ImportResult importUsers(MultipartFile file) {
      List<Map<String, String>> rows = this.readSheet(file, "人员数据", List.of("用户名*", "显示名*", "邮箱", "部门编码", "状态", "初始密码", "角色编码"));
      if (rows.isEmpty()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "没有可导入的人员数据行");
      } else {
         Map<String, Long> orgByCode = new HashMap<>();

         for (OrgUnit ou : this.orgUnitRepository.findAll()) {
            orgByCode.put(ou.getCode(), ou.getId());
         }

         Map<String, Long> roleByCode = new HashMap<>();

         for (Role r : this.roleRepository.findAll()) {
            roleByCode.put(r.getCode(), r.getId());
         }

         int success = 0;
         int skipped = 0;
         List<String> errors = new ArrayList<>();

         for (int i = 0; i < rows.size(); i++) {
            Map<String, String> row = rows.get(i);
            int excelRow = i + 2;
            String username = trim(row.get("用户名*"));
            String displayName = trim(row.get("显示名*"));
            String email = trim(row.get("邮箱"));
            String orgCode = trim(row.get("部门编码"));
            String status = trim(row.get("状态"));
            String password = trim(row.get("初始密码"));
            String roleCodes = trim(row.get("角色编码"));
            if (username == null || displayName == null) {
               errors.add("第" + excelRow + "行：用户名/显示名不能为空");
            } else if (email != null && !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
               errors.add("第" + excelRow + "行：邮箱不合法「" + email + "」");
            } else if (this.sysUserRepository.findByUsername(username).isPresent()) {
               skipped++;
            } else {
               Long orgUnitId = null;
               if (orgCode != null) {
                  orgUnitId = orgByCode.get(orgCode);
                  if (orgUnitId == null) {
                     errors.add("第" + excelRow + "行：部门编码不存在「" + orgCode + "」");
                     continue;
                  }
               }

               String st = status == null ? "ACTIVE" : status.toUpperCase(Locale.ROOT);
               if (!"ACTIVE".equals(st) && !"DISABLED".equals(st)) {
                  errors.add("第" + excelRow + "行：状态仅支持 ACTIVE 或 DISABLED");
               } else {
                  List<Long> roleIds = new ArrayList<>();
                  if (roleCodes != null) {
                     boolean badRole = false;

                     for (String rc : roleCodes.split("[,;，；\\s]+")) {
                        if (!rc.isBlank()) {
                           Long rid = roleByCode.get(rc.trim());
                           if (rid == null) {
                              errors.add("第" + excelRow + "行：角色编码不存在「" + rc.trim() + "」");
                              badRole = true;
                              break;
                           }

                           roleIds.add(rid);
                        }
                     }

                     if (badRole) {
                        continue;
                     }
                  }

                  String pwd = password == null ? "Vuln@2026" : password;

                  try {
                     OffsetDateTime now = OffsetDateTime.now();
                     SysUser u = new SysUser();
                     u.setUsername(username);
                     u.setDisplayName(displayName);
                     u.setEmail(email);
                     u.setOrgUnitId(orgUnitId);
                     u.setStatus(st);
                     u.setSource("IMPORT");
                     this.authService.applyPassword(u, pwd, password == null || "Vuln@2026".equals(pwd));
                     u.setCreatedAt(now);
                     u.setUpdatedAt(now);
                     SysUser saved = (SysUser)this.sysUserRepository.save(u);
                     if (!roleIds.isEmpty()) {
                        this.roleConfigService.replaceUserRoles(saved.getId(), roleIds);
                     }

                     success++;
                  } catch (ResponseStatusException var27) {
                     errors.add("第" + excelRow + "行：" + var27.getReason());
                  } catch (Exception var28) {
                     errors.add("第" + excelRow + "行：导入失败");
                  }
               }
            }
         }

         return new ExcelImportService.ImportResult(success, skipped, errors.size(), errors);
      }
   }

   public byte[] buildProjectTemplate() {
      return buildStyledTemplate(
         "项目数据",
         "项目资产导入",
         "从表头下一行开始填写，勿修改表头；示例行可删除或改后导入",
         new String[]{"项目编号*", "项目名称*", "项目类型", "项目状态", "项目阶段", "建设方式", "开始时间", "结束时间", "项目说明", "业主部门编码", "项目经理用户名", "技术经理用户名", "业务经理用户名", "关联应用系统编码"},
         List.<String[]>of(
            new String[]{
               "PJT-DEMO-001", "示例跨境项目", "甲类", "进行中", "建设", "自建", "2024-01-01", "2025-06-30", "演示导入项目", "DEV", "dev_owner", "dev_owner", "admin", "SYS-MOBILE"
            }
         ),
         null,
         new String[]{
            "从表头下一行开始填写，勿修改表头。",
            "带 * 为必填：项目编号、项目名称。",
            "项目编号全局唯一；已存在则跳过。",
            "项目类型：甲类/乙类；状态：进行中/已结束/已关闭/已暂停/已取消。",
            "开始时间/结束时间格式：YYYY-MM-DD 或 YYYY-MM。",
            "业主部门编码、用户名需为系统已有数据。",
            "关联应用系统编码可多个，英文逗号分隔（需已存在）。"
         }
      );
   }

   public byte[] buildAppSystemTemplate() {
      return buildStyledTemplate(
         "应用系统数据",
         "应用系统导入",
         "从表头下一行开始填写，勿修改表头；示例行可删除或改后导入",
         new String[]{"系统编码*", "系统名称*", "系统类型", "状态", "系统描述", "业务部门编码", "开发部门编码", "负责人用户名", "等保级别", "互联网暴露"},
         List.<String[]>of(new String[]{"SYS-DEMO-CHANNEL", "示例渠道系统", "渠道应用", "活跃", "面向客户的渠道应用", "DEV", "DEV", "dev_owner", "三级", "是"}),
         null,
         new String[]{
            "从表头下一行开始填写，勿修改表头。",
            "带 * 为必填：系统编码、系统名称。",
            "系统编码全局唯一；已存在则跳过。",
            "系统类型：渠道应用/核心系统/支撑平台；状态：活跃/下线/规划中。",
            "互联网暴露填写：是/否（或 true/false、1/0）。",
            "业务部门编码、开发部门编码、负责人用户名需为系统已有数据。",
            "旧模板「归属部门编码」仍可作为业务部门编码的别名。"
         }
      );
   }

   public byte[] buildAppSubsystemTemplate() {
      return buildStyledTemplate(
         "系统模块数据",
         "系统模块导入",
         "从表头下一行开始填写，勿修改表头；示例行可删除或改后导入",
         new String[]{"系统模块编码*", "系统模块名称*", "所属应用系统编码*", "类型", "状态", "业务部门编码", "开发部门编码", "负责人用户名", "别名", "互联网暴露"},
         List.<String[]>of(new String[]{"SUB-DEMO-API", "示例转账模块", "SYS-MOBILE", "后端 API", "活跃", "DEV", "DEV", "dev_owner", "transfer-api, demo-transfer", "否"}),
         null,
         new String[]{
            "从表头下一行开始填写，勿修改表头。",
            "带 * 为必填：系统模块编码、系统模块名称、所属应用系统编码。",
            "系统模块编码全局唯一；已存在则跳过。",
            "所属应用系统编码必须已在系统中存在。",
            "类型：后端 API/微服务/前端/批处理；状态：活跃/下线。",
            "业务部门编码、开发部门编码留空时，创建时继承所属应用系统。",
            "别名用于扫描映射，多个用英文逗号分隔。",
            "互联网暴露填是或否；留空则跟随所属应用系统。"
         }
      );
   }

   public byte[] buildAssetRepoTemplate() {
      return buildStyledTemplate(
         "仓库地址数据",
         "仓库地址导入",
         "从表头下一行开始填写，勿修改表头；示例行可删除或改后导入",
         new String[]{"归属类型*", "资产编码*", "仓库类型*", "仓库地址*", "分支", "用户名", "密码", "备注"},
         List.<String[]>of(
            new String[]{"应用系统", "SYS-MOBILE", "Git", "https://git.example.com/demo/mobile.git", "main", "gitbot", "", "示例，导入前请改成真实地址"},
            new String[]{"系统模块", "SUB-DEMO-API", "SVN", "svn://svn.example.com/mobile/api", "trunk", "svnb", "", "所属模块编码需已存在"}
         ),
         null,
         new String[]{
            "从表头下一行开始填写，勿修改表头。",
            "带 * 为必填：归属类型、资产编码、仓库类型、仓库地址。",
            "归属类型填：应用系统 或 系统模块。",
            "资产编码填已存在的应用系统编码或系统模块编码。",
            "仓库类型填：Git 或 SVN。",
            "分支可空；Git 填分支名，SVN 可填路径。",
            "同一归属、类型、地址、分支已存在时更新账号、备注；密码留空则不改原密码。",
            "本页仅平台管理员可导入。"
         }
      );
   }

   @Transactional
   public ExcelImportService.ImportResult importAssetRepos(MultipartFile file, SysUser op) {
      List<String> headers = List.of("归属类型*", "资产编码*", "仓库类型*", "仓库地址*", "分支", "用户名", "密码", "备注");
      List<Map<String, String>> rows = this.readSheet(file, "仓库地址数据", headers);
      if (rows.isEmpty()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "没有可导入的仓库地址数据行");
      } else {
         int success = 0;
         List<String> errors = new ArrayList<>();
         int excelRow = 1;

         for (Map<String, String> row : rows) {
            excelRow++;

            try {
               String scopeType = parseRepoScope(val(row, "归属类型*"));
               String code = val(row, "资产编码*");
               String repoType = parseRepoKind(val(row, "仓库类型*"));
               String repoUrl = val(row, "仓库地址*");
               if (scopeType == null) {
                  errors.add("第" + excelRow + "行：归属类型请填「应用系统」或「系统模块」");
               } else if (code == null) {
                  errors.add("第" + excelRow + "行：资产编码不能为空");
               } else if (repoType == null) {
                  errors.add("第" + excelRow + "行：仓库类型请填 Git 或 SVN");
               } else if (repoUrl == null) {
                  errors.add("第" + excelRow + "行：仓库地址不能为空");
               } else if (repoUrl.length() > 1024) {
                  errors.add("第" + excelRow + "行：仓库地址过长");
               } else {
                  Long scopeId = this.resolveRepoScopeId(scopeType, code);
                  if (scopeId == null) {
                     errors.add("第" + excelRow + "行：找不到编码为 " + code + " 的" + ("APP_SYSTEM".equals(scopeType) ? "应用系统" : "系统模块"));
                  } else {
                     this.upsertAssetRepo(scopeType, scopeId, repoType, repoUrl, val(row, "分支"), val(row, "用户名"), val(row, "密码"), val(row, "备注"), op);
                     success++;
                  }
               }
            } catch (ResponseStatusException var15) {
               errors.add("第" + excelRow + "行：" + (var15.getReason() == null ? "导入失败" : var15.getReason()));
            } catch (Exception var16) {
               errors.add("第" + excelRow + "行：导入失败");
            }
         }

         return new ExcelImportService.ImportResult(success, 0, errors.size(), errors);
      }
   }

   private Long resolveRepoScopeId(String scopeType, String code) {
      return "APP_SYSTEM".equals(scopeType)
         ? this.appSystemRepository.findByCode(code).map(AppSystem::getId).orElse(null)
         : this.appSubsystemRepository.findByCode(code).map(AppSubsystem::getId).orElse(null);
   }

   private void upsertAssetRepo(
      String scopeType, Long scopeId, String repoType, String repoUrl, String branch, String username, String password, String remark, SysUser op
   ) {
      String branchNorm = branch == null ? "" : branch.trim();
      AssetRepo repo = this.assetRepoRepository
         .findByScopeTypeAndScopeIdOrderByIdAsc(scopeType, scopeId)
         .stream()
         .filter(
            other -> repoType.equals(other.getRepoType())
               && repoUrl.equals(other.getRepoUrl())
               && branchNorm.equals(other.getBranch() == null ? "" : other.getBranch().trim())
         )
         .findFirst()
         .orElse(null);
      OffsetDateTime now = OffsetDateTime.now();
      if (repo == null) {
         repo = new AssetRepo();
         repo.setScopeType(scopeType);
         repo.setScopeId(scopeId);
         repo.setCreatedBy(op.getId());
         repo.setCreatedAt(now);
      }

      repo.setRepoType(repoType);
      repo.setRepoUrl(repoUrl);
      repo.setBranch(branchNorm.isEmpty() ? null : branchNorm);
      repo.setUsername(username);
      repo.setRemark(remark);
      if (password != null && !password.isBlank()) {
         repo.setPassword(password.trim());
      }

      repo.setUpdatedBy(op.getId());
      repo.setUpdatedAt(now);
      this.assetRepoRepository.saveAndFlush(repo);
   }

   private static String parseRepoScope(String raw) {
      if (raw == null) {
         return null;
      } else {
         String v = raw.trim();
         if (v.equalsIgnoreCase("APP_SYSTEM") || "应用系统".equals(v) || "系统".equals(v)) {
            return "APP_SYSTEM";
         } else {
            return !v.equalsIgnoreCase("APP_SUBSYSTEM") && !"系统模块".equals(v) && !"子系统".equals(v) ? null : "APP_SUBSYSTEM";
         }
      }
   }

   private static String parseRepoKind(String raw) {
      if (raw == null) {
         return null;
      } else {
         String v = raw.trim().toUpperCase(Locale.ROOT);
         if ("GIT".equals(v)) {
            return "GIT";
         } else {
            return "SVN".equals(v) ? "SVN" : null;
         }
      }
   }

   @Transactional
   public ExcelImportService.ImportResult importProjects(MultipartFile file) {
      List<String> headers = List.of(
         "项目编号*", "项目名称*", "项目类型", "项目状态", "项目阶段", "建设方式", "开始时间", "结束时间", "项目说明", "业主部门编码", "项目经理用户名", "技术经理用户名", "业务经理用户名", "关联应用系统编码"
      );
      List<Map<String, String>> rows = this.readSheet(file, "项目数据", headers);
      if (rows.isEmpty()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "没有可导入的项目数据行");
      } else {
         Map<String, Long> orgByCode = this.orgCodeMap();
         Map<String, Long> userByName = this.userNameMap();
         Map<String, Long> systemByCode = this.systemCodeMap();
         int success = 0;
         int skipped = 0;
         List<String> errors = new ArrayList<>();
         int excelRow = 1;

         for (Map<String, String> row : rows) {
            excelRow++;
            String code = val(row, "项目编号*");
            String name = val(row, "项目名称*");
            if (code == null || name == null) {
               errors.add("第" + excelRow + "行：项目编号/名称不能为空");
            } else if (this.projectAssetRepository.findByCode(code).isPresent()) {
               skipped++;
            } else {
               try {
                  Long deptId = this.resolveOrg(orgByCode, val(row, "业主部门编码"), excelRow, errors);
                  Long pmId = this.resolveUser(userByName, val(row, "项目经理用户名"), excelRow, errors);
                  Long techId = this.resolveUser(userByName, val(row, "技术经理用户名"), excelRow, errors);
                  Long bizId = this.resolveUser(userByName, val(row, "业务经理用户名"), excelRow, errors);
                  List<Long> appIds = this.resolveSystemIds(systemByCode, val(row, "关联应用系统编码"), excelRow, errors);
                  LocalDate startDate = parseFlexibleDate(val(row, "开始时间"), excelRow, "开始时间", errors);
                  LocalDate endDate = parseFlexibleDate(val(row, "结束时间"), excelRow, "结束时间", errors);
                  if (startDate != null && endDate != null && endDate.isBefore(startDate)) {
                     errors.add("第" + excelRow + "行：结束时间不能早于开始时间");
                  }

                  if (!hasRowError(errors, excelRow)) {
                     OffsetDateTime now = OffsetDateTime.now();
                     ProjectAsset p = new ProjectAsset();
                     p.setCode(code);
                     p.setName(name);
                     p.setCategory(val(row, "项目类型"));
                     p.setStatus(Optional.ofNullable(val(row, "项目状态")).orElse("进行中"));
                     p.setPhase(val(row, "项目阶段"));
                     p.setBuildMethod(val(row, "建设方式"));
                     p.setStartDate(startDate);
                     p.setEndDate(endDate);
                     p.setDescription(val(row, "项目说明"));
                     p.setOwnerDeptId(deptId);
                     p.setPmUserId(pmId);
                     p.setTechManagerUserId(techId);
                     p.setBizManagerUserId(bizId);
                     p.setCreatedAt(now);
                     p.setUpdatedAt(now);
                     ProjectAsset saved = (ProjectAsset)this.projectAssetRepository.save(p);

                     for (Long sysId : appIds) {
                        ProjectAppSystem link = new ProjectAppSystem();
                        link.setProjectId(saved.getId());
                        link.setAppSystemId(sysId);
                        this.projectAppSystemRepository.save(link);
                     }

                     success++;
                  }
               } catch (Exception var28) {
                  errors.add("第" + excelRow + "行：导入失败");
               }
            }
         }

         return new ExcelImportService.ImportResult(success, skipped, errors.size(), errors);
      }
   }

   @Transactional
   public ExcelImportService.ImportResult importAppSystems(MultipartFile file) {
      List<String> headers = List.of("系统编码*", "系统名称*", "系统类型", "状态", "系统描述", "业务部门编码", "开发部门编码", "归属部门编码", "负责人用户名", "等保级别", "互联网暴露");
      List<Map<String, String>> rows = this.readSheet(file, "应用系统数据", headers);
      if (rows.isEmpty()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "没有可导入的应用系统数据行");
      } else {
         Map<String, Long> orgByCode = this.orgCodeMap();
         Map<String, Long> userByName = this.userNameMap();
         int success = 0;
         int skipped = 0;
         List<String> errors = new ArrayList<>();
         int excelRow = 1;

         for (Map<String, String> row : rows) {
            excelRow++;
            String code = val(row, "系统编码*");
            String name = val(row, "系统名称*");
            if (code == null || name == null) {
               errors.add("第" + excelRow + "行：系统编码/名称不能为空");
            } else if (this.appSystemRepository.findByCode(code).isPresent()) {
               skipped++;
            } else {
               try {
                  Long bizDeptId = this.resolveOrg(orgByCode, valAny(row, "业务部门编码", "归属部门编码"), excelRow, errors);
                  Long devDeptId = this.resolveOrg(orgByCode, val(row, "开发部门编码"), excelRow, errors);
                  Long ownerId = this.resolveUser(userByName, val(row, "负责人用户名"), excelRow, errors);
                  if (!hasRowError(errors, excelRow)) {
                     OffsetDateTime now = OffsetDateTime.now();
                     AppSystem s = new AppSystem();
                     s.setCode(code);
                     s.setName(name);
                     s.setSystemType(val(row, "系统类型"));
                     s.setStatus(Optional.ofNullable(val(row, "状态")).orElse("活跃"));
                     s.setDescription(val(row, "系统描述"));
                     s.setBizDeptId(bizDeptId);
                     s.setDevDeptId(devDeptId);
                     s.setDeptId(bizDeptId);
                     s.setOwnerUserId(ownerId);
                     s.setCertLevel(val(row, "等保级别"));
                     s.setInternetFacing(parseYesNo(val(row, "互联网暴露")));
                     s.setCreatedAt(now);
                     s.setUpdatedAt(now);
                     this.appSystemRepository.save(s);
                     success++;
                  }
               } catch (Exception var19) {
                  errors.add("第" + excelRow + "行：导入失败");
               }
            }
         }

         return new ExcelImportService.ImportResult(success, skipped, errors.size(), errors);
      }
   }

   @Transactional
   public ExcelImportService.ImportResult importAppSubsystems(MultipartFile file) {
      List<String> headers = List.of("系统模块编码*", "系统模块名称*", "所属应用系统编码*", "类型", "状态", "业务部门编码", "开发部门编码", "负责人用户名", "别名", "互联网暴露");
      List<Map<String, String>> rows = this.readSheet(file, "系统模块数据", headers);
      if (rows.isEmpty()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "没有可导入的系统模块数据行");
      } else {
         Map<String, Long> userByName = this.userNameMap();
         Map<String, Long> systemByCode = this.systemCodeMap();
         Map<String, Long> orgByCode = this.orgCodeMap();
         int success = 0;
         int skipped = 0;
         List<String> errors = new ArrayList<>();
         int excelRow = 1;

         for (Map<String, String> row : rows) {
            excelRow++;
            String code = valAny(row, "系统模块编码*", "子系统编码*");
            String name = valAny(row, "系统模块名称*", "子系统名称*");
            String parentCode = val(row, "所属应用系统编码*");
            if (code == null || name == null || parentCode == null) {
               errors.add("第" + excelRow + "行：系统模块编码/名称/所属应用系统编码不能为空");
            } else if (this.appSubsystemRepository.findByCode(code).isPresent()) {
               skipped++;
            } else {
               Long systemId = systemByCode.get(parentCode);
               if (systemId == null) {
                  errors.add("第" + excelRow + "行：所属应用系统编码不存在：" + parentCode);
               } else {
                  try {
                     Long ownerId = this.resolveUser(userByName, val(row, "负责人用户名"), excelRow, errors);
                     Long bizDeptId = this.resolveOrg(orgByCode, valAny(row, "业务部门编码", "归属部门编码"), excelRow, errors);
                     Long devDeptId = this.resolveOrg(orgByCode, val(row, "开发部门编码"), excelRow, errors);
                     if (!hasRowError(errors, excelRow)) {
                        if (bizDeptId == null && devDeptId == null) {
                           AppSystem parent = (AppSystem)this.appSystemRepository.findById(systemId).orElse(null);
                           if (parent != null) {
                              bizDeptId = parent.getBizDeptId() != null ? parent.getBizDeptId() : parent.getDeptId();
                              devDeptId = parent.getDevDeptId() != null ? parent.getDevDeptId() : parent.getDeptId();
                           }
                        }

                        OffsetDateTime now = OffsetDateTime.now();
                        AppSubsystem sub = new AppSubsystem();
                        sub.setCode(code);
                        sub.setName(name);
                        sub.setAppSystemId(systemId);
                        sub.setSubsystemType(val(row, "类型"));
                        sub.setStatus(Optional.ofNullable(val(row, "状态")).orElse("活跃"));
                        sub.setOwnerUserId(ownerId);
                        sub.setBizDeptId(bizDeptId);
                        sub.setDevDeptId(devDeptId);
                        sub.setAliasNames(val(row, "别名"));
                        sub.setInternetFacing(parseYesNo(valAny(row, "互联网暴露", "是否互联网")));
                        sub.setCreatedAt(now);
                        sub.setUpdatedAt(now);
                        this.appSubsystemRepository.save(sub);
                        success++;
                     }
                  } catch (Exception var22) {
                     errors.add("第" + excelRow + "行：导入失败");
                  }
               }
            }
         }

         return new ExcelImportService.ImportResult(success, skipped, errors.size(), errors);
      }
   }

   private Map<String, Long> orgCodeMap() {
      Map<String, Long> m = new HashMap<>();

      for (OrgUnit ou : this.orgUnitRepository.findAll()) {
         m.put(ou.getCode(), ou.getId());
      }

      return m;
   }

   private Map<String, Long> userNameMap() {
      Map<String, Long> m = new HashMap<>();

      for (SysUser u : this.sysUserRepository.findAll()) {
         m.put(u.getUsername(), u.getId());
      }

      return m;
   }

   private Map<String, Long> systemCodeMap() {
      Map<String, Long> m = new HashMap<>();

      for (AppSystem s : this.appSystemRepository.findAll()) {
         m.put(s.getCode(), s.getId());
      }

      return m;
   }

   private Long resolveOrg(Map<String, Long> map, String code, int excelRow, List<String> errors) {
      if (code == null) {
         return null;
      } else {
         Long id = map.get(code);
         if (id == null) {
            errors.add("第" + excelRow + "行：部门编码不存在：" + code);
         }

         return id;
      }
   }

   private Long resolveUser(Map<String, Long> map, String username, int excelRow, List<String> errors) {
      if (username == null) {
         return null;
      } else {
         Long id = map.get(username);
         if (id == null) {
            errors.add("第" + excelRow + "行：用户名不存在：" + username);
         }

         return id;
      }
   }

   private List<Long> resolveSystemIds(Map<String, Long> map, String raw, int excelRow, List<String> errors) {
      if (raw == null) {
         return List.of();
      } else {
         List<Long> ids = new ArrayList<>();

         for (String part : raw.split("[,，;；\\s]+")) {
            String c = part.trim();
            if (!c.isEmpty()) {
               Long id = map.get(c);
               if (id == null) {
                  errors.add("第" + excelRow + "行：关联应用系统编码不存在：" + c);
               } else {
                  ids.add(id);
               }
            }
         }

         return ids;
      }
   }

   private static LocalDate parseFlexibleDate(String raw, int excelRow, String field, List<String> errors) {
      if (raw != null && !raw.isBlank()) {
         String v = raw.trim();

         try {
            return v.matches("^\\d{4}-\\d{2}$") ? LocalDate.parse(v + "-01") : LocalDate.parse(v);
         } catch (DateTimeParseException var6) {
            errors.add("第" + excelRow + "行：" + field + "格式无效（需 YYYY-MM-DD 或 YYYY-MM）");
            return null;
         }
      } else {
         return null;
      }
   }

   private static boolean hasRowError(List<String> errors, int excelRow) {
      String prefix = "第" + excelRow + "行：";
      return errors.stream().anyMatch(e -> e.startsWith(prefix));
   }

   private static Boolean parseYesNo(String raw) {
      if (raw == null) {
         return null;
      } else {
         String v = raw.trim().toLowerCase(Locale.ROOT);
         if (v.isEmpty()) {
            return null;
         } else if (Set.of("是", "true", "1", "yes", "y").contains(v)) {
            return true;
         } else {
            return Set.of("否", "false", "0", "no", "n").contains(v) ? false : null;
         }
      }
   }

   private static String val(Map<String, String> row, String key) {
      String v = trim(row.get(key));
      if (v != null) {
         return v;
      } else {
         return key.endsWith("*") ? trim(row.get(key.substring(0, key.length() - 1))) : trim(row.get(key + "*"));
      }
   }

   private static String normalizeImportHeader(String h) {
      if (h != null && !h.isBlank()) {
         boolean starred = h.endsWith("*");
         String plain = starred ? h.substring(0, h.length() - 1) : h;
         if ("子系统编码".equals(plain)) {
            return starred ? "系统模块编码*" : "系统模块编码";
         } else if ("子系统名称".equals(plain)) {
            return starred ? "系统模块名称*" : "系统模块名称";
         } else {
            return h;
         }
      } else {
         return h;
      }
   }

   private static String valAny(Map<String, String> row, String... keys) {
      for (String key : keys) {
         String v = val(row, key);
         if (v != null) {
            return v;
         }
      }

      return null;
   }

   private static byte[] buildStyledTemplate(
      String sheetName, String title, String subtitle, String[] cols, List<String[]> samples, int[] widths, String[] tips
   ) {
      try {
         XSSFWorkbook wb = new XSSFWorkbook();

         byte[] var19;
         try {
            ExcelTheme theme = ExcelTheme.of(wb);
            XSSFSheet data = wb.createSheet(sheetName);
            int[] w = widths;
            if (widths == null) {
               w = new int[cols.length];

               for (int i = 0; i < cols.length; i++) {
                  String h = cols[i] == null ? "" : cols[i];
                  int units = 0;

                  for (int c = 0; c < h.length(); c++) {
                     units += h.charAt(c) > 127 ? 2 : 1;
                  }

                  w[i] = Math.min(14000, Math.max(3200, units * 320 + 900));
               }
            }

            theme.writeTable(data, title, subtitle, Arrays.asList(cols), samples, null, w);
            XSSFSheet tip = wb.createSheet("填写说明");
            theme.writeInstructions(tip, title, "导入模板填写说明", tips);
            var19 = toBytes(wb);
         } catch (Throwable var16) {
            try {
               wb.close();
            } catch (Throwable var15) {
               var16.addSuppressed(var15);
            }

            throw var16;
         }

         wb.close();
         return var19;
      } catch (Exception var17) {
         throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "生成" + title + "模板失败");
      }
   }

   private static Row findHeaderRow(Sheet sheet, List<String> expectedHeaders) {
      int max = Math.min(sheet.getLastRowNum(), 12);
      Row best = null;
      int bestScore = 0;

      for (int r = 0; r <= max; r++) {
         Row row = sheet.getRow(r);
         if (row != null) {
            Set<String> values = new HashSet<>();

            for (Cell cell : row) {
               String h = cellValue(cell);
               if (h != null && !h.isBlank()) {
                  values.add(normalizeImportHeader(h.trim()));
               }
            }

            int score = 0;

            for (String need : expectedHeaders) {
               String plain = need.endsWith("*") ? need.substring(0, need.length() - 1) : need;
               if (values.contains(need) || values.contains(plain) || values.contains(plain + "*")) {
                  score++;
               }
            }

            if (score > bestScore) {
               bestScore = score;
               best = row;
            }
         }
      }

      if (best != null && bestScore >= 2) {
         return best;
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "缺少表头行");
      }
   }

   private List<Map<String, String>> readSheet(MultipartFile file, String preferredSheet, List<String> expectedHeaders) {
      if (file != null && !file.isEmpty()) {
         String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
         if (!name.endsWith(".xlsx")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "仅支持 .xlsx 格式");
         } else {
            try {
               Object var32;
               try (InputStream in = file.getInputStream()) {
                  Workbook wb = WorkbookFactory.create(in);

                  try {
                     Sheet sheet = wb.getSheet(preferredSheet);
                     if (sheet == null && "系统模块数据".equals(preferredSheet)) {
                        sheet = wb.getSheet("应用子系统数据");
                     }

                     if (sheet == null) {
                        sheet = wb.getNumberOfSheets() > 0 ? wb.getSheetAt(0) : null;
                     }

                     if (sheet == null) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Excel 中没有工作表");
                     }

                     Row headerRow = findHeaderRow(sheet, expectedHeaders);
                     Map<Integer, String> colMap = new HashMap<>();

                     for (Cell cell : headerRow) {
                        String h = cellValue(cell);
                        if (h != null) {
                           colMap.put(cell.getColumnIndex(), normalizeImportHeader(h.trim()));
                        }
                     }

                     for (String need : expectedHeaders) {
                        if (need.endsWith("*") && colMap.values().stream().noneMatch(need::equals)) {
                           String plain = need.substring(0, need.length() - 1);
                           if (colMap.values().stream().noneMatch(v -> v.equals(need) || v.equals(plain) || v.equals(plain + "*"))) {
                              throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "缺少表头列：" + need);
                           }
                        }
                     }

                     Map<String, String> alias = new HashMap<>();

                     for (String h : expectedHeaders) {
                        alias.put(h, h);
                        if (h.endsWith("*")) {
                           alias.put(h.substring(0, h.length() - 1), h);
                        }
                     }

                     List<Map<String, String>> rows = new ArrayList<>();

                     for (int r = headerRow.getRowNum() + 1; r <= sheet.getLastRowNum(); r++) {
                        Row row = sheet.getRow(r);
                        if (row != null && !isEmptyRow(row)) {
                           Map<String, String> map = new LinkedHashMap<>();

                           for (Entry<Integer, String> e : colMap.entrySet()) {
                              String key = alias.getOrDefault(e.getValue(), e.getValue());
                              map.put(key, cellValue(row.getCell(e.getKey())));
                           }

                           for (String hx : expectedHeaders) {
                              map.putIfAbsent(hx, null);
                           }

                           rows.add(map);
                        }
                     }

                     var32 = rows;
                  } catch (Throwable var20) {
                     if (wb != null) {
                        try {
                           wb.close();
                        } catch (Throwable var19) {
                           var20.addSuppressed(var19);
                        }
                     }

                     throw var20;
                  }

                  if (wb != null) {
                     wb.close();
                  }
               }

               return (List<Map<String, String>>)var32;
            } catch (ResponseStatusException var22) {
               throw var22;
            } catch (Exception var23) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "无法解析 Excel：" + var23.getMessage());
            }
         }
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请上传 Excel 文件（.xlsx）");
      }
   }

   private static byte[] toBytes(Workbook wb) throws Exception {
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      wb.write(out);
      return out.toByteArray();
   }

   private static boolean isEmptyRow(Row row) {
      for (Cell cell : row) {
         String v = cellValue(cell);
         if (v != null && !v.isBlank()) {
            return false;
         }
      }

      return true;
   }

   private static String cellValue(Cell cell) {
      if (cell == null) {
         return null;
      } else {
         return switch (cell.getCellType()) {
            case STRING -> {
               String var12 = cell.getStringCellValue();
               yield var12;
            }
            case NUMERIC -> {
               if (DateUtil.isCellDateFormatted(cell)) {
                  String var9 = cell.getLocalDateTimeCellValue().toLocalDate().toString();
                  yield var9;
               } else {
                  double n = cell.getNumericCellValue();
                  if (Math.floor(n) == n) {
                     String var10 = String.valueOf((long)n);
                     yield var10;
                  } else {
                     String var11 = String.valueOf(n);
                     yield var11;
                  }
               }
            }
            case BOOLEAN -> {
               String var8 = String.valueOf(cell.getBooleanCellValue());
               yield var8;
            }
            case FORMULA -> {
               String var7;
               try {
                  var7 = cell.getStringCellValue();
               } catch (Exception var4) {
                  var7 = String.valueOf(cell.getNumericCellValue());
                  yield var7;
               }

               yield var7;
            }
            case BLANK -> {
               yield null;
            }
            default -> {
               yield null;
            }
         };
      }
   }

   private static String trim(String s) {
      if (s == null) {
         return null;
      } else {
         String t = s.trim();
         return t.isEmpty() ? null : t;
      }
   }

   @Generated
   public ExcelImportService(
      final OrgUnitRepository orgUnitRepository,
      final SysUserRepository sysUserRepository,
      final RoleRepository roleRepository,
      final RoleConfigService roleConfigService,
      final AuthService authService,
      final ProjectAssetRepository projectAssetRepository,
      final AppSystemRepository appSystemRepository,
      final AppSubsystemRepository appSubsystemRepository,
      final ProjectAppSystemRepository projectAppSystemRepository,
      final SourceTypeService sourceTypeService,
      final VulnerabilityRepository vulnerabilityRepository,
      final VulnManagementService vulnManagementService,
      final RegulatoryVulnService regulatoryVulnService,
      final RegulatoryVulnRepository regulatoryVulnRepository,
      final AssetRepoRepository assetRepoRepository
   ) {
      this.orgUnitRepository = orgUnitRepository;
      this.sysUserRepository = sysUserRepository;
      this.roleRepository = roleRepository;
      this.roleConfigService = roleConfigService;
      this.authService = authService;
      this.projectAssetRepository = projectAssetRepository;
      this.appSystemRepository = appSystemRepository;
      this.appSubsystemRepository = appSubsystemRepository;
      this.projectAppSystemRepository = projectAppSystemRepository;
      this.sourceTypeService = sourceTypeService;
      this.vulnerabilityRepository = vulnerabilityRepository;
      this.vulnManagementService = vulnManagementService;
      this.regulatoryVulnService = regulatoryVulnService;
      this.regulatoryVulnRepository = regulatoryVulnRepository;
      this.assetRepoRepository = assetRepoRepository;
   }

   public record ImportResult(int success, int skipped, int failed, List<String> errors) {
   }
}
