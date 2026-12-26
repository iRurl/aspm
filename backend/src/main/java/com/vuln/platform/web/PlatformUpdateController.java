package com.vuln.platform.web;

import com.vuln.platform.domain.SysUser;
import com.vuln.platform.service.MenuPermissionService;
import com.vuln.platform.service.OpLogService;
import com.vuln.platform.service.PlatformUpdateService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import lombok.Generated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping({"/api/v1/system/updates"})
public class PlatformUpdateController {
   private final PlatformUpdateService platformUpdateService;
   private final MenuPermissionService menuPermissionService;
   private final CurrentUserResolver currentUserResolver;
   private final OpLogService opLogService;

   @GetMapping
   public Map<String, Object> overview(HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "system.update");
      return this.platformUpdateService.overview();
   }

   @PostMapping(
      consumes = {"multipart/form-data"}
   )
   public Map<String, Object> upload(@RequestParam("file") MultipartFile file, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "system.update.upload");
      Map<String, Object> saved = this.platformUpdateService.upload(file, op);
      this.opLogService
         .info(
            "SYSTEM",
            "UPDATE_UPLOAD",
            "上传平台更新包",
            "id=" + saved.get("id") + ", file=" + saved.get("originalFilename") + ", to=" + saved.get("toVersion") + ", sha256=" + saved.get("sha256"),
            op,
            request
         );
      return saved;
   }

   @PostMapping({"/{id}/apply"})
   public Map<String, Object> apply(@PathVariable Long id, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "system.update.apply");
      Map<String, Object> result = this.platformUpdateService.apply(id, op);
      this.opLogService
         .warn("SYSTEM", "UPDATE_APPLY", "应用平台更新包", "id=" + id + ", to=" + result.get("toVersion") + ", launched=" + result.get("launched"), op, request);
      return result;
   }

   @Generated
   public PlatformUpdateController(
      final PlatformUpdateService platformUpdateService,
      final MenuPermissionService menuPermissionService,
      final CurrentUserResolver currentUserResolver,
      final OpLogService opLogService
   ) {
      this.platformUpdateService = platformUpdateService;
      this.menuPermissionService = menuPermissionService;
      this.currentUserResolver = currentUserResolver;
      this.opLogService = opLogService;
   }
}
