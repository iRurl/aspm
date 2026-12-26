package com.vuln.platform.web;

import com.vuln.platform.domain.SysUser;
import com.vuln.platform.service.OpLogService;
import com.vuln.platform.service.RemediationReportService;
import com.vuln.platform.web.dto.RemReportLaunchRequest;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import lombok.Generated;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/api/v1"})
public class RemediationReportController {
   private final RemediationReportService remediationReportService;
   private final CurrentUserResolver currentUserResolver;
   private final OpLogService opLogService;

   @PostMapping({"/vulnerabilities/remediation-reports/preview"})
   public Map<String, Object> preview(@RequestBody RemReportLaunchRequest body, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      return this.remediationReportService.preview(body, user);
   }

   @PostMapping({"/vulnerabilities/remediation-reports"})
   public Map<String, Object> launch(@RequestBody RemReportLaunchRequest body, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      Map<String, Object> result = this.remediationReportService.launch(body, user);
      this.opLogService
         .info(
            "VULN",
            "LAUNCH_BATCH_WO",
            "批量发起处置工单",
            "ticketNo=" + result.get("ticketNo") + ", success=" + result.get("successCount") + ", skipped=" + result.get("skippedCount"),
            user,
            request
         );
      return result;
   }

   @GetMapping({"/vulnerabilities/remediation-reports/{id}"})
   public Map<String, Object> detail(@PathVariable Long id, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      return this.remediationReportService.detail(id, user);
   }

   @GetMapping({"/vulnerabilities/remediation-reports"})
   public Page<Map<String, Object>> list(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) Long appSubsystemId,
      HttpServletRequest request
   ) {
      SysUser user = this.currentUserResolver.resolve(request);
      return this.remediationReportService.list(appSubsystemId, page, size, user);
   }

   @Generated
   public RemediationReportController(
      final RemediationReportService remediationReportService, final CurrentUserResolver currentUserResolver, final OpLogService opLogService
   ) {
      this.remediationReportService = remediationReportService;
      this.currentUserResolver = currentUserResolver;
      this.opLogService = opLogService;
   }
}
