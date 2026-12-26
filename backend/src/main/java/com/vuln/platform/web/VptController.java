package com.vuln.platform.web;

import com.vuln.platform.service.MenuPermissionService;
import com.vuln.platform.service.VptModelService;
import com.vuln.platform.service.VptService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Generated;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping({"/api/v1/vpt"})
public class VptController {
   private final VptService vptService;
   private final VptModelService vptModelService;
   private final MenuPermissionService menuPermissionService;
   private final CurrentUserResolver currentUserResolver;

   @GetMapping({"/model"})
   public Map<String, Object> model(HttpServletRequest request) {
      this.menuPermissionService.requireAny(this.currentUserResolver.resolve(request), "system.vuln-config", "system.vuln-config.dedupRule");
      return this.vptModelService.view();
   }

   @PutMapping({"/model"})
   public Map<String, Object> updateModel(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      this.menuPermissionService.requireAny(this.currentUserResolver.resolve(request), "system.vuln-config.dedupRule");
      Map<String, Object> saved = this.vptModelService.update(body);

      try {
         saved.put("run", this.vptService.submit("ALL", null));
         saved.put("message", "已保存，已开始全量重算");
      } catch (ResponseStatusException var5) {
         if (var5.getStatusCode().value() != 409) {
            throw var5;
         }

         saved.put("message", "已保存。当前已有计算在进行，完成后请再手动重算一次");
      }

      return saved;
   }

   @PostMapping({"/recalculate"})
   public Map<String, Object> recalculate(@RequestBody VptController.RecalcBody body, HttpServletRequest request) {
      this.menuPermissionService.requireAny(this.currentUserResolver.resolve(request), "vuln.list");
      Long id = body.getId();
      if (id == null && body.getCode() != null && !body.getCode().isBlank()) {
         id = this.vptService.resolveCode(body.getScope(), body.getCode());
      }

      return this.vptService.submit(body.getScope(), id);
   }

   @PostMapping({"/feeds/epss"})
   public Map<String, Object> uploadEpss(@RequestParam("file") MultipartFile file, HttpServletRequest request) throws Exception {
      this.menuPermissionService.requireAny(this.currentUserResolver.resolve(request), "system.vuln-config.dedupRule");
      if (file.isEmpty()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择 EPSS 文件");
      } else {
         int updated = this.vptService.importEpss(file.getBytes(), file.getOriginalFilename());
         return this.afterFeed("EPSS", updated);
      }
   }

   @PostMapping({"/feeds/kev"})
   public Map<String, Object> uploadKev(@RequestParam("file") MultipartFile file, HttpServletRequest request) throws Exception {
      this.menuPermissionService.requireAny(this.currentUserResolver.resolve(request), "system.vuln-config.dedupRule");
      if (file.isEmpty()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择在野利用清单");
      } else {
         int updated = this.vptService.importKev(file.getBytes(), file.getOriginalFilename());
         return this.afterFeed("在野利用清单", updated);
      }
   }

   @PostMapping({"/feeds/epss/url"})
   public Map<String, Object> importEpssUrl(@RequestBody VptController.UrlBody body, HttpServletRequest request) {
      this.menuPermissionService.requireAny(this.currentUserResolver.resolve(request), "system.vuln-config.dedupRule");
      int updated = this.vptService.importEpssFromUrl(body.getUrl());
      return this.afterFeed("EPSS", updated);
   }

   @PostMapping({"/feeds/kev/url"})
   public Map<String, Object> importKevUrl(@RequestBody VptController.UrlBody body, HttpServletRequest request) {
      this.menuPermissionService.requireAny(this.currentUserResolver.resolve(request), "system.vuln-config.dedupRule");
      int updated = this.vptService.importKevFromUrl(body.getUrl());
      return this.afterFeed("在野利用清单", updated);
   }

   private Map<String, Object> afterFeed(String name, int updated) {
      Map<String, Object> body = new LinkedHashMap<>();
      body.put("updated", updated);

      try {
         body.put("run", this.vptService.submit("ALL", null));
         body.put("message", name + "已保存，已开始全量重算");
      } catch (ResponseStatusException var5) {
         if (var5.getStatusCode().value() != 409) {
            throw var5;
         }

         body.put("message", name + "已保存。当前已有计算在进行，完成后请再手动重算一次");
      }

      return body;
   }

   @Generated
   public VptController(
      final VptService vptService,
      final VptModelService vptModelService,
      final MenuPermissionService menuPermissionService,
      final CurrentUserResolver currentUserResolver
   ) {
      this.vptService = vptService;
      this.vptModelService = vptModelService;
      this.menuPermissionService = menuPermissionService;
      this.currentUserResolver = currentUserResolver;
   }

   public static class RecalcBody {
      private String scope;
      private Long id;
      private String code;

      @Generated
      public String getScope() {
         return this.scope;
      }

      @Generated
      public Long getId() {
         return this.id;
      }

      @Generated
      public String getCode() {
         return this.code;
      }

      @Generated
      public void setScope(final String scope) {
         this.scope = scope;
      }

      @Generated
      public void setId(final Long id) {
         this.id = id;
      }

      @Generated
      public void setCode(final String code) {
         this.code = code;
      }
   }

   public static class UrlBody {
      private String url;

      @Generated
      public String getUrl() {
         return this.url;
      }

      @Generated
      public void setUrl(final String url) {
         this.url = url;
      }
   }
}
