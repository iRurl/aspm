package com.vuln.platform.service;

import com.vuln.platform.domain.AppSubsystem;
import com.vuln.platform.domain.AppSystem;
import com.vuln.platform.domain.OrgUnit;
import com.vuln.platform.domain.ProjectAsset;
import com.vuln.platform.domain.SourceType;
import com.vuln.platform.domain.SysUser;
import com.vuln.platform.domain.Vulnerability;
import com.vuln.platform.domain.WorkOrder;
import com.vuln.platform.domain.WorkOrderItem;
import com.vuln.platform.domain.Workflow;
import com.vuln.platform.excel.ExcelTheme;
import com.vuln.platform.repository.AppSubsystemRepository;
import com.vuln.platform.repository.AppSystemRepository;
import com.vuln.platform.repository.OrgUnitRepository;
import com.vuln.platform.repository.ProjectAssetRepository;
import com.vuln.platform.repository.SourceTypeRepository;
import com.vuln.platform.repository.SysUserRepository;
import com.vuln.platform.repository.VulnerabilityRepository;
import com.vuln.platform.repository.WorkOrderItemRepository;
import com.vuln.platform.repository.WorkOrderRepository;
import com.vuln.platform.repository.WorkflowRepository;
import com.vuln.platform.util.UserLabels;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.Generated;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class WorkOrderChecklistService {
   private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
   private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
   private static final DateTimeFormatter FILE_TS = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
   private final WorkOrderRepository workOrderRepository;
   private final WorkOrderItemRepository workOrderItemRepository;
   private final VulnerabilityRepository vulnerabilityRepository;
   private final AppSystemRepository appSystemRepository;
   private final AppSubsystemRepository appSubsystemRepository;
   private final ProjectAssetRepository projectAssetRepository;
   private final OrgUnitRepository orgUnitRepository;
   private final SourceTypeRepository sourceTypeRepository;
   private final SysUserRepository sysUserRepository;
   private final WorkflowRepository workflowRepository;
   private final ExportReportService exportReportService;
   @Value("${vuln.storage.dir:./data}")
   private String storageDir;

   @Transactional
   public void generateAndStore(WorkOrder wo, List<Vulnerability> vulns, SysUser actor) {
      if (wo != null && wo.getId() != null) {
         if (wo.getChecklistFileName() != null && !wo.getChecklistFileName().isBlank()) {
            Path existing = this.checklistDir().resolve(wo.getChecklistFileName()).normalize();
            if (Files.isRegularFile(existing)) {
               this.exportReportService.registerWorkOrderIfAbsent(wo, vulns == null ? 0 : vulns.size(), actor);
               return;
            }
         }

         try {
            OffsetDateTime generatedAt = OffsetDateTime.now();
            wo.setChecklistGeneratedAt(generatedAt);
            byte[] bytes = this.buildXlsx(wo, vulns == null ? List.of() : vulns, actor, true);
            String stored = "wo-" + wo.getId() + "-checklist.xlsx";
            Path dir = this.checklistDir();
            Files.createDirectories(dir);
            Path target = dir.resolve(stored).normalize();
            if (!target.startsWith(dir.normalize())) {
               throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "清单路径非法");
            } else {
               Files.write(target, bytes);
               wo.setChecklistFileName(stored);
               this.workOrderRepository.save(wo);
               this.exportReportService.registerWorkOrderIfAbsent(wo, vulns == null ? 0 : vulns.size(), actor);
            }
         } catch (ResponseStatusException var9) {
            throw var9;
         } catch (Exception var10) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "生成漏洞整改清单失败：" + var10.getMessage());
         }
      }
   }

   @Transactional
   public byte[] readStored(WorkOrder wo, SysUser viewer) {
      if (wo.getChecklistFileName() != null && !wo.getChecklistFileName().isBlank()) {
         Path path = this.checklistDir().resolve(wo.getChecklistFileName()).normalize();
         if (path.startsWith(this.checklistDir().normalize()) && Files.isRegularFile(path)) {
            try {
               byte[] bytes = Files.readAllBytes(path);
               this.exportReportService.registerWorkOrderIfAbsent(wo, 0, viewer);
               return bytes;
            } catch (IOException var6) {
               throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "读取漏洞整改清单失败");
            }
         }
      }

      List<Vulnerability> vulns = this.loadVulns(wo);
      this.generateAndStore(wo, vulns, viewer);
      Path path = this.checklistDir().resolve(wo.getChecklistFileName()).normalize();

      try {
         return Files.readAllBytes(path);
      } catch (IOException var7) {
         throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "读取漏洞整改清单失败");
      }
   }

   public String downloadFilename(WorkOrder wo) {
      String no = wo.getTicketNo() == null ? String.valueOf(wo.getId()) : wo.getTicketNo();
      OffsetDateTime at = wo.getChecklistGeneratedAt() != null ? wo.getChecklistGeneratedAt() : OffsetDateTime.now();
      return "漏洞整改清单-" + no + "-" + FILE_TS.format(at.atZoneSameInstant(ZONE)) + ".xlsx";
   }

   private Path checklistDir() {
      return Path.of(this.storageDir).toAbsolutePath().normalize().resolve("work-order-checklists");
   }

   private List<Vulnerability> loadVulns(WorkOrder wo) {
      List<WorkOrderItem> items = this.workOrderItemRepository.findByWorkOrderIdAndActiveTrueOrderByIdAsc(wo.getId());
      if (items.isEmpty()) {
         items = this.workOrderItemRepository.findByWorkOrderIdOrderByIdAsc(wo.getId());
      }

      List<Vulnerability> out = new ArrayList<>();
      if (items.isEmpty()) {
         this.vulnerabilityRepository.findById(wo.getVulnerabilityId()).ifPresent(out::add);
         return out;
      } else {
         for (WorkOrderItem item : items) {
            this.vulnerabilityRepository.findById(item.getVulnerabilityId()).ifPresent(out::add);
         }

         return out;
      }
   }

   private byte[] buildXlsx(WorkOrder wo, List<Vulnerability> vulns, SysUser actor, boolean atLaunch) throws Exception {
      XSSFWorkbook wb = new XSSFWorkbook();

      byte[] var8;
      try {
         ExcelTheme theme = ExcelTheme.of(wb);
         this.writeCover(theme, wo, vulns, actor, atLaunch);
         this.writeDetail(theme, vulns);
         ByteArrayOutputStream bos = new ByteArrayOutputStream();
         wb.write(bos);
         var8 = bos.toByteArray();
      } catch (Throwable var10) {
         try {
            wb.close();
         } catch (Throwable var9) {
            var10.addSuppressed(var9);
         }

         throw var10;
      }

      wb.close();
      return var8;
   }

   private void writeCover(ExcelTheme theme, WorkOrder wo, List<Vulnerability> vulns, SysUser actor, boolean atLaunch) {
      Map<String, Long> sevCount = vulns.stream()
         .collect(
            Collectors.groupingBy(
               v -> v.getSeverityLevel() == null ? "UNKNOWN" : v.getSeverityLevel().toUpperCase(Locale.ROOT), LinkedHashMap::new, Collectors.counting()
            )
         );
      String sevSummary = sevCount.entrySet().stream().map(e -> severityLabel(e.getKey()) + " " + e.getValue() + " 条").collect(Collectors.joining("；"));
      String workflowName = wo.getWorkflowId() == null ? "—" : this.workflowRepository.findById(wo.getWorkflowId()).map(Workflow::getName).orElse("—");
      String assignee = this.displayUser(wo.getAssigneeId());
      String creator = this.displayUser(wo.getCreatedBy());
      String generatedBy = UserLabels.format(actor);
      String appHint = this.firstAppHint(vulns);
      OffsetDateTime generatedAt = wo.getChecklistGeneratedAt() != null
         ? wo.getChecklistGeneratedAt()
         : (wo.getCreatedAt() != null ? wo.getCreatedAt() : OffsetDateTime.now());
      XSSFSheet sheet = theme.workbook().createSheet("封面");
      theme.writeCover(
         sheet,
         "漏洞整改清单",
         atLaunch ? "工单发起时固化，不随后续状态变更" : "补生成快照，不随后续状态变更",
         List.of(
            new ExcelTheme.Kv("清单标题", wo.getTitle()),
            new ExcelTheme.Kv("工单号", wo.getTicketNo()),
            new ExcelTheme.Kv("发起时阶段", nullToDash(wo.getCurrentStageCode())),
            new ExcelTheme.Kv("发起时处置状态", dispositionLabel(wo.getDispositionStatus())),
            new ExcelTheme.Kv("流程", workflowName),
            new ExcelTheme.Kv("当前处理人", assignee),
            new ExcelTheme.Kv("发起人", creator),
            new ExcelTheme.Kv("关联资产", appHint),
            new ExcelTheme.Kv("工单创建时间", formatDt(wo.getCreatedAt())),
            new ExcelTheme.Kv("清单生成时间", formatDt(generatedAt)),
            new ExcelTheme.Kv(atLaunch ? "生成人" : "补生成操作人", generatedBy == null ? "—" : generatedBy)
         ),
         List.of(new ExcelTheme.Metric("漏洞总数", String.valueOf(vulns.size())), new ExcelTheme.Metric("级别分布", sevSummary.isBlank() ? "—" : sevSummary)),
         "内部资料 · 仅供工作使用"
      );
   }

   private void writeDetail(ExcelTheme theme, List<Vulnerability> vulns) {
      List<String> headers = List.of(
         "序号",
         "漏洞ID",
         "标题",
         "严重级别",
         "处置状态",
         "CVSS",
         "CWE",
         "CVE",
         "第三方编号",
         "漏洞类型",
         "来源类型",
         "位置",
         "部门",
         "项目",
         "应用系统",
         "系统模块",
         "受影响组件",
         "描述",
         "影响",
         "修复建议",
         "证据",
         "参考链接",
         "发现时间",
         "更新时间"
      );
      Map<Long, String> systems = this.appSystemRepository.findAll().stream().collect(Collectors.toMap(AppSystem::getId, AppSystem::getName, (a, b) -> a));
      Map<Long, String> subsystems = this.appSubsystemRepository
         .findAll()
         .stream()
         .collect(Collectors.toMap(AppSubsystem::getId, AppSubsystem::getName, (a, b) -> a));
      Map<Long, String> projects = this.projectAssetRepository
         .findAll()
         .stream()
         .collect(Collectors.toMap(ProjectAsset::getId, ProjectAsset::getName, (a, b) -> a));
      Map<Long, String> orgs = this.orgUnitRepository.findAll().stream().collect(Collectors.toMap(OrgUnit::getId, OrgUnit::getName, (a, b) -> a));
      Map<Long, String> sources = this.sourceTypeRepository.findAll().stream().collect(Collectors.toMap(SourceType::getId, SourceType::getName, (a, b) -> a));
      List<String[]> rows = new ArrayList<>();
      int seq = 1;

      for (Vulnerability v : vulns) {
         rows.add(
            new String[]{
               String.valueOf(seq++),
               String.valueOf(v.getId()),
               nullToEmpty(v.getTitle()),
               severityLabel(v.getSeverityLevel()),
               dispositionLabel(v.getDispositionStatus()),
               v.getCvssScore() == null ? "" : v.getCvssScore().toPlainString(),
               nullToEmpty(v.getCweId()),
               nullToEmpty(v.getCveId()),
               nullToEmpty(v.getVendorVulnId()),
               nullToEmpty(v.getVulnType()),
               v.getSourceTypeId() == null ? "" : sources.getOrDefault(v.getSourceTypeId(), String.valueOf(v.getSourceTypeId())),
               nullToEmpty(v.getLocation()),
               resolveOrg(v, orgs),
               v.getProjectAssetId() == null ? "" : projects.getOrDefault(v.getProjectAssetId(), ""),
               v.getAppSystemId() == null ? "" : systems.getOrDefault(v.getAppSystemId(), ""),
               v.getAppSubsystemId() == null ? "" : subsystems.getOrDefault(v.getAppSubsystemId(), ""),
               nullToEmpty(v.getAffectedComponent()),
               nullToEmpty(v.getDescription()),
               nullToEmpty(v.getImpact()),
               nullToEmpty(v.getRemediation()),
               nullToEmpty(v.getEvidence()),
               nullToEmpty(v.getReferencesText()),
               formatDt(v.getDiscoveredAt() != null ? v.getDiscoveredAt() : v.getCreatedAt()),
               formatDt(v.getUpdatedAt())
            }
         );
      }

      int[] widths = new int[]{
         1800, 2800, 8000, 2800, 2800, 2000, 2400, 3200, 3600, 3200, 2800, 5000, 3600, 4000, 4000, 4000, 4000, 10000, 8000, 10000, 8000, 8000, 4200, 4200
      };
      String[] total = new String[headers.size()];
      total[0] = "合计";
      total[1] = String.valueOf(vulns.size());
      XSSFSheet sheet = theme.workbook().createSheet("漏洞详情");
      theme.writeTable(sheet, "漏洞详情", "发起时固化 · 共 " + vulns.size() + " 条", headers, rows, total, widths);
   }

   private String firstAppHint(List<Vulnerability> vulns) {
      if (vulns.isEmpty()) {
         return "-";
      } else {
         Vulnerability v = vulns.get(0);
         String sys = v.getAppSystemId() == null ? null : this.appSystemRepository.findById(v.getAppSystemId()).map(AppSystem::getName).orElse(null);
         String sub = v.getAppSubsystemId() == null
            ? null
            : this.appSubsystemRepository.findById(v.getAppSubsystemId()).map(AppSubsystem::getName).orElse(null);
         if (sys != null && sub != null) {
            return sys + " / " + sub;
         } else if (sys != null) {
            return sys;
         } else {
            return sub != null
               ? sub
               : resolveOrg(v, this.orgUnitRepository.findAll().stream().collect(Collectors.toMap(OrgUnit::getId, OrgUnit::getName, (a, b) -> a)));
         }
      }
   }

   private static String resolveOrg(Vulnerability v, Map<Long, String> orgs) {
      if (v.getOrgUnitName() != null && !v.getOrgUnitName().isBlank()) {
         return v.getOrgUnitName();
      } else {
         return v.getOrgUnitId() != null ? orgs.getOrDefault(v.getOrgUnitId(), String.valueOf(v.getOrgUnitId())) : "";
      }
   }

   private String displayUser(Long userId) {
      return userId == null ? "-" : this.sysUserRepository.findById(userId).map(UserLabels::format).orElse("#" + userId);
   }

   private static String severityLabel(String code) {
      if (code == null) {
         return "-";
      } else {
         String var1 = code.toUpperCase(Locale.ROOT);

         return switch (var1) {
            case "CRITICAL" -> "超危";
            case "HIGH" -> "高危";
            case "MEDIUM" -> "中危";
            case "LOW" -> "低危";
            case "INFO" -> "信息";
            default -> code;
         };
      }
   }

   private static String dispositionLabel(String code) {
      if (code == null) {
         return "-";
      } else {
         String var1 = code.toUpperCase(Locale.ROOT);

         return switch (var1) {
            case "PENDING" -> "未处置";
            case "IN_PROGRESS" -> "处置中";
            case "FIXED" -> "已修复";
            case "CLOSED" -> "已关闭";
            case "FALSE_POSITIVE" -> "误报";
            case "ACCEPTED" -> "风险接受";
            default -> code;
         };
      }
   }

   private static String formatDt(OffsetDateTime t) {
      return t == null ? "" : DT.format(t.atZoneSameInstant(ZONE));
   }

   private static String nullToEmpty(String s) {
      return s == null ? "" : s;
   }

   private static String nullToDash(String s) {
      return s != null && !s.isBlank() ? s : "-";
   }

   @Generated
   public WorkOrderChecklistService(
      final WorkOrderRepository workOrderRepository,
      final WorkOrderItemRepository workOrderItemRepository,
      final VulnerabilityRepository vulnerabilityRepository,
      final AppSystemRepository appSystemRepository,
      final AppSubsystemRepository appSubsystemRepository,
      final ProjectAssetRepository projectAssetRepository,
      final OrgUnitRepository orgUnitRepository,
      final SourceTypeRepository sourceTypeRepository,
      final SysUserRepository sysUserRepository,
      final WorkflowRepository workflowRepository,
      final ExportReportService exportReportService
   ) {
      this.workOrderRepository = workOrderRepository;
      this.workOrderItemRepository = workOrderItemRepository;
      this.vulnerabilityRepository = vulnerabilityRepository;
      this.appSystemRepository = appSystemRepository;
      this.appSubsystemRepository = appSubsystemRepository;
      this.projectAssetRepository = projectAssetRepository;
      this.orgUnitRepository = orgUnitRepository;
      this.sourceTypeRepository = sourceTypeRepository;
      this.sysUserRepository = sysUserRepository;
      this.workflowRepository = workflowRepository;
      this.exportReportService = exportReportService;
   }
}
