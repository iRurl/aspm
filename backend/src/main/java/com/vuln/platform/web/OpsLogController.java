package com.vuln.platform.web;

import com.vuln.platform.ops.OpsCategories;
import com.vuln.platform.ops.OpsFileLogger;
import com.vuln.platform.service.MenuPermissionService;
import jakarta.servlet.http.HttpServletRequest;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.springframework.http.ContentDisposition;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.ResponseEntity.BodyBuilder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/api/v1/system/ops-logs"})
public class OpsLogController {
   private final OpsFileLogger opsFileLogger;
   private final CurrentUserResolver currentUserResolver;
   private final MenuPermissionService menuPermissionService;

   @GetMapping
   public List<Map<String, Object>> list(HttpServletRequest request) {
      this.permit(request);
      return this.opsFileLogger.list();
   }

   @GetMapping({"/file"})
   public ResponseEntity<byte[]> file(@RequestParam String category, @RequestParam String month, @RequestParam String name, HttpServletRequest request) throws Exception {
      this.permit(request);
      Path file = this.opsFileLogger.resolve(category, month, name);
      String filename = OpsCategories.label(category) + "-" + name;
      return ((BodyBuilder)ResponseEntity.ok().contentType(MediaType.TEXT_PLAIN).header("Content-Disposition", new String[]{attachment(filename)}))
         .body(Files.readAllBytes(file));
   }

   @GetMapping({"/pack"})
   public ResponseEntity<byte[]> pack(@RequestParam(required = false) String category, HttpServletRequest request) throws Exception {
      this.permit(request);
      ByteArrayOutputStream buffer = new ByteArrayOutputStream();
      this.opsFileLogger.zip(buffer, category);
      String filename = category != null && !category.isBlank() ? OpsCategories.label(category) + "-日志.zip" : "运维日志.zip";
      return ((BodyBuilder)ResponseEntity.ok()
            .contentType(MediaType.parseMediaType("application/zip"))
            .header("Content-Disposition", new String[]{attachment(filename)}))
         .body(buffer.toByteArray());
   }

   private void permit(HttpServletRequest request) {
      this.menuPermissionService.requireAny(this.currentUserResolver.resolve(request), "system.logs", "system.logs.query", "system.logs.download");
   }

   private static String attachment(String filename) {
      return ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build().toString();
   }

   @Generated
   public OpsLogController(final OpsFileLogger opsFileLogger, final CurrentUserResolver currentUserResolver, final MenuPermissionService menuPermissionService) {
      this.opsFileLogger = opsFileLogger;
      this.currentUserResolver = currentUserResolver;
      this.menuPermissionService = menuPermissionService;
   }
}
