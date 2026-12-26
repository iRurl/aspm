package com.vuln.platform.web;

import com.vuln.platform.domain.SysUser;
import com.vuln.platform.service.ExcelImportService;
import com.vuln.platform.service.MenuPermissionService;
import com.vuln.platform.service.OpLogService;
import com.vuln.platform.service.RegulatoryCatalog;
import com.vuln.platform.service.RegulatoryVulnService;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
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
@RequestMapping({"/api/v1/regulatory-vulns"})
public class RegulatoryVulnController {
   private final RegulatoryVulnService regulatoryVulnService;
   private final ExcelImportService excelImportService;
   private final OpLogService opLogService;
   private final CurrentUserResolver currentUserResolver;
   private final MenuPermissionService menuPermissionService;

   @GetMapping({"/import-template"})
   public ResponseEntity<byte[]> importTemplate(HttpServletRequest request) {
      this.requireManage(request);
      byte[] bytes = this.excelImportService.buildRegulatoryTemplate();
      return ((BodyBuilder)ResponseEntity.ok().header("Content-Disposition", new String[]{"attachment; filename=\"regulatory-vuln-import-template.xlsx\""}))
         .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
         .body(bytes);
   }

   @PostMapping(
      value = {"/import"},
      consumes = {"multipart/form-data"}
   )
   public Map<String, Object> importExcel(@RequestParam("file") MultipartFile file, HttpServletRequest request) {
      SysUser user = this.requireManage(request);
      ExcelImportService.ImportResult result = this.excelImportService.importRegulatoryVulns(file, user);
      this.opLogService
         .info(
            "VULN",
            "IMPORT_REGULATORY",
            "导入监管漏洞",
            "success=" + result.success() + ", skipped=" + result.skipped() + ", failed=" + result.failed(),
            user,
            request
         );
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("success", result.success());
      m.put("skipped", result.skipped());
      m.put("failed", result.failed());
      m.put("errors", result.errors());
      return m;
   }

   @GetMapping({"/options"})
   public Map<String, Object> options() {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("agencies", RegulatoryCatalog.agencyOptions());
      m.put("sourceTypes", RegulatoryCatalog.sourceOptions());
      m.put("severities", RegulatoryCatalog.severityOptions());
      m.put("statuses", RegulatoryCatalog.statusOptions());
      return m;
   }

   @GetMapping
   public Page<Map<String, Object>> list(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) String keyword,
      @RequestParam(required = false) String agency,
      @RequestParam(required = false) String sourceType,
      @RequestParam(required = false) String severity,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) Integer applyYear,
      @RequestParam(required = false) String batchLabel,
      @RequestParam(required = false) String issuedFrom,
      @RequestParam(required = false) String issuedTo,
      HttpServletRequest request
   ) {
      this.requireView(request);
      return this.regulatoryVulnService
         .search(
            keyword,
            agency,
            sourceType,
            severity,
            status,
            applyYear,
            batchLabel,
            parseDay(issuedFrom),
            parseDay(issuedTo),
            PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100))
         )
         .map(this.regulatoryVulnService::toView);
   }

   @PostMapping
   public Map<String, Object> create(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser user = this.requireManage(request);
      return this.regulatoryVulnService.toView(this.regulatoryVulnService.create(body, user));
   }

   @PostMapping({"/batch"})
   public Map<String, Object> createBatch(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser user = this.requireManage(request);
      if ((body == null ? null : body.get("items")) instanceof List<?> list && !list.isEmpty()) {
         if (list.size() > 40) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "单次最多入库 40 条");
         } else {
            int success = 0;
            int skipped = 0;
            int failed = 0;
            List<String> errors = new ArrayList<>();
            List<Map<String, Object>> created = new ArrayList<>();
            int i = 0;

            for (Object row : list) {
               i++;
               if (row instanceof Map<?, ?> map) {
                  Map item = map;
                  String label = firstNonBlank(str(map.get("regNo")), str(map.get("title")), "第" + i + "条");

                  try {
                     created.add(this.regulatoryVulnService.toView(this.regulatoryVulnService.create(item, user)));
                     success++;
                  } catch (ResponseStatusException var19) {
                     String reason = var19.getReason() == null ? var19.getStatusCode().toString() : var19.getReason();
                     if (var19.getStatusCode() == HttpStatus.CONFLICT) {
                        skipped++;
                        errors.add(label + "：编号已存在，已跳过");
                     } else {
                        failed++;
                        errors.add(label + "：" + reason);
                     }
                  } catch (Exception var20) {
                     failed++;
                     errors.add(label + "：" + var20.getMessage());
                  }
               } else {
                  failed++;
                  errors.add("第" + i + "条：格式无效");
               }
            }

            this.opLogService
               .info("VULN", "BATCH_CREATE_REGULATORY", "批量创建监管漏洞", "success=" + success + ", skipped=" + skipped + ", failed=" + failed, user, request);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("success", success);
            out.put("skipped", skipped);
            out.put("failed", failed);
            out.put("errors", errors);
            out.put("created", created);
            return out;
         }
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请至少选择一条要入库的漏洞");
      }
   }

   private static String str(Object v) {
      return v == null ? "" : String.valueOf(v).trim();
   }

   private static String firstNonBlank(String... vals) {
      if (vals == null) {
         return "";
      } else {
         for (String v : vals) {
            if (v != null && !v.isBlank()) {
               return v.trim();
            }
         }

         return "";
      }
   }

   @GetMapping({"/by-vulnerability/{vulnId}"})
   public List<Map<String, Object>> byVulnerability(@PathVariable Long vulnId, HttpServletRequest request) {
      this.requireViewOrVuln(request);
      return this.regulatoryVulnService.listHitsByVulnerability(vulnId).stream().map(this.regulatoryVulnService::toHitView).toList();
   }

   @GetMapping({"/{id}"})
   public Map<String, Object> detail(@PathVariable Long id, HttpServletRequest request) {
      this.requireView(request);
      return this.regulatoryVulnService.toView(this.regulatoryVulnService.get(id));
   }

   @PatchMapping({"/{id}"})
   public Map<String, Object> update(@PathVariable Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser user = this.requireManage(request);
      return this.regulatoryVulnService.toView(this.regulatoryVulnService.update(id, body, user));
   }

   @DeleteMapping({"/{id}"})
   public Map<String, Object> delete(@PathVariable Long id, HttpServletRequest request) {
      this.requireManage(request);
      this.regulatoryVulnService.delete(id);
      return Map.of("ok", true);
   }

   @PostMapping({"/{id}/match"})
   public Map<String, Object> match(@PathVariable Long id, HttpServletRequest request) {
      this.requireManage(request);
      return this.regulatoryVulnService.rematchHits(id);
   }

   @GetMapping({"/{id}/hits"})
   public Page<Map<String, Object>> hits(
      @PathVariable Long id, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size, HttpServletRequest request
   ) {
      this.requireView(request);
      return this.regulatoryVulnService
         .listHits(id, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200)))
         .map(this.regulatoryVulnService::toHitView);
   }

   @PostMapping({"/{id}/hits"})
   public Map<String, Object> addHit(@PathVariable Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser user = this.requireManage(request);
      Long vulnId = this.longVal(body.get("vulnerabilityId"));
      if (vulnId == null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "vulnerabilityId required");
      } else {
         return this.regulatoryVulnService.toHitView(this.regulatoryVulnService.addManualHit(id, vulnId, user));
      }
   }

   @DeleteMapping({"/{id}/hits/{vulnId}"})
   public Map<String, Object> removeHit(@PathVariable Long id, @PathVariable Long vulnId, HttpServletRequest request) {
      this.requireManage(request);
      this.regulatoryVulnService.removeHit(id, vulnId);
      return Map.of("ok", true);
   }

   private void requireView(HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(user, "vuln.regulatory", "vuln.regulatory.manage");
   }

   private void requireViewOrVuln(HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(user, "vuln.regulatory", "vuln.regulatory.manage", "vuln.list", "vuln.detail");
   }

   private SysUser requireManage(HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(user, "vuln.regulatory.manage");
      return user;
   }

   private static LocalDate parseDay(String raw) {
      if (raw != null && !raw.isBlank()) {
         try {
            String v = raw.trim();
            return LocalDate.parse(v.length() > 10 ? v.substring(0, 10) : v);
         } catch (DateTimeParseException var2) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "日期格式无效，请用 yyyy-MM-dd");
         }
      } else {
         return null;
      }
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

   @Generated
   public RegulatoryVulnController(
      final RegulatoryVulnService regulatoryVulnService,
      final ExcelImportService excelImportService,
      final OpLogService opLogService,
      final CurrentUserResolver currentUserResolver,
      final MenuPermissionService menuPermissionService
   ) {
      this.regulatoryVulnService = regulatoryVulnService;
      this.excelImportService = excelImportService;
      this.opLogService = opLogService;
      this.currentUserResolver = currentUserResolver;
      this.menuPermissionService = menuPermissionService;
   }
}
