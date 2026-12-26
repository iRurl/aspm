package com.vuln.platform.web;

import com.vuln.platform.domain.SysUser;
import com.vuln.platform.service.ExportReportService;
import com.vuln.platform.service.MenuPermissionService;
import com.vuln.platform.service.OpLogService;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import lombok.Generated;
import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.ResponseEntity.BodyBuilder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/api/v1"})
public class ExportReportController {
   private final CurrentUserResolver currentUserResolver;
   private final MenuPermissionService menuPermissionService;
   private final ExportReportService exportReportService;
   private final OpLogService opLogService;

   @GetMapping({"/reports"})
   public Page<Map<String, Object>> list(
      @RequestParam(required = false) String reportType,
      @RequestParam(required = false) String keyword,
      @RequestParam(required = false) Long createdBy,
      @RequestParam(required = false) String createdFrom,
      @RequestParam(required = false) String createdTo,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      HttpServletRequest request
   ) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "vuln.report", "vuln.list", "discovery.tasks", "vuln.regulatory");
      return this.exportReportService.list(reportType, keyword, createdBy, createdFrom, createdTo, page, size);
   }

   @GetMapping({"/reports/{id}/download"})
   public ResponseEntity<byte[]> download(@PathVariable Long id, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.requireDownload(op, this.exportReportService.reportType(id));
      byte[] bytes = this.exportReportService.readFile(id);
      String filename = this.exportReportService.downloadName(id);
      String encoded = URLEncoder.encode(filename, StandardCharsets.UTF_8).replace("+", "%20");
      return ((BodyBuilder)ResponseEntity.ok().header("Content-Disposition", new String[]{"attachment; filename*=UTF-8''" + encoded}))
         .contentType(MediaType.parseMediaType(this.exportReportService.contentType(id)))
         .body(bytes);
   }

   @PostMapping({"/reports/vuln-list"})
   public Map<String, Object> createVulnList(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "vuln.list.export", "vuln.report");
      Map<String, Object> saved = this.exportReportService.createVulnListReport(body, op);
      this.opLogService.info("VULN", "EXPORT_VULN_REPORT", "生成漏洞报告", "id=" + saved.get("id") + ", count=" + saved.get("itemCount"), op, request);
      return saved;
   }

   @PostMapping({"/reports/regulatory"})
   public Map<String, Object> createRegulatory(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "vuln.regulatory.export", "vuln.regulatory.manage", "vuln.regulatory", "vuln.report");
      Map<String, Object> saved = this.exportReportService.createRegulatoryReport(body, op);
      this.opLogService.info("VULN", "EXPORT_REGULATORY_REPORT", "生成监管报告", "id=" + saved.get("id") + ", count=" + saved.get("itemCount"), op, request);
      return saved;
   }

   @PostMapping({"/reports/scan-tasks/{taskId}"})
   public Map<String, Object> createScanTask(@PathVariable Long taskId, @RequestBody(required = false) Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.tasks.export", "discovery.tasks");
      Map<String, Object> saved = this.exportReportService.createScanTaskReport(taskId, body, op);
      this.opLogService.info("VULN", "EXPORT_SCAN_REPORT", "生成扫描报告", "taskId=" + taskId + ", id=" + saved.get("id"), op, request);
      return saved;
   }

   private void requireDownload(SysUser op, String reportType) {
      String type = reportType == null ? "" : reportType;
      switch (type) {
         case "REGULATORY":
            this.menuPermissionService.requireAny(op, "vuln.regulatory.export", "vuln.report");
            break;
         case "RISK":
            this.menuPermissionService.requireAny(op, "vuln.list", "vuln.list.export", "vuln.report");
            break;
         case "SCAN_TASK":
            this.menuPermissionService.requireAny(op, "discovery.tasks.export", "vuln.report");
            break;
         case "WORK_ORDER":
            this.menuPermissionService.requireAny(op, "vuln.workorder", "vuln.todo", "vuln.report");
            break;
         default:
            this.menuPermissionService.requireAny(op, "vuln.list.export", "vuln.report");
      }
   }

   @Generated
   public ExportReportController(
      final CurrentUserResolver currentUserResolver,
      final MenuPermissionService menuPermissionService,
      final ExportReportService exportReportService,
      final OpLogService opLogService
   ) {
      this.currentUserResolver = currentUserResolver;
      this.menuPermissionService = menuPermissionService;
      this.exportReportService = exportReportService;
      this.opLogService = opLogService;
   }
}
