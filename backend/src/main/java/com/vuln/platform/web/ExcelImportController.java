package com.vuln.platform.web;

import com.vuln.platform.domain.SysUser;
import com.vuln.platform.service.ExcelImportService;
import com.vuln.platform.service.MenuPermissionService;
import com.vuln.platform.service.OpLogService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Generated;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.ResponseEntity.BodyBuilder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping({"/api/v1/system"})
public class ExcelImportController {
   private final ExcelImportService excelImportService;
   private final CurrentUserResolver currentUserResolver;
   private final MenuPermissionService menuPermissionService;
   private final OpLogService opLogService;

   @GetMapping({"/org-units/import-template"})
   public ResponseEntity<byte[]> orgTemplate() {
      byte[] bytes = this.excelImportService.buildOrgTemplate();
      return ((BodyBuilder)ResponseEntity.ok().header("Content-Disposition", new String[]{"attachment; filename=\"org-import-template.xlsx\""}))
         .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
         .body(bytes);
   }

   @PostMapping(
      value = {"/org-units/import"},
      consumes = {"multipart/form-data"}
   )
   public Map<String, Object> importOrg(@RequestParam("file") MultipartFile file, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "system.org.import");
      ExcelImportService.ImportResult result = this.excelImportService.importOrgUnits(file);
      this.opLogService
         .info("ORG", "IMPORT_ORG", "导入组织架构", "success=" + result.success() + ", skipped=" + result.skipped() + ", failed=" + result.failed(), op, request);
      return toMap(result);
   }

   @GetMapping({"/users/import-template"})
   public ResponseEntity<byte[]> userTemplate() {
      byte[] bytes = this.excelImportService.buildUserTemplate();
      return ((BodyBuilder)ResponseEntity.ok().header("Content-Disposition", new String[]{"attachment; filename=\"user-import-template.xlsx\""}))
         .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
         .body(bytes);
   }

   @PostMapping(
      value = {"/users/import"},
      consumes = {"multipart/form-data"}
   )
   public Map<String, Object> importUsers(@RequestParam("file") MultipartFile file, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "system.users.import");
      ExcelImportService.ImportResult result = this.excelImportService.importUsers(file);
      this.opLogService
         .info("USER", "IMPORT_USER", "导入人员", "success=" + result.success() + ", skipped=" + result.skipped() + ", failed=" + result.failed(), op, request);
      return toMap(result);
   }

   private static Map<String, Object> toMap(ExcelImportService.ImportResult result) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("success", result.success());
      m.put("skipped", result.skipped());
      m.put("failed", result.failed());
      m.put("errors", result.errors());
      return m;
   }

   @Generated
   public ExcelImportController(
      final ExcelImportService excelImportService,
      final CurrentUserResolver currentUserResolver,
      final MenuPermissionService menuPermissionService,
      final OpLogService opLogService
   ) {
      this.excelImportService = excelImportService;
      this.currentUserResolver = currentUserResolver;
      this.menuPermissionService = menuPermissionService;
      this.opLogService = opLogService;
   }
}
