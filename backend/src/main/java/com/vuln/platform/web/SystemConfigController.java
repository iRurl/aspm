package com.vuln.platform.web;

import com.vuln.platform.domain.SysUser;
import com.vuln.platform.domain.SystemConfig;
import com.vuln.platform.service.IngestSkipRuleService;
import com.vuln.platform.service.MenuPermissionService;
import com.vuln.platform.service.OpLogService;
import com.vuln.platform.service.PasswordPolicyService;
import com.vuln.platform.service.RegulatoryMatchRuleService;
import com.vuln.platform.service.RegulatoryVulnService;
import com.vuln.platform.service.SourceTypeService;
import com.vuln.platform.service.SystemConfigService;
import com.vuln.platform.service.TaskGatePolicyService;
import com.vuln.platform.service.VulnAutoCloseRuleService;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.ResponseEntity.BodyBuilder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping({"/api/v1/system"})
public class SystemConfigController {
   private final SystemConfigService systemConfigService;
   private final CurrentUserResolver currentUserResolver;
   private final OpLogService opLogService;
   private final MenuPermissionService menuPermissionService;
   private final IngestSkipRuleService ingestSkipRuleService;
   private final VulnAutoCloseRuleService vulnAutoCloseRuleService;
   private final RegulatoryMatchRuleService regulatoryMatchRuleService;
   private final RegulatoryVulnService regulatoryVulnService;
   private final PasswordPolicyService passwordPolicyService;
   private final TaskGatePolicyService taskGatePolicyService;
   private final SourceTypeService sourceTypeService;

   @GetMapping({"/branding"})
   public Map<String, Object> branding() {
      return this.systemConfigService.toBranding(this.systemConfigService.require());
   }

   @GetMapping({"/branding/logo"})
   public ResponseEntity<Resource> brandingLogo() {
      Path path = this.systemConfigService.resolveLogoFile();
      if (path == null) {
         return ResponseEntity.notFound().build();
      } else {
         String contentType;
         try {
            contentType = Files.probeContentType(path);
         } catch (Exception var4) {
            contentType = null;
         }

         MediaType mediaType = contentType == null ? MediaType.APPLICATION_OCTET_STREAM : MediaType.parseMediaType(contentType);
         return ((BodyBuilder)ResponseEntity.ok().header("Cache-Control", new String[]{"public, max-age=3600"}))
            .contentType(mediaType)
            .body(new FileSystemResource(path));
      }
   }


   @GetMapping({"/config"})
   public Map<String, Object> getConfig() {
      return this.systemConfigService.toAdminView(this.systemConfigService.require());
   }

   @PutMapping({"/config"})
   public Map<String, Object> updateConfig(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "system.config.editProduct");
      String name = body.get("productName") == null ? null : String.valueOf(body.get("productName"));
      String version = body.get("productVersion") == null ? null : String.valueOf(body.get("productVersion"));
      String intro = body.get("productIntro") == null ? null : String.valueOf(body.get("productIntro"));
      if (name != null && !name.isBlank()) {
         SystemConfig saved = this.systemConfigService.updateProduct(name, version, intro);
         this.opLogService
            .info("SYSTEM", "UPDATE_PRODUCT_INFO", "修改系统信息", "name=" + saved.getProductName() + ", version=" + saved.getProductVersion(), op, request);
         return this.systemConfigService.toAdminView(saved);
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "产品名称不能为空");
      }
   }

   @PostMapping(
      value = {"/config/logo"},
      consumes = {"multipart/form-data"}
   )
   public Map<String, Object> uploadLogo(@RequestParam("file") MultipartFile file, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "system.config.uploadLogo");
      SystemConfig saved = this.systemConfigService.uploadLogo(file);
      this.opLogService.warn("SYSTEM", "UPLOAD_LOGO", "上传系统 Logo", "file=" + saved.getLogoFileName(), op, request);
      return this.systemConfigService.toAdminView(saved);
   }


   @GetMapping({"/ingest-skip-rules"})
   public List<Map<String, Object>> listIngestSkipRules() {
      return this.ingestSkipRuleService.list();
   }

   @GetMapping({"/ingest-skip-rules/primary"})
   public Map<String, Object> primaryDedupRule() {
      return this.ingestSkipRuleService.primarySubsystemRule();
   }

   @PutMapping({"/ingest-skip-rules/primary"})
   public Map<String, Object> updatePrimaryDedupRule(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "system.vuln-config.dedupRule", "system.config.dedupRule");
      boolean enabled = body.get("enabled") == null || Boolean.parseBoolean(String.valueOf(body.get("enabled")));
      List<String> fields = body.get("matchFields") instanceof List<?> list ? list.stream().map(String::valueOf).toList() : List.of();
      Map<String, Object> saved = this.ingestSkipRuleService.updatePrimarySubsystemRule(enabled, fields);
      this.opLogService.info("SYSTEM", "UPDATE_DEDUP_RULE", "更新漏洞防重复规则", "enabled=" + enabled + ", fields=" + saved.get("matchFields"), op, request);
      return saved;
   }

   @GetMapping({"/vuln-auto-close-rule"})
   public Map<String, Object> autoCloseRule() {
      return this.vulnAutoCloseRuleService.getRule();
   }

   @PutMapping({"/vuln-auto-close-rule"})
   public Map<String, Object> updateAutoCloseRule(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "system.vuln-config.dedupRule", "system.config.dedupRule");
      boolean enabled = body.get("enabled") != null && Boolean.parseBoolean(String.valueOf(body.get("enabled")));
      List<String> fields = body.get("matchFields") instanceof List<?> list ? list.stream().map(String::valueOf).toList() : List.of();
      Map<String, Object> saved = this.vulnAutoCloseRuleService.updateRule(enabled, fields);
      this.opLogService.info("SYSTEM", "UPDATE_AUTO_CLOSE_RULE", "更新漏洞自动关闭规则", "enabled=" + enabled + ", fields=" + saved.get("matchFields"), op, request);
      return saved;
   }

   @GetMapping({"/regulatory-match-rule"})
   public Map<String, Object> regulatoryMatchRule() {
      return this.regulatoryMatchRuleService.getRule();
   }

   @PutMapping({"/regulatory-match-rule"})
   public Map<String, Object> updateRegulatoryMatchRule(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "system.vuln-config.dedupRule", "system.config.dedupRule");
      boolean enabled = body.get("enabled") == null || Boolean.parseBoolean(String.valueOf(body.get("enabled")));
      List<String> fields = body.get("matchFields") instanceof List<?> list ? list.stream().map(String::valueOf).toList() : List.of();
      Map<String, Object> saved = this.regulatoryMatchRuleService.updateRule(enabled, fields);
      Map<String, Object> rematch = this.regulatoryVulnService.rematchAll();
      saved.put("rematch", rematch);
      this.opLogService
         .info(
            "SYSTEM",
            "UPDATE_REGULATORY_MATCH_RULE",
            "更新监管漏洞自动关联规则",
            "enabled=" + enabled + ", fields=" + saved.get("matchFields") + ", rematch=" + rematch,
            op,
            request
         );
      return saved;
   }

   @GetMapping({"/source-types"})
   public Map<String, Object> listSourceTypes(HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "system.vuln-config", "system.vuln-config.dedupRule", "system.config.dedupRule");
      return this.sourceTypeService.adminCatalog();
   }

   @PutMapping({"/source-types"})
   public Map<String, Object> saveSourceTypes(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "system.vuln-config.dedupRule", "system.config.dedupRule");
      Map<String, Object> saved = this.sourceTypeService.saveCatalog(body);
      this.opLogService
         .info("SYSTEM", "UPDATE_SOURCE_TYPES", "更新平台漏洞类型", "count=" + (saved.get("items") instanceof List<?> list ? list.size() : 0), op, request);
      return saved;
   }

   @GetMapping({"/task-gate-policies"})
   public List<Map<String, Object>> listTaskGatePolicies(HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.gate", "discovery.gate.manage", "system.vuln-config.gatePolicy");
      return this.taskGatePolicyService.list();
   }

   @GetMapping({"/task-gate-policies/{id}/triggers"})
   public Page<Map<String, Object>> listTaskGateTriggers(
      @PathVariable Long id,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) String keyword,
      @RequestParam(required = false) String from,
      @RequestParam(required = false) String to,
      HttpServletRequest request
   ) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.gate", "discovery.gate.manage", "system.vuln-config.gatePolicy");
      return this.taskGatePolicyService.listTriggers(id, keyword, from, to, page, size);
   }

   @PostMapping({"/task-gate-policies"})
   public Map<String, Object> createTaskGatePolicy(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.gate.manage", "system.vuln-config.gatePolicy");
      Map<String, Object> saved = this.taskGatePolicyService.create(body, op.getId());
      this.opLogService.info("SYSTEM", "CREATE_GATE_POLICY", "新建任务门禁策略", "id=" + saved.get("id") + ", name=" + saved.get("name"), op, request);
      return saved;
   }

   @PutMapping({"/task-gate-policies/{id}"})
   public Map<String, Object> updateTaskGatePolicy(@PathVariable Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.gate.manage", "system.vuln-config.gatePolicy");
      Map<String, Object> saved = this.taskGatePolicyService.update(id, body);
      this.opLogService.info("SYSTEM", "UPDATE_GATE_POLICY", "更新任务门禁策略", "id=" + id + ", name=" + saved.get("name"), op, request);
      return saved;
   }

   @DeleteMapping({"/task-gate-policies/{id}"})
   public Map<String, Object> deleteTaskGatePolicy(@PathVariable Long id, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.gate.manage", "system.vuln-config.gatePolicy");
      this.taskGatePolicyService.delete(id);
      this.opLogService.info("SYSTEM", "DELETE_GATE_POLICY", "删除任务门禁策略", "id=" + id, op, request);
      return Map.of("ok", true);
   }

   @GetMapping({"/password-policy"})
   public Map<String, Object> getPasswordPolicy() {
      return this.passwordPolicyService.toView();
   }

   @PutMapping({"/password-policy"})
   public Map<String, Object> updatePasswordPolicy(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "system.password-policy.edit");
      Map<String, Object> saved = this.passwordPolicyService.update(body);
      this.opLogService
         .info(
            "SYSTEM",
            "UPDATE_PASSWORD_POLICY",
            "更新密码策略",
            "minLength=" + saved.get("minLength") + ", idle=" + saved.get("idleTimeoutMinutes") + ", expireDays=" + saved.get("passwordExpireDays"),
            op,
            request
         );
      return saved;
   }

   @Generated
   public SystemConfigController(
      final SystemConfigService systemConfigService,
      final CurrentUserResolver currentUserResolver,
      final OpLogService opLogService,
      final MenuPermissionService menuPermissionService,
      final IngestSkipRuleService ingestSkipRuleService,
      final VulnAutoCloseRuleService vulnAutoCloseRuleService,
      final RegulatoryMatchRuleService regulatoryMatchRuleService,
      final RegulatoryVulnService regulatoryVulnService,
      final PasswordPolicyService passwordPolicyService,
      final TaskGatePolicyService taskGatePolicyService,
      final SourceTypeService sourceTypeService
   ) {
      this.systemConfigService = systemConfigService;
      this.currentUserResolver = currentUserResolver;
      this.opLogService = opLogService;
      this.menuPermissionService = menuPermissionService;
      this.ingestSkipRuleService = ingestSkipRuleService;
      this.vulnAutoCloseRuleService = vulnAutoCloseRuleService;
      this.regulatoryMatchRuleService = regulatoryMatchRuleService;
      this.regulatoryVulnService = regulatoryVulnService;
      this.passwordPolicyService = passwordPolicyService;
      this.taskGatePolicyService = taskGatePolicyService;
      this.sourceTypeService = sourceTypeService;
   }
}
