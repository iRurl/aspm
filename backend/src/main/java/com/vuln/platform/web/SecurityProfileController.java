package com.vuln.platform.web;

import com.vuln.platform.domain.ScopeType;
import com.vuln.platform.domain.SysUser;
import com.vuln.platform.domain.Vulnerability;
import com.vuln.platform.service.MenuPermissionService;
import com.vuln.platform.service.SecurityProfileService;
import com.vuln.platform.web.dto.SecurityProfileOverviewDto;
import com.vuln.platform.web.dto.SecurityProfileTrendsDto;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import lombok.Generated;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/api/v1/security-profiles"})
public class SecurityProfileController {
   private final SecurityProfileService securityProfileService;
   private final MenuPermissionService menuPermissionService;
   private final CurrentUserResolver currentUserResolver;

   private SysUser requireProfileAccess(HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "profile.security", "profile.security.query");
      return op;
   }

   @GetMapping({"/{scopeType}/{scopeId}/overview"})
   public SecurityProfileOverviewDto overview(
      @PathVariable String scopeType,
      @PathVariable Long scopeId,
      @RequestParam(defaultValue = "DAY") String granularity,
      @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate to,
      HttpServletRequest request
   ) {
      this.requireProfileAccess(request);
      LocalDate end = to != null ? to : LocalDate.now();
      LocalDate start = from != null ? from : end.minusDays(30L);
      return this.securityProfileService.overview(ScopeType.valueOf(scopeType.toUpperCase()), scopeId, start, end, granularity);
   }

   @GetMapping({"/{scopeType}/{scopeId}/trends"})
   public SecurityProfileTrendsDto trends(
      @PathVariable String scopeType,
      @PathVariable Long scopeId,
      @RequestParam(defaultValue = "DAY") String granularity,
      @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate to,
      HttpServletRequest request
   ) {
      this.requireProfileAccess(request);
      LocalDate end = to != null ? to : LocalDate.now();
      LocalDate start = from != null ? from : end.minusDays(29L);
      return this.securityProfileService.trends(ScopeType.valueOf(scopeType.toUpperCase()), scopeId, granularity, start, end);
   }

   @GetMapping({"/{scopeType}/{scopeId}/pending-vulns"})
   public Page<Vulnerability> pendingVulns(
      @PathVariable String scopeType,
      @PathVariable Long scopeId,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) String keyword,
      @RequestParam(required = false) String severity,
      HttpServletRequest request
   ) {
      this.requireProfileAccess(request);
      return this.securityProfileService.pendingVulns(ScopeType.valueOf(scopeType.toUpperCase()), scopeId, page, size, keyword, severity);
   }

   @Generated
   public SecurityProfileController(
      final SecurityProfileService securityProfileService, final MenuPermissionService menuPermissionService, final CurrentUserResolver currentUserResolver
   ) {
      this.securityProfileService = securityProfileService;
      this.menuPermissionService = menuPermissionService;
      this.currentUserResolver = currentUserResolver;
   }
}
