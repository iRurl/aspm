package com.vuln.platform.web;

import com.vuln.platform.domain.SysUser;
import com.vuln.platform.service.MenuPermissionService;
import com.vuln.platform.service.OpLogService;
import com.vuln.platform.service.VulnFieldDefService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class VulnFieldDefController {
   private final VulnFieldDefService vulnFieldDefService;
   private final MenuPermissionService menuPermissionService;
   private final CurrentUserResolver currentUserResolver;
   private final OpLogService opLogService;

   @GetMapping({"/api/v1/vuln-fields"})
   public List<Map<String, Object>> listForForm(@RequestParam(required = false) String sourceType, HttpServletRequest request) {
      this.currentUserResolver.resolve(request);
      return this.vulnFieldDefService.listForForm(sourceType);
   }

   @GetMapping({"/api/v1/system/vuln-fields"})
   public Map<String, Object> listAll(HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "system.field-catalog");
      Map<String, Object> body = new LinkedHashMap<>();
      body.put("coreFields", VulnFieldDefService.coreFieldViews());
      body.put("fields", this.vulnFieldDefService.listAll());
      return body;
   }

   @PostMapping({"/api/v1/system/vuln-fields"})
   public Map<String, Object> create(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "system.field-catalog.edit");
      Map<String, Object> saved = this.vulnFieldDefService.create(body);
      this.opLogService.info("SYSTEM", "VULN_FIELD_CREATE", "新增漏洞字段", "key=" + saved.get("fieldKey"), op, request);
      return saved;
   }

   @PutMapping({"/api/v1/system/vuln-fields/{id}"})
   public Map<String, Object> update(@PathVariable Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "system.field-catalog.edit");
      Map<String, Object> saved = this.vulnFieldDefService.update(id, body);
      this.opLogService.info("SYSTEM", "VULN_FIELD_UPDATE", "更新漏洞字段", "id=" + id + ", key=" + saved.get("fieldKey"), op, request);
      return saved;
   }

   @DeleteMapping({"/api/v1/system/vuln-fields/{id}"})
   public Map<String, Object> delete(@PathVariable Long id, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "system.field-catalog.edit");
      this.vulnFieldDefService.delete(id);
      this.opLogService.info("SYSTEM", "VULN_FIELD_DELETE", "删除漏洞字段", "id=" + id, op, request);
      return Map.of("ok", true);
   }

   @Generated
   public VulnFieldDefController(
      final VulnFieldDefService vulnFieldDefService,
      final MenuPermissionService menuPermissionService,
      final CurrentUserResolver currentUserResolver,
      final OpLogService opLogService
   ) {
      this.vulnFieldDefService = vulnFieldDefService;
      this.menuPermissionService = menuPermissionService;
      this.currentUserResolver = currentUserResolver;
      this.opLogService = opLogService;
   }
}
