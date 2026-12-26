package com.vuln.platform.web;

import com.vuln.platform.domain.SysUser;
import com.vuln.platform.service.MenuPermissionService;
import com.vuln.platform.service.PostureService;
import com.vuln.platform.web.dto.PostureOverviewDto;
import jakarta.servlet.http.HttpServletRequest;
import lombok.Generated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/api/v1/posture"})
public class PostureController {
   private final PostureService postureService;
   private final MenuPermissionService menuPermissionService;
   private final CurrentUserResolver currentUserResolver;

   @GetMapping({"/overview"})
   public PostureOverviewDto overview(
      @RequestParam(defaultValue = "30d") String range, @RequestParam(required = false) Long projectId, HttpServletRequest request
   ) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "workbench.posture");
      return this.postureService.overview(op.getId(), range, projectId);
   }

   @Generated
   public PostureController(
      final PostureService postureService, final MenuPermissionService menuPermissionService, final CurrentUserResolver currentUserResolver
   ) {
      this.postureService = postureService;
      this.menuPermissionService = menuPermissionService;
      this.currentUserResolver = currentUserResolver;
   }
}
