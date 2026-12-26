package com.vuln.platform.web;

import com.vuln.platform.domain.ScopeType;
import com.vuln.platform.domain.SysUser;
import com.vuln.platform.domain.VulnWhitelistRule;
import com.vuln.platform.service.MenuPermissionService;
import com.vuln.platform.service.VulnWhitelistService;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.ResponseEntity.BodyBuilder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping({"/api/v1"})
public class VulnWhitelistController {
   private final VulnWhitelistService whitelistService;
   private final CurrentUserResolver currentUserResolver;
   private final MenuPermissionService menuPermissionService;

   @GetMapping({"/vuln-whitelist"})
   public Page<Map<String, Object>> list(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String keyword
   ) {
      return this.whitelistService
         .search(status, keyword, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100)))
         .map(this.whitelistService::toView);
   }

   @GetMapping({"/vuln-whitelist/{id}"})
   public Map<String, Object> detail(@PathVariable Long id) {
      return this.whitelistService.toView(this.whitelistService.get(id));
   }

   @PostMapping({"/vuln-whitelist"})
   public Object create(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      boolean allowPermanent = this.menuPermissionService.hasAny(user.getId(), "vuln.whitelist.permanent");
      OffsetDateTime expiresAt = this.parseExpires(body.get("expiresAt"));
      String reason = this.str(body.get("reason"));
      String matchType = this.str(body.get("matchType"));
      if (matchType == null || matchType.isBlank()) {
         matchType = "SINGLE_VULN";
      }

      if (!"SINGLE_VULN".equalsIgnoreCase(matchType)) {
         List<Long> subsystemIds = this.longList(body.get("scopeAppSubsystemIds"));
         if (subsystemIds != null && !subsystemIds.isEmpty()) {
            return this.batchResult(
               this.whitelistService
                  .createRulesForSubsystems(
                     subsystemIds,
                     matchType,
                     this.str(body.get("matchCve")),
                     this.str(body.get("matchVendorVulnId")),
                     this.str(body.get("matchFingerprint")),
                     this.str(body.get("matchVulnType")),
                     this.str(body.get("matchToolInstanceId")),
                     this.longVal(body.get("matchVulnerabilityId")),
                     expiresAt,
                     reason,
                     this.str(body.get("title")),
                     allowPermanent,
                     user
                  )
            );
         } else {
            List<Long> systemIds = this.longList(body.get("scopeAppSystemIds"));
            if (systemIds != null && !systemIds.isEmpty()) {
               return this.batchResult(
                  this.whitelistService
                     .createRulesForSystems(
                        systemIds,
                        matchType,
                        this.str(body.get("matchCve")),
                        this.str(body.get("matchVendorVulnId")),
                        this.str(body.get("matchFingerprint")),
                        this.str(body.get("matchVulnType")),
                        this.str(body.get("matchToolInstanceId")),
                        this.longVal(body.get("matchVulnerabilityId")),
                        expiresAt,
                        reason,
                        this.str(body.get("title")),
                        allowPermanent,
                        user
                     )
               );
            } else {
               ScopeType scopeType = this.parseScope(this.str(body.get("scopeType")));
               VulnWhitelistRule rule = this.whitelistService
                  .createRule(
                     scopeType,
                     this.longVal(body.get("scopeProjectId")),
                     this.longVal(body.get("scopeAppSystemId")),
                     this.longVal(body.get("scopeAppSubsystemId")),
                     matchType,
                     this.str(body.get("matchCve")),
                     this.str(body.get("matchVendorVulnId")),
                     this.str(body.get("matchFingerprint")),
                     this.str(body.get("matchVulnType")),
                     this.str(body.get("matchToolInstanceId")),
                     this.longVal(body.get("matchVulnerabilityId")),
                     expiresAt,
                     reason,
                     this.str(body.get("title")),
                     allowPermanent,
                     user
                  );
               return this.whitelistService.toView(rule);
            }
         }
      } else {
         List<Long> vulnIds = this.longList(body.get("matchVulnerabilityIds"));
         if (vulnIds == null || vulnIds.isEmpty()) {
            Long vulnId = this.longVal(body.get("matchVulnerabilityId"));
            if (vulnId == null) {
               vulnId = this.longVal(body.get("vulnerabilityId"));
            }

            if (vulnId != null) {
               vulnIds = List.of(vulnId);
            }
         }

         if (vulnIds != null && !vulnIds.isEmpty()) {
            ScopeType preferredScope = null;
            String scopeRaw = this.str(body.get("scopeType"));
            if (scopeRaw != null && !scopeRaw.isBlank()) {
               preferredScope = this.parseScope(scopeRaw);
            }

            List<Long> systemIds = this.longList(body.get("scopeAppSystemIds"));
            if (systemIds == null || systemIds.isEmpty()) {
               Long one = this.longVal(body.get("scopeAppSystemId"));
               systemIds = one == null ? List.of() : List.of(one);
            }

            List<Long> subsystemIds = this.longList(body.get("scopeAppSubsystemIds"));
            if (subsystemIds == null || subsystemIds.isEmpty()) {
               Long one = this.longVal(body.get("scopeAppSubsystemId"));
               subsystemIds = one == null ? List.of() : List.of(one);
            }

            if (preferredScope == null && systemIds.isEmpty() && subsystemIds.isEmpty()) {
               if (vulnIds.size() == 1) {
                  return this.whitelistService.toView(this.whitelistService.createSingleVuln(vulnIds.get(0), expiresAt, reason, allowPermanent, user));
               } else {
                  List<VulnWhitelistRule> created = new ArrayList<>();

                  for (Long vid : vulnIds) {
                     created.add(this.whitelistService.createSingleVuln(vid, expiresAt, reason, allowPermanent, user));
                  }

                  return this.batchResult(created);
               }
            } else {
               if (preferredScope == null) {
                  preferredScope = !subsystemIds.isEmpty() ? ScopeType.APP_SUBSYSTEM : ScopeType.APP_SYSTEM;
               }

               return this.batchResult(
                  this.whitelistService.createSingleVulnsBatch(vulnIds, expiresAt, reason, allowPermanent, user, preferredScope, systemIds, subsystemIds)
               );
            }
         } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请至少选择一个漏洞");
         }
      }
   }

   private Map<String, Object> batchResult(List<VulnWhitelistRule> rules) {
      Map<String, Object> out = new LinkedHashMap<>();
      out.put("created", rules.size());
      out.put("items", rules.stream().map(this.whitelistService::toView).toList());
      if (!rules.isEmpty()) {
         out.putAll(this.whitelistService.toView(rules.get(0)));
      }

      return out;
   }

   @PostMapping({"/vulnerabilities/{id}/whitelist"})
   public Map<String, Object> whitelistVuln(@PathVariable Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      boolean allowPermanent = this.menuPermissionService.hasAny(user.getId(), "vuln.whitelist.permanent");
      OffsetDateTime expiresAt = this.parseExpires(body.get("expiresAt"));
      String reason = this.str(body.get("reason"));
      return this.whitelistService.toView(this.whitelistService.createSingleVuln(id, expiresAt, reason, allowPermanent, user));
   }

   @PatchMapping({"/vuln-whitelist/{id}"})
   public Map<String, Object> update(@PathVariable Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      boolean allowPermanent = this.menuPermissionService.hasAny(user.getId(), "vuln.whitelist.permanent");
      OffsetDateTime expiresAt = body.containsKey("expiresAt") ? this.parseExpires(body.get("expiresAt")) : null;
      String reason = body.containsKey("reason") ? this.str(body.get("reason")) : null;
      return this.whitelistService.toView(this.whitelistService.update(id, expiresAt, reason, allowPermanent, user));
   }

   @PostMapping({"/vuln-whitelist/{id}/revoke"})
   public Map<String, Object> revoke(@PathVariable Long id, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      return this.whitelistService.toView(this.whitelistService.revoke(id, user));
   }

   @PostMapping(
      value = {"/vuln-whitelist/{id}/attachments"},
      consumes = {"multipart/form-data"}
   )
   public Map<String, Object> uploadAttachment(@PathVariable Long id, @RequestParam("file") MultipartFile file, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      this.requireWrite(user);
      return this.whitelistService.uploadAttachment(id, file, user);
   }

   @GetMapping({"/vuln-whitelist/{id}/attachments/{attachmentId}"})
   public ResponseEntity<byte[]> downloadAttachment(@PathVariable Long id, @PathVariable Long attachmentId, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      this.requireRead(user);
      byte[] bytes = this.whitelistService.readAttachment(id, attachmentId);
      String name = this.whitelistService.requireAttachment(id, attachmentId).getFileName();
      String encoded = URLEncoder.encode(name == null ? "file" : name, StandardCharsets.UTF_8).replace("+", "%20");
      return ((BodyBuilder)ResponseEntity.ok().header("Content-Disposition", new String[]{"attachment; filename*=UTF-8''" + encoded}))
         .contentType(MediaType.APPLICATION_OCTET_STREAM)
         .body(bytes);
   }

   @DeleteMapping({"/vuln-whitelist/{id}/attachments/{attachmentId}"})
   public Map<String, Object> deleteAttachment(@PathVariable Long id, @PathVariable Long attachmentId, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      this.requireWrite(user);
      boolean manage = this.menuPermissionService.hasAny(user.getId(), "vuln.whitelist.manage");
      this.whitelistService.deleteAttachment(id, attachmentId, user, manage);
      return Map.of("ok", true);
   }

   private void requireWrite(SysUser user) {
      this.menuPermissionService.requireAny(user, "vuln.whitelist.manage", "vuln.detail.whitelist", "vuln.list.whitelist");
   }

   private void requireRead(SysUser user) {
      this.menuPermissionService.requireAny(user, "vuln.whitelist.view", "vuln.whitelist.manage", "vuln.detail.whitelist", "vuln.list.whitelist");
   }

   private ScopeType parseScope(String raw) {
      if (raw != null && !raw.isBlank()) {
         try {
            return ScopeType.valueOf(raw.trim().toUpperCase());
         } catch (IllegalArgumentException var3) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid scopeType");
         }
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "scopeType required");
      }
   }

   private OffsetDateTime parseExpires(Object o) {
      if (o == null) {
         return null;
      } else {
         String s = String.valueOf(o).trim();
         if (s.isEmpty()) {
            return null;
         } else {
            try {
               if (s.length() <= 10) {
                  return LocalDate.parse(s).atTime(23, 59, 59).atZone(ZoneId.of("Asia/Shanghai")).toOffsetDateTime();
               } else {
                  String norm = s.replace(' ', 'T');
                  if (norm.length() == 16) {
                     norm = norm + ":00";
                  }

                  return !norm.contains("+") && !norm.endsWith("Z") && norm.chars().filter(ch -> ch == 45).count() <= 2L
                     ? LocalDateTime.parse(norm).atZone(ZoneId.of("Asia/Shanghai")).toOffsetDateTime()
                     : OffsetDateTime.parse(norm);
               }
            } catch (DateTimeParseException var4) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "expiresAt invalid");
            }
         }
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
         try {
            return Long.parseLong(String.valueOf(o).trim());
         } catch (NumberFormatException var3) {
            return null;
         }
      }
   }

   private List<Long> longList(Object o) {
      if (o == null) {
         return null;
      } else if (o instanceof List<?> list) {
         List<Long> out = new ArrayList<>();

         for (Object item : list) {
            Long v = this.longVal(item);
            if (v != null) {
               out.add(v);
            }
         }

         return out;
      } else {
         Long single = this.longVal(o);
         return single == null ? List.of() : List.of(single);
      }
   }

   @Generated
   public VulnWhitelistController(
      final VulnWhitelistService whitelistService, final CurrentUserResolver currentUserResolver, final MenuPermissionService menuPermissionService
   ) {
      this.whitelistService = whitelistService;
      this.currentUserResolver = currentUserResolver;
      this.menuPermissionService = menuPermissionService;
   }
}
