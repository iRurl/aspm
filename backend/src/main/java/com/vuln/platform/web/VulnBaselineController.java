package com.vuln.platform.web;

import com.vuln.platform.domain.ScopeType;
import com.vuln.platform.domain.SysUser;
import com.vuln.platform.domain.VulnBaselineItem;
import com.vuln.platform.domain.Vulnerability;
import com.vuln.platform.repository.VulnerabilityRepository;
import com.vuln.platform.service.MenuPermissionService;
import com.vuln.platform.service.VulnBaselineService;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping({"/api/v1/vuln-baselines"})
public class VulnBaselineController {
   private final VulnBaselineService baselineService;
   private final VulnerabilityRepository vulnerabilityRepository;
   private final CurrentUserResolver currentUserResolver;
   private final MenuPermissionService menuPermissionService;

   @GetMapping
   public Page<Map<String, Object>> list(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String scopeType,
      @RequestParam(required = false) Long scopeId,
      @RequestParam(required = false) String keyword
   ) {
      ScopeType st = this.parseScope(scopeType);
      return this.baselineService
         .search(status, st, scopeId, keyword, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100)))
         .map(this.baselineService::toView);
   }

   @PostMapping
   public Map<String, Object> create(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(user, "discovery.tasks.baseline", "vuln.list.baseline", "vuln.detail.baseline", "vuln.baseline.manage");
      String name = this.str(body.get("name"));
      ScopeType scopeType = this.parseScope(this.str(body.get("scopeType")));
      if (scopeType == null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "scopeType required");
      } else {
         Long scopeId = this.longVal(body.get("scopeId"));
         String description = this.str(body.get("description"));
         Long sourceScanTaskId = this.longVal(body.get("sourceScanTaskId"));
         return this.baselineService.toView(this.baselineService.create(name, scopeType, scopeId, description, sourceScanTaskId, user));
      }
   }

   @GetMapping({"/{id}"})
   public Map<String, Object> detail(@PathVariable Long id) {
      return this.baselineService.toView(this.baselineService.get(id));
   }

   @PatchMapping({"/{id}"})
   public Map<String, Object> update(@PathVariable Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      ScopeType st = body.containsKey("scopeType") ? this.parseScope(this.str(body.get("scopeType"))) : null;
      Long scopeId = body.containsKey("scopeId") ? this.longVal(body.get("scopeId")) : null;
      String status = body.containsKey("status") ? this.str(body.get("status")) : null;
      return this.baselineService
         .toView(this.baselineService.update(id, this.str(body.get("name")), this.str(body.get("description")), st, scopeId, status, user));
   }

   @DeleteMapping({"/{id}"})
   public Map<String, Object> delete(@PathVariable Long id) {
      this.baselineService.delete(id);
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("ok", true);
      return m;
   }

   @GetMapping({"/{id}/items"})
   public Page<Map<String, Object>> items(@PathVariable Long id, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
      return this.baselineService.listItems(id, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200))).map(item -> {
         Vulnerability v = (Vulnerability)this.vulnerabilityRepository.findById(item.getVulnerabilityId()).orElse(null);
         return this.baselineService.toItemView(item, v);
      });
   }

   @PostMapping({"/{id}/items"})
   public Map<String, Object> addItem(@PathVariable Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(user, "discovery.tasks.baseline", "vuln.list.baseline", "vuln.detail.baseline", "vuln.baseline.manage");
      Long vulnId = this.longVal(body.get("vulnerabilityId"));
      if (vulnId == null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "vulnerabilityId required");
      } else {
         LocalDate planFixAt = this.parseDate(body.get("planFixAt"));
         String planNote = this.str(body.get("planNote"));
         VulnBaselineItem item = this.baselineService.addItem(id, vulnId, planFixAt, planNote, user);
         Vulnerability v = (Vulnerability)this.vulnerabilityRepository.findById(vulnId).orElse(null);
         return this.baselineService.toItemView(item, v);
      }
   }

   @PostMapping({"/{id}/items/batch"})
   public Map<String, Object> addItemsBatch(@PathVariable Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(user, "discovery.tasks.baseline", "vuln.list.baseline", "vuln.detail.baseline", "vuln.baseline.manage");
      List<Object> rawIds = (List<Object>)(body.get("vulnerabilityIds") instanceof List<?> l ? l : List.of());
      List<Long> ids = rawIds.stream().map(this::longVal).filter(x -> x != null).toList();
      LocalDate planFixAt = this.parseDate(body.get("planFixAt"));
      String planNote = this.str(body.get("planNote"));
      return this.baselineService.addItemsBatch(id, ids, planFixAt, planNote, user);
   }

   @PatchMapping({"/{id}/items/{vulnId}"})
   public Map<String, Object> updateItem(@PathVariable Long id, @PathVariable Long vulnId, @RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      LocalDate planFixAt = body.containsKey("planFixAt") ? this.parseDate(body.get("planFixAt")) : null;
      String planNote = body.containsKey("planNote") ? this.str(body.get("planNote")) : null;
      VulnBaselineItem item = this.baselineService.updateItem(id, vulnId, planFixAt, planNote, user);
      Vulnerability v = (Vulnerability)this.vulnerabilityRepository.findById(vulnId).orElse(null);
      return this.baselineService.toItemView(item, v);
   }

   @DeleteMapping({"/{id}/items/{vulnId}"})
   public Map<String, Object> removeItem(@PathVariable Long id, @PathVariable Long vulnId, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      this.baselineService.removeItem(id, vulnId, user);
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("ok", true);
      return m;
   }

   private ScopeType parseScope(String raw) {
      if (raw != null && !raw.isBlank()) {
         try {
            return ScopeType.valueOf(raw.trim().toUpperCase());
         } catch (IllegalArgumentException var3) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid scopeType");
         }
      } else {
         return null;
      }
   }

   private String str(Object o) {
      return o == null ? null : String.valueOf(o);
   }

   private Long longVal(Object o) {
      if (o == null) {
         return null;
      } else if (o instanceof Number n) {
         return n.longValue();
      } else {
         String s = String.valueOf(o).trim();
         if (s.isEmpty()) {
            return null;
         } else {
            try {
               return Long.parseLong(s);
            } catch (NumberFormatException var4) {
               return null;
            }
         }
      }
   }

   private LocalDate parseDate(Object o) {
      if (o == null) {
         return null;
      } else {
         String s = String.valueOf(o).trim();
         if (s.isEmpty()) {
            return null;
         } else {
            try {
               return LocalDate.parse(s.length() > 10 ? s.substring(0, 10) : s);
            } catch (Exception var4) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "planFixAt invalid");
            }
         }
      }
   }

   @Generated
   public VulnBaselineController(
      final VulnBaselineService baselineService,
      final VulnerabilityRepository vulnerabilityRepository,
      final CurrentUserResolver currentUserResolver,
      final MenuPermissionService menuPermissionService
   ) {
      this.baselineService = baselineService;
      this.vulnerabilityRepository = vulnerabilityRepository;
      this.currentUserResolver = currentUserResolver;
      this.menuPermissionService = menuPermissionService;
   }
}
