package com.vuln.platform.web;

import com.vuln.platform.domain.SysUser;
import com.vuln.platform.service.MenuPermissionService;
import com.vuln.platform.service.WorkOrderTimingService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import lombok.Generated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/api/v1/work-orders/timing"})
public class WorkOrderTimingController {
   private final WorkOrderTimingService workOrderTimingService;
   private final MenuPermissionService menuPermissionService;
   private final CurrentUserResolver currentUserResolver;

   @GetMapping
   public Map<String, Object> screen(@RequestParam(defaultValue = "30d") String range, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(user, "vuln.todo", "vuln.workorder");
      return this.workOrderTimingService.screen(user, range);
   }

   @Generated
   public WorkOrderTimingController(
      final WorkOrderTimingService workOrderTimingService, final MenuPermissionService menuPermissionService, final CurrentUserResolver currentUserResolver
   ) {
      this.workOrderTimingService = workOrderTimingService;
      this.menuPermissionService = menuPermissionService;
      this.currentUserResolver = currentUserResolver;
   }
}
