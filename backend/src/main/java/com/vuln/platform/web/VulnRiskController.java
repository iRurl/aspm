package com.vuln.platform.web;

import com.vuln.platform.domain.SysUser;
import com.vuln.platform.service.VulnRiskService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import lombok.Generated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/api/v1/vuln-risk"})
public class VulnRiskController {
   private final VulnRiskService vulnRiskService;
   private final CurrentUserResolver currentUserResolver;

   @PostMapping({"/query"})
   public Map<String, Object> query(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      return this.vulnRiskService.query(body, user);
   }

   @PostMapping({"/export"})
   public Map<String, Object> export(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      return this.vulnRiskService.export(body, user);
   }

   @Generated
   public VulnRiskController(final VulnRiskService vulnRiskService, final CurrentUserResolver currentUserResolver) {
      this.vulnRiskService = vulnRiskService;
      this.currentUserResolver = currentUserResolver;
   }
}
