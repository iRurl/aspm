package com.vuln.platform.web;

import com.vuln.platform.domain.SysUser;
import com.vuln.platform.service.CleansingProfileService;
import com.vuln.platform.service.MenuPermissionService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/api/v1/cleansing-profiles"})
public class CleansingProfileController {
   private final CleansingProfileService cleansingProfileService;
   private final MenuPermissionService menuPermissionService;
   private final CurrentUserResolver currentUserResolver;

   @GetMapping
   public List<Map<String, Object>> list(HttpServletRequest request) {
      this.currentUserResolver.resolve(request);
      return this.cleansingProfileService.listViews();
   }

   @GetMapping({"/meta"})
   public Map<String, Object> meta(HttpServletRequest request) {
      this.currentUserResolver.resolve(request);
      return this.cleansingProfileService.meta();
   }

   @GetMapping({"/{id}"})
   public Map<String, Object> get(@PathVariable Long id, HttpServletRequest request) {
      this.currentUserResolver.resolve(request);
      return this.cleansingProfileService.getView(id);
   }

   @PostMapping
   public Map<String, Object> create(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.cleansing.edit");
      return this.cleansingProfileService.create(body);
   }

   @PutMapping({"/{id}"})
   public Map<String, Object> update(@PathVariable Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.cleansing.edit");
      return this.cleansingProfileService.update(id, body);
   }

   @DeleteMapping({"/{id}"})
   public Map<String, Object> delete(@PathVariable Long id, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.cleansing.edit");
      this.cleansingProfileService.delete(id);
      return Map.of("ok", true);
   }

   @PutMapping({"/{id}/rules"})
   public List<Map<String, Object>> replaceRules(@PathVariable Long id, @RequestBody List<Map<String, Object>> rules, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.cleansing.edit");
      return this.cleansingProfileService.replaceRules(id, rules);
   }

   @Generated
   public CleansingProfileController(
      final CleansingProfileService cleansingProfileService, final MenuPermissionService menuPermissionService, final CurrentUserResolver currentUserResolver
   ) {
      this.cleansingProfileService = cleansingProfileService;
      this.menuPermissionService = menuPermissionService;
      this.currentUserResolver = currentUserResolver;
   }
}
