package com.vuln.platform.web;

import com.vuln.platform.domain.SourceType;
import com.vuln.platform.domain.SysUser;
import com.vuln.platform.domain.ToolType;
import com.vuln.platform.repository.SourceTypeRepository;
import com.vuln.platform.repository.ToolTypeRepository;
import com.vuln.platform.service.DataScopeService;
import com.vuln.platform.service.DiscoverySyncService;
import com.vuln.platform.service.MenuPermissionService;
import com.vuln.platform.service.ScannerPackageService;
import com.vuln.platform.service.SonarScanOrchestrator;
import com.vuln.platform.service.ToolInstanceService;
import com.vuln.platform.web.dto.SyncPreviewResponseDto;
import com.vuln.platform.web.dto.SyncPullRequestDto;
import com.vuln.platform.web.dto.SyncPullResponseDto;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.Generated;
import org.springframework.core.io.Resource;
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
@RequestMapping({"/api/v1"})
public class ToolSyncController {
   private final ToolTypeRepository toolTypeRepository;
   private final SourceTypeRepository sourceTypeRepository;
   private final DiscoverySyncService discoverySyncService;
   private final SonarScanOrchestrator sonarScanOrchestrator;
   private final ToolInstanceService toolInstanceService;
   private final ScannerPackageService scannerPackageService;
   private final MenuPermissionService menuPermissionService;
   private final CurrentUserResolver currentUserResolver;
   private final DataScopeService dataScopeService;

   @GetMapping({"/tool-types"})
   public List<ToolType> toolTypes() {
      return this.toolTypeRepository.findAll().stream()
         .sorted(java.util.Comparator.comparing(ToolType::getId, java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())))
         .toList();
   }

   @PostMapping({"/tool-types"})
   public ToolType createToolType(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.tools.edit");
      String code = body.get("code") == null ? null : String.valueOf(body.get("code")).trim();
      String name = body.get("name") == null ? null : String.valueOf(body.get("name")).trim();
      String adapterCode = body.get("adapterCode") == null || String.valueOf(body.get("adapterCode")).isBlank()
         ? "custom-api" : String.valueOf(body.get("adapterCode")).trim();
      if (code == null || code.isBlank() || name == null || name.isBlank()) {
         throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST, "code/name 不能为空");
      }
      if (this.toolTypeRepository.findByCode(code).isPresent()) {
         throw new org.springframework.web.server.ResponseStatusException(HttpStatus.CONFLICT, "工具类型编码已存在: " + code);
      }
      ToolType t = new ToolType();
      t.setCode(code);
      t.setName(name);
      t.setAdapterCode(adapterCode);
      if (body.get("sourceTypeId") != null && !String.valueOf(body.get("sourceTypeId")).isBlank()) {
         t.setSourceTypeId(Long.valueOf(String.valueOf(body.get("sourceTypeId"))));
      }
      t.setCreatedAt(java.time.OffsetDateTime.now());
      return this.toolTypeRepository.save(t);
   }

   @PutMapping({"/tool-types/{id}"})
   public ToolType updateToolType(@PathVariable Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.tools.edit");
      ToolType t = this.toolTypeRepository.findById(id)
         .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND, "工具类型不存在"));
      if (body.get("name") != null && !String.valueOf(body.get("name")).isBlank()) {
         t.setName(String.valueOf(body.get("name")).trim());
      }
      if (body.get("adapterCode") != null && !String.valueOf(body.get("adapterCode")).isBlank()) {
         t.setAdapterCode(String.valueOf(body.get("adapterCode")).trim());
      }
      if (body.containsKey("sourceTypeId")) {
         t.setSourceTypeId(body.get("sourceTypeId") == null || String.valueOf(body.get("sourceTypeId")).isBlank()
            ? null : Long.valueOf(String.valueOf(body.get("sourceTypeId"))));
      }
      return this.toolTypeRepository.save(t);
   }

   @DeleteMapping({"/tool-types/{id}"})
   public Map<String, Object> deleteToolType(@PathVariable Long id, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.tools.edit");
      long refs = this.toolInstanceService.listViews().stream()
         .filter(v -> id.equals(v.get("toolTypeId")))
         .count();
      if (refs > 0) {
         throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST, "该工具类型仍被 " + refs + " 个工具实例使用，请先删除这些实例");
      }
      this.toolTypeRepository.deleteById(id);
      return Map.of("ok", true);
   }

   @GetMapping({"/source-types"})
   public List<SourceType> sourceTypes() {
      return this.sourceTypeRepository.findByEnabledTrueOrderBySortOrderAscIdAsc();
   }

   @GetMapping({"/tool-instances"})
   public List<Map<String, Object>> toolInstances() {
      return this.toolInstanceService.listViews();
   }

   @GetMapping({"/tool-instances/{id}"})
   public Map<String, Object> toolInstance(@PathVariable Long id) {
      return this.toolInstanceService.getView(id);
   }

   @PostMapping({"/tool-instances"})
   public Map<String, Object> createToolInstance(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.tools.edit", "discovery.sync.run");
      return this.toolInstanceService.create(body);
   }

   @PutMapping({"/tool-instances/{id}"})
   public Map<String, Object> updateToolInstance(@PathVariable Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.tools.edit", "discovery.sync.run");
      return this.toolInstanceService.update(id, body);
   }

   @DeleteMapping({"/tool-instances/{id}"})
   public Map<String, Object> disableToolInstance(@PathVariable Long id, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.tools.edit");
      this.toolInstanceService.delete(id);
      return Map.of("ok", true);
   }

   @PostMapping({"/tool-instances/{id}/test-connection"})
   public Map<String, Object> testConnection(@PathVariable Long id, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.tools.test", "discovery.sync.run");
      return this.toolInstanceService.testConnection(id);
   }

   @GetMapping({"/tool-instances/{id}/remote-projects"})
   public List<Map<String, Object>> remoteProjects(@PathVariable Long id, @RequestParam(required = false) String q, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.tools.edit", "discovery.tools.test", "discovery.sync.run");
      return this.toolInstanceService.listRemoteProjects(id, q);
   }

   @PostMapping({"/tool-instances/remote-projects"})
   public List<Map<String, Object>> remoteProjectsDraft(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.tools.edit", "discovery.tools.test", "discovery.sync.run");
      return this.toolInstanceService.listRemoteProjectsDraft(body);
   }

   @GetMapping({"/tool-instances/{id}/capabilities"})
   public List<?> instanceCapabilities(@PathVariable Long id, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.tools.edit", "discovery.tools.test", "discovery.sync.run");
      return this.toolInstanceService.listCapabilities(id);
   }

   @GetMapping({"/tool-types/{id}/capabilities"})
   public List<?> toolTypeCapabilities(@PathVariable Long id, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.tools.edit", "discovery.tools.test", "discovery.sync.run");
      return this.toolInstanceService.listCapabilitiesByToolType(id);
   }

   @PostMapping({"/tool-instances/{id}/create-remote-project"})
   public Map<String, Object> createRemoteProject(@PathVariable Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.tools.edit", "discovery.sync.run");
      return this.toolInstanceService.createRemoteProject(id, body);
   }

   @GetMapping({"/integration/sonar-scanner"})
   public Map<String, Object> sonarScannerInfo(HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.tools.edit", "discovery.tools.test", "discovery.sync.run");
      return this.scannerPackageService.info();
   }

   @PostMapping(
      value = {"/integration/sonar-scanner"},
      consumes = {"multipart/form-data"}
   )
   public Map<String, Object> uploadSonarScanner(
      @RequestParam("file") MultipartFile file,
      @RequestParam(required = false) String version,
      @RequestParam(required = false) String notes,
      HttpServletRequest request
   ) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.tools.edit");
      return this.scannerPackageService.upload(file, version, notes);
   }

   @PutMapping({"/integration/sonar-scanner/meta"})
   public Map<String, Object> updateSonarScannerMeta(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.tools.edit");
      String version = body.get("version") == null ? null : String.valueOf(body.get("version"));
      String notes = body.get("notes") == null ? null : String.valueOf(body.get("notes"));
      return this.scannerPackageService.updateMeta(version, notes);
   }

   @DeleteMapping({"/integration/sonar-scanner"})
   public Map<String, Object> deleteSonarScanner(HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.tools.edit");
      this.scannerPackageService.delete();
      return Map.of("ok", true);
   }

   @GetMapping({"/integration/sonar-scanner/download"})
   public ResponseEntity<Resource> downloadSonarScanner(HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.tools.edit", "discovery.tools.test", "discovery.sync.run");
      Resource resource = this.scannerPackageService.loadResource();
      String fileName = this.scannerPackageService.downloadFileName();
      return ((BodyBuilder)ResponseEntity.ok().header("Content-Disposition", new String[]{"attachment; filename=\"" + fileName + "\""}))
         .contentType(MediaType.APPLICATION_OCTET_STREAM)
         .body(resource);
   }

   @PostMapping({"/sync/pull"})
   public SyncPullResponseDto pull(@Valid @RequestBody SyncPullRequestDto request, HttpServletRequest http) {
      SysUser op = this.currentUserResolver.resolve(http);
      this.menuPermissionService.requireAny(op, "discovery.sync.run", "discovery.tasks.sync");
      this.dataScopeService
         .requireAssetsAssignable(op.getId(), request.getDefaultProjectAssetId(), request.getDefaultAppSystemId(), request.getDefaultAppSubsystemId());
      if (request.getToolInstanceCode() == null || request.getToolInstanceCode().isBlank()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "toolInstanceCode required");
      } else {
         return SonarScanOrchestrator.hasRepositoryUrl(request)
            ? this.sonarScanOrchestrator.enqueue(request, op.getId())
            : this.discoverySyncService.sync(request, op.getId());
      }
   }

   @PostMapping(
      value = {"/sync/dependency-track/bom"},
      consumes = {"multipart/form-data"}
   )
   public SyncPullResponseDto uploadDependencyTrackBom(
      @RequestParam("file") MultipartFile file,
      @RequestParam("toolInstanceCode") String toolInstanceCode,
      @RequestParam(required = false) String taskName,
      @RequestParam(required = false) Long defaultProjectAssetId,
      @RequestParam(required = false) Long defaultAppSystemId,
      @RequestParam(required = false) Long defaultAppSubsystemId,
      @RequestParam(required = false) Long defaultAppSystemVersionId,
      @RequestParam(required = false) Long defaultAppSubsystemVersionId,
      @RequestParam(required = false) Long scanTaskId,
      HttpServletRequest http
   ) throws Exception {
      SysUser op = this.currentUserResolver.resolve(http);
      this.menuPermissionService.requireAny(op, "discovery.sync.run", "discovery.tasks.sync");
      this.dataScopeService.requireAssetsAssignable(op.getId(), defaultProjectAssetId, defaultAppSystemId, defaultAppSubsystemId);
      if (toolInstanceCode != null && !toolInstanceCode.isBlank()) {
         SyncPullRequestDto request = new SyncPullRequestDto();
         request.setToolInstanceCode(toolInstanceCode);
         request.setTaskName(taskName);
         request.setDefaultProjectAssetId(defaultProjectAssetId);
         request.setDefaultAppSystemId(defaultAppSystemId);
         request.setDefaultAppSubsystemId(defaultAppSubsystemId);
         request.setDefaultAppSystemVersionId(defaultAppSystemVersionId);
         request.setDefaultAppSubsystemVersionId(defaultAppSubsystemVersionId);
         return this.discoverySyncService.syncWithBom(request, file.getBytes(), file.getOriginalFilename(), op.getId(), scanTaskId);
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "toolInstanceCode required");
      }
   }

   @PostMapping({"/sync/test-repo"})
   public Map<String, Object> testRepo(@Valid @RequestBody SyncPullRequestDto request, HttpServletRequest http) {
      SysUser op = this.currentUserResolver.resolve(http);
      this.menuPermissionService.requireAny(op, "discovery.sync.run", "discovery.tools.test", "discovery.tasks.sync");
      if (request.getToolInstanceCode() != null && !request.getToolInstanceCode().isBlank()) {
         return this.sonarScanOrchestrator.testRepoConnectivity(request);
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "toolInstanceCode required");
      }
   }

   @PostMapping({"/sync/preview"})
   public SyncPreviewResponseDto preview(@Valid @RequestBody SyncPullRequestDto request, @RequestParam(defaultValue = "10") int limit, HttpServletRequest http) {
      SysUser op = this.currentUserResolver.resolve(http);
      this.menuPermissionService.requireAny(op, "discovery.sync.run", "discovery.tools.edit", "discovery.tools.test");
      if (request.getToolInstanceCode() != null && !request.getToolInstanceCode().isBlank()) {
         return this.discoverySyncService.preview(request, limit);
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "toolInstanceCode required");
      }
   }

   @PostMapping(
      value = {"/sync/import-file"},
      consumes = {"multipart/form-data"}
   )
   public SyncPullResponseDto importFile(
      @RequestParam("file") MultipartFile file,
      @RequestParam("toolInstanceCode") String toolInstanceCode,
      @RequestParam(required = false) String taskName,
      @RequestParam(required = false) Long defaultProjectAssetId,
      @RequestParam(required = false) Long defaultAppSystemId,
      @RequestParam(required = false) Long defaultAppSubsystemId,
      @RequestParam(required = false) Long defaultAppSystemVersionId,
      @RequestParam(required = false) Long defaultAppSubsystemVersionId,
      HttpServletRequest http
   ) throws Exception {
      SysUser op = this.currentUserResolver.resolve(http);
      this.menuPermissionService.requireAny(op, "discovery.sync.run", "discovery.tools.import");
      this.dataScopeService.requireAssetsAssignable(op.getId(), defaultProjectAssetId, defaultAppSystemId, defaultAppSubsystemId);
      String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
      String hint = !name.endsWith(".sarif") && !name.endsWith(".sarif.json") ? name : "sarif";
      return this.discoverySyncService
         .importFile(
            toolInstanceCode,
            file.getBytes(),
            hint,
            taskName,
            defaultProjectAssetId,
            defaultAppSystemId,
            defaultAppSubsystemId,
            defaultAppSystemVersionId,
            defaultAppSubsystemVersionId,
            op.getId()
         );
   }

   @PostMapping(
      value = {"/open/webhook/{toolInstanceCode}"},
      consumes = {"application/json"}
   )
   public SyncPullResponseDto webhook(@PathVariable String toolInstanceCode, @RequestBody byte[] body, HttpServletRequest request) {
      Map<String, String> headers = new LinkedHashMap<>();
      Enumeration<String> names = request.getHeaderNames();

      while (names != null && names.hasMoreElements()) {
         String n = names.nextElement();
         headers.put(n, request.getHeader(n));
      }

      Long projectId = parseLongHeader(request.getHeader("X-Default-Project-Id"));
      Long systemId = parseLongHeader(request.getHeader("X-Default-App-System-Id"));
      Long subsystemId = parseLongHeader(request.getHeader("X-Default-App-Subsystem-Id"));
      return this.discoverySyncService.ingestWebhook(toolInstanceCode, headers, body, projectId, systemId, subsystemId);
   }

   private static Long parseLongHeader(String v) {
      if (v != null && !v.isBlank()) {
         try {
            return Long.parseLong(v.trim());
         } catch (NumberFormatException var2) {
            return null;
         }
      } else {
         return null;
      }
   }

   @Generated
   public ToolSyncController(
      final ToolTypeRepository toolTypeRepository,
      final SourceTypeRepository sourceTypeRepository,
      final DiscoverySyncService discoverySyncService,
      final SonarScanOrchestrator sonarScanOrchestrator,
      final ToolInstanceService toolInstanceService,
      final ScannerPackageService scannerPackageService,
      final MenuPermissionService menuPermissionService,
      final CurrentUserResolver currentUserResolver,
      final DataScopeService dataScopeService
   ) {
      this.toolTypeRepository = toolTypeRepository;
      this.sourceTypeRepository = sourceTypeRepository;
      this.discoverySyncService = discoverySyncService;
      this.sonarScanOrchestrator = sonarScanOrchestrator;
      this.toolInstanceService = toolInstanceService;
      this.scannerPackageService = scannerPackageService;
      this.menuPermissionService = menuPermissionService;
      this.currentUserResolver = currentUserResolver;
      this.dataScopeService = dataScopeService;
   }
}
