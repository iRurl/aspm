package com.vuln.platform.web;

import com.vuln.platform.domain.AppSubsystem;
import com.vuln.platform.domain.AppSystem;
import com.vuln.platform.domain.OrgUnit;
import com.vuln.platform.domain.ProjectAppSystem;
import com.vuln.platform.domain.ProjectAsset;
import com.vuln.platform.domain.SysUser;
import com.vuln.platform.repository.AppSubsystemRepository;
import com.vuln.platform.repository.AppSystemRepository;
import com.vuln.platform.repository.OrgUnitRepository;
import com.vuln.platform.repository.ProjectAppSystemRepository;
import com.vuln.platform.repository.ProjectAssetRepository;
import com.vuln.platform.repository.SysUserRepository;
import com.vuln.platform.service.AssetVersionService;
import com.vuln.platform.service.DataScopeService;
import com.vuln.platform.service.ExcelImportService;
import com.vuln.platform.service.MenuPermissionService;
import com.vuln.platform.service.OpLogService;
import com.vuln.platform.service.VptService;
import com.vuln.platform.util.UserLabels;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.Generated;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.ResponseEntity.BodyBuilder;
import org.springframework.transaction.annotation.Transactional;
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
@RequestMapping({"/api/v1/assets"})
public class AssetController {
   private final ProjectAssetRepository projectAssetRepository;
   private final AppSystemRepository appSystemRepository;
   private final AppSubsystemRepository appSubsystemRepository;
   private final ProjectAppSystemRepository projectAppSystemRepository;
   private final OrgUnitRepository orgUnitRepository;
   private final SysUserRepository sysUserRepository;
   private final ExcelImportService excelImportService;
   private final AssetVersionService assetVersionService;
   private final MenuPermissionService menuPermissionService;
   private final CurrentUserResolver currentUserResolver;
   private final DataScopeService dataScopeService;
   private final OpLogService opLogService;
   private final VptService vptService;

   @GetMapping({"/projects"})
   @Transactional(
      readOnly = true
   )
   public List<Map<String, Object>> projects(HttpServletRequest request) {
      DataScopeService.EffectiveScope scope = this.dataScopeService.resolveForUser(this.currentUserResolver.resolve(request).getId());
      List<ProjectAsset> list = this.projectAssetRepository.findAll();
      if (!scope.all()) {
         list = list.stream().filter(p -> scope.projectIds().contains(p.getId())).toList();
      }

      Map<Long, String> orgNames = this.orgNameMap();
      Map<Long, String> userNames = this.userNameMap();
      Map<Long, List<Long>> links = this.projectAppSystemRepository
         .findAll()
         .stream()
         .collect(Collectors.groupingBy(ProjectAppSystem::getProjectId, Collectors.mapping(ProjectAppSystem::getAppSystemId, Collectors.toList())));
      return list.stream().map(p -> toProjectView(p, orgNames, userNames, links.getOrDefault(p.getId(), List.of()))).toList();
   }

   @PostMapping({"/projects"})
   @Transactional
   public Map<String, Object> createProject(@RequestBody AssetController.ProjectUpsertBody body, HttpServletRequest request) {
      this.menuPermissionService.requireAny(this.currentUserResolver.resolve(request), "asset.projects.create");
      require(body.getCode(), "code");
      require(body.getName(), "name");
      if (this.projectAssetRepository.findByCode(body.getCode().trim()).isPresent()) {
         throw new ResponseStatusException(HttpStatus.CONFLICT, "project code exists");
      } else {
         OffsetDateTime now = OffsetDateTime.now();
         ProjectAsset p = new ProjectAsset();
         this.applyProject(p, body, true);
         p.setCreatedAt(now);
         p.setUpdatedAt(now);
         ProjectAsset saved = (ProjectAsset)this.projectAssetRepository.save(p);
         this.replaceProjectSystems(saved.getId(), body.getAppSystemIds());
         return this.projectView(saved);
      }
   }

   @PutMapping({"/projects/{id}"})
   @Transactional
   public Map<String, Object> updateProject(@PathVariable Long id, @RequestBody AssetController.ProjectUpsertBody body, HttpServletRequest request) {
      this.menuPermissionService.requireAny(this.currentUserResolver.resolve(request), "asset.projects.edit");
      ProjectAsset p = (ProjectAsset)this.projectAssetRepository
         .findById(id)
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "project not found"));
      this.applyProject(p, body, false);
      p.setUpdatedAt(OffsetDateTime.now());
      ProjectAsset saved = (ProjectAsset)this.projectAssetRepository.save(p);
      if (body.getAppSystemIds() != null) {
         this.replaceProjectSystems(saved.getId(), body.getAppSystemIds());
      }

      return this.projectView(saved);
   }

   @GetMapping({"/app-systems"})
   @Transactional(
      readOnly = true
   )
   public List<Map<String, Object>> appSystems(HttpServletRequest request) {
      DataScopeService.EffectiveScope scope = this.dataScopeService.resolveForUser(this.currentUserResolver.resolve(request).getId());
      List<AppSystem> list = this.appSystemRepository.findAll();
      if (!scope.all()) {
         list = list.stream().filter(s -> scope.appSystemIds().contains(s.getId())).toList();
      }

      Map<Long, String> orgNames = this.orgNameMap();
      Map<Long, String> userNames = this.userNameMap();
      Map<Long, Long> subCounts = new HashMap<>();

      for (AppSubsystem sub : this.appSubsystemRepository.findAll()) {
         subCounts.merge(sub.getAppSystemId(), 1L, Long::sum);
      }

      Map<Long, List<Map<String, Object>>> versionsBySystem = this.assetVersionService.systemVersionsBySystemIds(list.stream().map(AppSystem::getId).toList());
      return list.stream().map(s -> {
         Map<String, Object> view = toSystemView(s, orgNames, userNames, subCounts.getOrDefault(s.getId(), 0L));
         AssetVersionService.putLatestFields(view, versionsBySystem.getOrDefault(s.getId(), List.of()));
         return view;
      }).toList();
   }

   @PostMapping({"/app-systems"})
   @Transactional
   public Map<String, Object> createSystem(@RequestBody AssetController.SystemUpsertBody body, HttpServletRequest request) {
      this.menuPermissionService.requireAny(this.currentUserResolver.resolve(request), "asset.app-systems.create");
      require(body.getCode(), "code");
      require(body.getName(), "name");
      if (this.appSystemRepository.findByCode(body.getCode().trim()).isPresent()) {
         throw new ResponseStatusException(HttpStatus.CONFLICT, "app system code exists");
      } else {
         OffsetDateTime now = OffsetDateTime.now();
         AppSystem s = new AppSystem();
         this.applySystem(s, body, true);
         s.setCreatedAt(now);
         s.setUpdatedAt(now);
         AppSystem saved = (AppSystem)this.appSystemRepository.save(s);
         this.ensureInitialSystemVersion(saved.getId(), this.currentUserResolver.resolve(request).getId());
         return this.systemView(saved);
      }
   }

   @PutMapping({"/app-systems/{id}"})
   @Transactional
   public Map<String, Object> updateSystem(@PathVariable Long id, @RequestBody AssetController.SystemUpsertBody body, HttpServletRequest request) {
      this.menuPermissionService.requireAny(this.currentUserResolver.resolve(request), "asset.app-systems.edit");
      AppSystem s = (AppSystem)this.appSystemRepository
         .findById(id)
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "app system not found"));
      Boolean oldFacing = s.getInternetFacing();
      String oldCert = s.getCertLevel();
      this.applySystem(s, body, false);
      s.setUpdatedAt(OffsetDateTime.now());
      AppSystem saved = (AppSystem)this.appSystemRepository.save(s);
      if (!Objects.equals(oldFacing, saved.getInternetFacing()) || !Objects.equals(oldCert, saved.getCertLevel())) {
         this.vptService.submitQuietly("SYSTEM", saved.getId());
      }

      return this.systemView(saved);
   }

   @GetMapping({"/app-subsystems"})
   @Transactional(
      readOnly = true
   )
   public List<Map<String, Object>> appSubsystems(HttpServletRequest request) {
      DataScopeService.EffectiveScope scope = this.dataScopeService.resolveForUser(this.currentUserResolver.resolve(request).getId());
      List<AppSubsystem> list = this.appSubsystemRepository.findAll();
      if (!scope.all()) {
         list = list.stream().filter(s -> scope.appSubsystemIds().contains(s.getId())).toList();
      }

      Map<Long, String> userNames = this.userNameMap();
      Map<Long, String> orgNames = this.orgNameMap();
      Map<Long, AppSystem> systems = this.appSystemRepository.findAll().stream().collect(Collectors.toMap(AppSystem::getId, Function.identity()));
      Map<Long, List<Map<String, Object>>> versionsBySub = this.assetVersionService
         .subsystemVersionsBySubsystemIds(list.stream().map(AppSubsystem::getId).toList());
      return list.stream().map(sub -> {
         Map<String, Object> view = toSubsystemView(sub, systems, orgNames, userNames);
         AssetVersionService.putLatestFields(view, versionsBySub.getOrDefault(sub.getId(), List.of()));
         return view;
      }).toList();
   }

   @PostMapping({"/app-subsystems"})
   @Transactional
   public Map<String, Object> createSubsystem(@RequestBody AssetController.SubsystemUpsertBody body, HttpServletRequest request) {
      this.menuPermissionService.requireAny(this.currentUserResolver.resolve(request), "asset.app-subsystems.create");
      require(body.getCode(), "code");
      require(body.getName(), "name");
      if (body.getAppSystemId() == null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "appSystemId required");
      } else if (!this.appSystemRepository.existsById(body.getAppSystemId())) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "app system not found");
      } else if (this.appSubsystemRepository.findByCode(body.getCode().trim()).isPresent()) {
         throw new ResponseStatusException(HttpStatus.CONFLICT, "subsystem code exists");
      } else {
         OffsetDateTime now = OffsetDateTime.now();
         AppSubsystem sub = new AppSubsystem();
         this.applySubsystem(sub, body, true);
         sub.setCreatedAt(now);
         sub.setUpdatedAt(now);
         AppSubsystem saved = (AppSubsystem)this.appSubsystemRepository.save(sub);
         this.ensureInitialSubsystemVersion(saved.getId(), this.currentUserResolver.resolve(request).getId());
         return this.subsystemView(saved);
      }
   }

   @PutMapping({"/app-subsystems/{id}"})
   @Transactional
   public Map<String, Object> updateSubsystem(@PathVariable Long id, @RequestBody AssetController.SubsystemUpsertBody body, HttpServletRequest request) {
      this.menuPermissionService.requireAny(this.currentUserResolver.resolve(request), "asset.app-subsystems.edit");
      AppSubsystem sub = (AppSubsystem)this.appSubsystemRepository
         .findById(id)
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "subsystem not found"));
      Boolean oldFacing = sub.getInternetFacing();
      this.applySubsystem(sub, body, false);
      sub.setUpdatedAt(OffsetDateTime.now());
      AppSubsystem saved = (AppSubsystem)this.appSubsystemRepository.save(sub);
      if (!Objects.equals(oldFacing, saved.getInternetFacing())) {
         this.vptService.submitQuietly("SUBSYSTEM", saved.getId());
      }

      return this.subsystemView(saved);
   }

   @GetMapping({"/app-systems/{id}/versions"})
   @Transactional(
      readOnly = true
   )
   public List<Map<String, Object>> listSystemVersions(@PathVariable Long id, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "asset.app-systems");
      return this.assetVersionService.listSystemVersions(id);
   }

   @PostMapping({"/app-systems/{id}/versions"})
   @Transactional
   public Map<String, Object> createSystemVersion(@PathVariable Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.requireSystemVersionWrite(op, id);
      return this.assetVersionService.createSystemVersion(id, body, op.getId());
   }

   @PutMapping({"/app-systems/{id}/versions/{versionId}"})
   @Transactional
   public Map<String, Object> updateSystemVersion(
      @PathVariable Long id, @PathVariable Long versionId, @RequestBody Map<String, Object> body, HttpServletRequest request
   ) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.requireSystemVersionWrite(op, id);
      return this.assetVersionService.updateSystemVersion(id, versionId, body);
   }

   @DeleteMapping({"/app-systems/{id}/versions/{versionId}"})
   @Transactional
   public void deleteSystemVersion(@PathVariable Long id, @PathVariable Long versionId, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.requireSystemVersionWrite(op, id);
      this.assetVersionService.deleteSystemVersion(id, versionId);
   }

   @PostMapping({"/app-systems/{id}/versions/{versionId}/set-latest"})
   @Transactional
   public Map<String, Object> setSystemLatest(@PathVariable Long id, @PathVariable Long versionId, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.requireSystemVersionWrite(op, id);
      return this.assetVersionService.setSystemLatest(id, versionId);
   }

   @GetMapping({"/app-subsystems/{id}/versions"})
   @Transactional(
      readOnly = true
   )
   public List<Map<String, Object>> listSubsystemVersions(@PathVariable Long id, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "asset.app-subsystems");
      return this.assetVersionService.listSubsystemVersions(id);
   }

   @PostMapping({"/app-subsystems/{id}/versions"})
   @Transactional
   public Map<String, Object> createSubsystemVersion(@PathVariable Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.requireSubsystemVersionWrite(op, id);
      return this.assetVersionService.createSubsystemVersion(id, body, op.getId());
   }

   @PutMapping({"/app-subsystems/{id}/versions/{versionId}"})
   @Transactional
   public Map<String, Object> updateSubsystemVersion(
      @PathVariable Long id, @PathVariable Long versionId, @RequestBody Map<String, Object> body, HttpServletRequest request
   ) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.requireSubsystemVersionWrite(op, id);
      return this.assetVersionService.updateSubsystemVersion(id, versionId, body);
   }

   @DeleteMapping({"/app-subsystems/{id}/versions/{versionId}"})
   @Transactional
   public void deleteSubsystemVersion(@PathVariable Long id, @PathVariable Long versionId, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.requireSubsystemVersionWrite(op, id);
      this.assetVersionService.deleteSubsystemVersion(id, versionId);
   }

   @PostMapping({"/app-subsystems/{id}/versions/{versionId}/set-latest"})
   @Transactional
   public Map<String, Object> setSubsystemLatest(@PathVariable Long id, @PathVariable Long versionId, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.requireSubsystemVersionWrite(op, id);
      return this.assetVersionService.setSubsystemLatest(id, versionId);
   }

   @GetMapping({"/projects/import-template"})
   public ResponseEntity<byte[]> projectImportTemplate() {
      return xlsx(this.excelImportService.buildProjectTemplate(), "project-import-template.xlsx");
   }

   @PostMapping(
      value = {"/projects/import"},
      consumes = {"multipart/form-data"}
   )
   public Map<String, Object> importProjects(@RequestParam("file") MultipartFile file, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "asset.projects.import");
      ExcelImportService.ImportResult result = this.excelImportService.importProjects(file);
      this.opLogService
         .info(
            "ASSET", "IMPORT_PROJECT", "导入项目资产", "success=" + result.success() + ", skipped=" + result.skipped() + ", failed=" + result.failed(), op, request
         );
      return importResultMap(result);
   }

   @GetMapping({"/app-systems/import-template"})
   public ResponseEntity<byte[]> appSystemImportTemplate() {
      return xlsx(this.excelImportService.buildAppSystemTemplate(), "app-system-import-template.xlsx");
   }

   @PostMapping(
      value = {"/app-systems/import"},
      consumes = {"multipart/form-data"}
   )
   public Map<String, Object> importAppSystems(@RequestParam("file") MultipartFile file, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "asset.app-systems.import");
      ExcelImportService.ImportResult result = this.excelImportService.importAppSystems(file);
      this.opLogService
         .info(
            "ASSET",
            "IMPORT_APP_SYSTEM",
            "导入应用系统",
            "success=" + result.success() + ", skipped=" + result.skipped() + ", failed=" + result.failed(),
            op,
            request
         );
      return importResultMap(result);
   }

   @GetMapping({"/app-subsystems/import-template"})
   public ResponseEntity<byte[]> appSubsystemImportTemplate() {
      return xlsx(this.excelImportService.buildAppSubsystemTemplate(), "app-subsystem-import-template.xlsx");
   }

   @PostMapping(
      value = {"/app-subsystems/import"},
      consumes = {"multipart/form-data"}
   )
   public Map<String, Object> importAppSubsystems(@RequestParam("file") MultipartFile file, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "asset.app-subsystems.import");
      ExcelImportService.ImportResult result = this.excelImportService.importAppSubsystems(file);
      this.opLogService
         .info(
            "ASSET",
            "IMPORT_APP_SUBSYSTEM",
            "导入系统模块",
            "success=" + result.success() + ", skipped=" + result.skipped() + ", failed=" + result.failed(),
            op,
            request
         );
      return importResultMap(result);
   }

   private static ResponseEntity<byte[]> xlsx(byte[] bytes, String filename) {
      return ((BodyBuilder)ResponseEntity.ok().header("Content-Disposition", new String[]{"attachment; filename=\"" + filename + "\""}))
         .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
         .body(bytes);
   }

   private static Map<String, Object> importResultMap(ExcelImportService.ImportResult result) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("success", result.success());
      m.put("skipped", result.skipped());
      m.put("failed", result.failed());
      m.put("errors", result.errors());
      return m;
   }

   private void applyProject(ProjectAsset p, AssetController.ProjectUpsertBody body, boolean creating) {
      if (creating) {
         p.setCode(body.getCode().trim());
         p.setStatus(body.getStatus() != null && !body.getStatus().isBlank() ? body.getStatus().trim() : "进行中");
      } else if (body.getStatus() != null) {
         p.setStatus(blankToNull(body.getStatus()));
      }

      if (body.getName() != null && !body.getName().isBlank()) {
         p.setName(body.getName().trim());
      }

      if (body.getCategory() != null) {
         p.setCategory(blankToNull(body.getCategory()));
      }

      if (body.getPhase() != null) {
         p.setPhase(blankToNull(body.getPhase()));
      }

      if (body.getBuildMethod() != null) {
         p.setBuildMethod(blankToNull(body.getBuildMethod()));
      }

      p.setStartDate(body.getStartDate());
      p.setEndDate(body.getEndDate());
      if (body.getDescription() != null) {
         p.setDescription(blankToNull(body.getDescription()));
      }

      p.setOwnerDeptId(body.getOwnerDeptId());
      p.setPmUserId(body.getPmUserId());
      p.setTechManagerUserId(body.getTechManagerUserId());
      p.setBizManagerUserId(body.getBizManagerUserId());
      if (p.getStartDate() != null && p.getEndDate() != null && p.getEndDate().isBefore(p.getStartDate())) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "结束时间不能早于开始时间");
      }
   }

   private void applySystem(AppSystem s, AssetController.SystemUpsertBody body, boolean creating) {
      if (creating) {
         s.setCode(body.getCode().trim());
         s.setStatus(body.getStatus() != null && !body.getStatus().isBlank() ? body.getStatus().trim() : "活跃");
      } else if (body.getStatus() != null) {
         s.setStatus(blankToNull(body.getStatus()));
      }

      if (body.getName() != null && !body.getName().isBlank()) {
         s.setName(body.getName().trim());
      }

      if (body.getSystemType() != null) {
         s.setSystemType(blankToNull(body.getSystemType()));
      }

      if (body.getDescription() != null) {
         s.setDescription(blankToNull(body.getDescription()));
      }

      Long bizDeptId = body.getBizDeptId() != null ? body.getBizDeptId() : body.getDeptId();
      s.setBizDeptId(bizDeptId);
      s.setDeptId(bizDeptId);
      s.setDevDeptId(body.getDevDeptId());
      s.setOwnerUserId(body.getOwnerUserId());
      s.setCertLevel(body.getCertLevel() == null ? null : blankToNull(body.getCertLevel()));
      s.setInternetFacing(body.getInternetFacing());
   }

   private void applySubsystem(AppSubsystem sub, AssetController.SubsystemUpsertBody body, boolean creating) {
      if (creating) {
         sub.setCode(body.getCode().trim());
         sub.setStatus(body.getStatus() != null && !body.getStatus().isBlank() ? body.getStatus().trim() : "活跃");
      } else if (body.getStatus() != null) {
         sub.setStatus(blankToNull(body.getStatus()));
      }

      if (body.getName() != null && !body.getName().isBlank()) {
         sub.setName(body.getName().trim());
      }

      if (body.getAppSystemId() != null) {
         if (!this.appSystemRepository.existsById(body.getAppSystemId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "app system not found");
         }

         sub.setAppSystemId(body.getAppSystemId());
      }

      if (body.getSubsystemType() != null) {
         sub.setSubsystemType(blankToNull(body.getSubsystemType()));
      }

      sub.setInternetFacing(body.getInternetFacing());
      sub.setOwnerUserId(body.getOwnerUserId());
      if (body.getAliasNames() != null) {
         sub.setAliasNames(blankToNull(body.getAliasNames()));
      }

      Long bizDeptId = body.getBizDeptId() != null ? body.getBizDeptId() : body.getDeptId();
      Long devDeptId = body.getDevDeptId();
      if (creating && bizDeptId == null && devDeptId == null && sub.getAppSystemId() != null) {
         AppSystem parent = (AppSystem)this.appSystemRepository.findById(sub.getAppSystemId()).orElse(null);
         if (parent != null) {
            bizDeptId = parent.getBizDeptId() != null ? parent.getBizDeptId() : parent.getDeptId();
            devDeptId = parent.getDevDeptId() != null ? parent.getDevDeptId() : parent.getDeptId();
         }
      }

      sub.setBizDeptId(bizDeptId);
      sub.setDevDeptId(devDeptId);
   }

   private void replaceProjectSystems(Long projectId, List<Long> appSystemIds) {
      this.projectAppSystemRepository.deleteByProjectId(projectId);
      if (appSystemIds != null && !appSystemIds.isEmpty()) {
         for (Long sysId : appSystemIds) {
            if (sysId != null) {
               if (!this.appSystemRepository.existsById(sysId)) {
                  throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "app system not found: " + sysId);
               }

               ProjectAppSystem link = new ProjectAppSystem();
               link.setProjectId(projectId);
               link.setAppSystemId(sysId);
               this.projectAppSystemRepository.save(link);
            }
         }
      }
   }

   private Map<String, Object> projectView(ProjectAsset p) {
      List<Long> ids = this.projectAppSystemRepository.findByProjectId(p.getId()).stream().map(ProjectAppSystem::getAppSystemId).toList();
      return toProjectView(p, this.orgNameMap(), this.userNameMap(), ids);
   }

   private Map<String, Object> systemView(AppSystem s) {
      Map<String, Object> view = toSystemView(s, this.orgNameMap(), this.userNameMap(), this.appSubsystemRepository.countByAppSystemId(s.getId()));
      AssetVersionService.putLatestFields(view, this.assetVersionService.listSystemVersions(s.getId()));
      return view;
   }

   private Map<String, Object> subsystemView(AppSubsystem sub) {
      Map<Long, AppSystem> systems = new HashMap<>();
      this.appSystemRepository.findById(sub.getAppSystemId()).ifPresent(sys -> systems.put(sys.getId(), sys));
      Map<String, Object> view = toSubsystemView(sub, systems, this.orgNameMap(), this.userNameMap());
      AssetVersionService.putLatestFields(view, this.assetVersionService.listSubsystemVersions(sub.getId()));
      return view;
   }

   private void requireSystemVersionWrite(SysUser op, Long systemId) {
      this.menuPermissionService.requireAny(op, "asset.app-systems");
      AppSystem sys = (AppSystem)this.appSystemRepository
         .findById(systemId)
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "system not found"));
      this.requireOwnerOrAdmin(op, sys.getOwnerUserId(), "仅该应用系统负责人或管理员可维护版本");
   }

   private void requireSubsystemVersionWrite(SysUser op, Long subsystemId) {
      this.menuPermissionService.requireAny(op, "asset.app-subsystems");
      AppSubsystem sub = (AppSubsystem)this.appSubsystemRepository
         .findById(subsystemId)
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "subsystem not found"));
      Long ownerId = sub.getOwnerUserId();
      if (ownerId == null && sub.getAppSystemId() != null) {
         ownerId = this.appSystemRepository.findById(sub.getAppSystemId()).map(AppSystem::getOwnerUserId).orElse(null);
      }

      Long systemOwnerId = sub.getAppSystemId() == null
         ? null
         : this.appSystemRepository.findById(sub.getAppSystemId()).map(AppSystem::getOwnerUserId).orElse(null);
      if (!this.menuPermissionService.isPlatformAdmin(op.getId())) {
         Long uid = op.getId();
         if (uid == null || !uid.equals(ownerId) && !uid.equals(systemOwnerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "仅该系统模块负责人、所属系统负责人或管理员可维护版本");
         }
      }
   }

   private void requireOwnerOrAdmin(SysUser op, Long ownerUserId, String message) {
      if (!this.menuPermissionService.isPlatformAdmin(op.getId())) {
         if (op.getId() == null || !op.getId().equals(ownerUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, message);
         }
      }
   }

   private void ensureInitialSystemVersion(Long systemId, Long createdBy) {
      if (this.assetVersionService.listSystemVersions(systemId).isEmpty()) {
         Map<String, Object> body = new LinkedHashMap<>();
         body.put("version", "1.0.0");
         body.put("remark", "初始版本");
         body.put("setLatest", true);
         this.assetVersionService.createSystemVersion(systemId, body, createdBy);
      }
   }

   private void ensureInitialSubsystemVersion(Long subsystemId, Long createdBy) {
      if (this.assetVersionService.listSubsystemVersions(subsystemId).isEmpty()) {
         Map<String, Object> body = new LinkedHashMap<>();
         body.put("version", "1.0.0");
         body.put("remark", "初始版本");
         body.put("setLatest", true);
         this.assetVersionService.createSubsystemVersion(subsystemId, body, createdBy);
      }
   }

   private static Map<String, Object> toProjectView(ProjectAsset p, Map<Long, String> orgNames, Map<Long, String> userNames, List<Long> appSystemIds) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", p.getId());
      m.put("code", p.getCode());
      m.put("name", p.getName());
      m.put("category", p.getCategory());
      m.put("status", p.getStatus());
      m.put("phase", p.getPhase());
      m.put("buildMethod", p.getBuildMethod());
      m.put("startDate", p.getStartDate());
      m.put("endDate", p.getEndDate());
      m.put("description", p.getDescription());
      m.put("ownerDeptId", p.getOwnerDeptId());
      m.put("ownerDeptName", nameOf(orgNames, p.getOwnerDeptId()));
      m.put("pmUserId", p.getPmUserId());
      m.put("pmName", nameOf(userNames, p.getPmUserId()));
      m.put("techManagerUserId", p.getTechManagerUserId());
      m.put("techManagerName", nameOf(userNames, p.getTechManagerUserId()));
      m.put("bizManagerUserId", p.getBizManagerUserId());
      m.put("bizManagerName", nameOf(userNames, p.getBizManagerUserId()));
      m.put("appSystemIds", appSystemIds);
      m.put("createdAt", p.getCreatedAt());
      m.put("updatedAt", p.getUpdatedAt());
      return m;
   }

   private static Map<String, Object> toSystemView(AppSystem s, Map<Long, String> orgNames, Map<Long, String> userNames, long subsystemCount) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", s.getId());
      m.put("code", s.getCode());
      m.put("name", s.getName());
      m.put("status", s.getStatus());
      m.put("systemType", s.getSystemType());
      m.put("description", s.getDescription());
      Long bizDeptId = s.getBizDeptId() != null ? s.getBizDeptId() : s.getDeptId();
      m.put("bizDeptId", bizDeptId);
      m.put("bizDeptName", nameOf(orgNames, bizDeptId));
      m.put("devDeptId", s.getDevDeptId());
      m.put("devDeptName", nameOf(orgNames, s.getDevDeptId()));
      m.put("deptId", bizDeptId);
      m.put("deptName", nameOf(orgNames, bizDeptId));
      m.put("ownerUserId", s.getOwnerUserId());
      m.put("ownerName", nameOf(userNames, s.getOwnerUserId()));
      m.put("certLevel", s.getCertLevel());
      m.put("internetFacing", s.getInternetFacing());
      m.put("subsystemCount", subsystemCount);
      m.put("createdAt", s.getCreatedAt());
      m.put("updatedAt", s.getUpdatedAt());
      return m;
   }

   private static Map<String, Object> toSubsystemView(AppSubsystem sub, Map<Long, AppSystem> systems, Map<Long, String> orgNames, Map<Long, String> userNames) {
      AppSystem parent = systems.get(sub.getAppSystemId());
      Long bizDeptId = sub.getBizDeptId();
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", sub.getId());
      m.put("code", sub.getCode());
      m.put("name", sub.getName());
      m.put("appSystemId", sub.getAppSystemId());
      m.put("appSystemName", parent == null ? null : parent.getName());
      m.put("appSystemCode", parent == null ? null : parent.getCode());
      m.put("bizDeptId", bizDeptId);
      m.put("bizDeptName", nameOf(orgNames, bizDeptId));
      m.put("devDeptId", sub.getDevDeptId());
      m.put("devDeptName", nameOf(orgNames, sub.getDevDeptId()));
      m.put("deptId", bizDeptId);
      m.put("deptName", nameOf(orgNames, bizDeptId));
      m.put("subsystemType", sub.getSubsystemType());
      m.put("status", sub.getStatus());
      m.put("ownerUserId", sub.getOwnerUserId());
      m.put("ownerName", nameOf(userNames, sub.getOwnerUserId()));
      m.put("aliasNames", sub.getAliasNames());
      m.put("internetFacing", sub.getInternetFacing());
      m.put("parentInternetFacing", parent == null ? null : parent.getInternetFacing());
      m.put("createdAt", sub.getCreatedAt());
      m.put("updatedAt", sub.getUpdatedAt());
      return m;
   }

   private Map<Long, String> orgNameMap() {
      return this.orgUnitRepository.findAll().stream().collect(Collectors.toMap(OrgUnit::getId, OrgUnit::getName, (a, b) -> a));
   }

   private Map<Long, String> userNameMap() {
      return this.sysUserRepository.findAll().stream().collect(Collectors.toMap(SysUser::getId, UserLabels::format, (a, b) -> a));
   }

   private static String nameOf(Map<Long, String> map, Long id) {
      return id == null ? null : map.get(id);
   }

   private static void require(String v, String field) {
      if (v == null || v.isBlank()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " required");
      }
   }

   private static String blankToNull(String v) {
      if (v == null) {
         return null;
      } else {
         String t = v.trim();
         return t.isEmpty() ? null : t;
      }
   }

   @Generated
   public AssetController(
      final ProjectAssetRepository projectAssetRepository,
      final AppSystemRepository appSystemRepository,
      final AppSubsystemRepository appSubsystemRepository,
      final ProjectAppSystemRepository projectAppSystemRepository,
      final OrgUnitRepository orgUnitRepository,
      final SysUserRepository sysUserRepository,
      final ExcelImportService excelImportService,
      final AssetVersionService assetVersionService,
      final MenuPermissionService menuPermissionService,
      final CurrentUserResolver currentUserResolver,
      final DataScopeService dataScopeService,
      final OpLogService opLogService,
      final VptService vptService
   ) {
      this.projectAssetRepository = projectAssetRepository;
      this.appSystemRepository = appSystemRepository;
      this.appSubsystemRepository = appSubsystemRepository;
      this.projectAppSystemRepository = projectAppSystemRepository;
      this.orgUnitRepository = orgUnitRepository;
      this.sysUserRepository = sysUserRepository;
      this.excelImportService = excelImportService;
      this.assetVersionService = assetVersionService;
      this.menuPermissionService = menuPermissionService;
      this.currentUserResolver = currentUserResolver;
      this.dataScopeService = dataScopeService;
      this.opLogService = opLogService;
      this.vptService = vptService;
   }

   public static class ProjectUpsertBody {
      private String code;
      private String name;
      private String category;
      private String status;
      private String phase;
      private String buildMethod;
      private LocalDate startDate;
      private LocalDate endDate;
      private String description;
      private Long ownerDeptId;
      private Long pmUserId;
      private Long techManagerUserId;
      private Long bizManagerUserId;
      private List<Long> appSystemIds;

      @Generated
      public String getCode() {
         return this.code;
      }

      @Generated
      public String getName() {
         return this.name;
      }

      @Generated
      public String getCategory() {
         return this.category;
      }

      @Generated
      public String getStatus() {
         return this.status;
      }

      @Generated
      public String getPhase() {
         return this.phase;
      }

      @Generated
      public String getBuildMethod() {
         return this.buildMethod;
      }

      @Generated
      public LocalDate getStartDate() {
         return this.startDate;
      }

      @Generated
      public LocalDate getEndDate() {
         return this.endDate;
      }

      @Generated
      public String getDescription() {
         return this.description;
      }

      @Generated
      public Long getOwnerDeptId() {
         return this.ownerDeptId;
      }

      @Generated
      public Long getPmUserId() {
         return this.pmUserId;
      }

      @Generated
      public Long getTechManagerUserId() {
         return this.techManagerUserId;
      }

      @Generated
      public Long getBizManagerUserId() {
         return this.bizManagerUserId;
      }

      @Generated
      public List<Long> getAppSystemIds() {
         return this.appSystemIds;
      }

      @Generated
      public void setCode(final String code) {
         this.code = code;
      }

      @Generated
      public void setName(final String name) {
         this.name = name;
      }

      @Generated
      public void setCategory(final String category) {
         this.category = category;
      }

      @Generated
      public void setStatus(final String status) {
         this.status = status;
      }

      @Generated
      public void setPhase(final String phase) {
         this.phase = phase;
      }

      @Generated
      public void setBuildMethod(final String buildMethod) {
         this.buildMethod = buildMethod;
      }

      @Generated
      public void setStartDate(final LocalDate startDate) {
         this.startDate = startDate;
      }

      @Generated
      public void setEndDate(final LocalDate endDate) {
         this.endDate = endDate;
      }

      @Generated
      public void setDescription(final String description) {
         this.description = description;
      }

      @Generated
      public void setOwnerDeptId(final Long ownerDeptId) {
         this.ownerDeptId = ownerDeptId;
      }

      @Generated
      public void setPmUserId(final Long pmUserId) {
         this.pmUserId = pmUserId;
      }

      @Generated
      public void setTechManagerUserId(final Long techManagerUserId) {
         this.techManagerUserId = techManagerUserId;
      }

      @Generated
      public void setBizManagerUserId(final Long bizManagerUserId) {
         this.bizManagerUserId = bizManagerUserId;
      }

      @Generated
      public void setAppSystemIds(final List<Long> appSystemIds) {
         this.appSystemIds = appSystemIds;
      }
   }

   public static class SubsystemUpsertBody {
      private String code;
      private String name;
      private Long appSystemId;
      private String subsystemType;
      private String status;
      private Long ownerUserId;
      private String aliasNames;
      private Long deptId;
      private Long bizDeptId;
      private Long devDeptId;
      private Boolean internetFacing;

      @Generated
      public String getCode() {
         return this.code;
      }

      @Generated
      public String getName() {
         return this.name;
      }

      @Generated
      public Long getAppSystemId() {
         return this.appSystemId;
      }

      @Generated
      public String getSubsystemType() {
         return this.subsystemType;
      }

      @Generated
      public String getStatus() {
         return this.status;
      }

      @Generated
      public Long getOwnerUserId() {
         return this.ownerUserId;
      }

      @Generated
      public String getAliasNames() {
         return this.aliasNames;
      }

      @Generated
      public Long getDeptId() {
         return this.deptId;
      }

      @Generated
      public Long getBizDeptId() {
         return this.bizDeptId;
      }

      @Generated
      public Long getDevDeptId() {
         return this.devDeptId;
      }

      @Generated
      public Boolean getInternetFacing() {
         return this.internetFacing;
      }

      @Generated
      public void setCode(final String code) {
         this.code = code;
      }

      @Generated
      public void setName(final String name) {
         this.name = name;
      }

      @Generated
      public void setAppSystemId(final Long appSystemId) {
         this.appSystemId = appSystemId;
      }

      @Generated
      public void setSubsystemType(final String subsystemType) {
         this.subsystemType = subsystemType;
      }

      @Generated
      public void setStatus(final String status) {
         this.status = status;
      }

      @Generated
      public void setOwnerUserId(final Long ownerUserId) {
         this.ownerUserId = ownerUserId;
      }

      @Generated
      public void setAliasNames(final String aliasNames) {
         this.aliasNames = aliasNames;
      }

      @Generated
      public void setDeptId(final Long deptId) {
         this.deptId = deptId;
      }

      @Generated
      public void setBizDeptId(final Long bizDeptId) {
         this.bizDeptId = bizDeptId;
      }

      @Generated
      public void setDevDeptId(final Long devDeptId) {
         this.devDeptId = devDeptId;
      }

      @Generated
      public void setInternetFacing(final Boolean internetFacing) {
         this.internetFacing = internetFacing;
      }
   }

   public static class SystemUpsertBody {
      private String code;
      private String name;
      private String status;
      private String systemType;
      private String description;
      private Long deptId;
      private Long bizDeptId;
      private Long devDeptId;
      private Long ownerUserId;
      private String certLevel;
      private Boolean internetFacing;

      @Generated
      public String getCode() {
         return this.code;
      }

      @Generated
      public String getName() {
         return this.name;
      }

      @Generated
      public String getStatus() {
         return this.status;
      }

      @Generated
      public String getSystemType() {
         return this.systemType;
      }

      @Generated
      public String getDescription() {
         return this.description;
      }

      @Generated
      public Long getDeptId() {
         return this.deptId;
      }

      @Generated
      public Long getBizDeptId() {
         return this.bizDeptId;
      }

      @Generated
      public Long getDevDeptId() {
         return this.devDeptId;
      }

      @Generated
      public Long getOwnerUserId() {
         return this.ownerUserId;
      }

      @Generated
      public String getCertLevel() {
         return this.certLevel;
      }

      @Generated
      public Boolean getInternetFacing() {
         return this.internetFacing;
      }

      @Generated
      public void setCode(final String code) {
         this.code = code;
      }

      @Generated
      public void setName(final String name) {
         this.name = name;
      }

      @Generated
      public void setStatus(final String status) {
         this.status = status;
      }

      @Generated
      public void setSystemType(final String systemType) {
         this.systemType = systemType;
      }

      @Generated
      public void setDescription(final String description) {
         this.description = description;
      }

      @Generated
      public void setDeptId(final Long deptId) {
         this.deptId = deptId;
      }

      @Generated
      public void setBizDeptId(final Long bizDeptId) {
         this.bizDeptId = bizDeptId;
      }

      @Generated
      public void setDevDeptId(final Long devDeptId) {
         this.devDeptId = devDeptId;
      }

      @Generated
      public void setOwnerUserId(final Long ownerUserId) {
         this.ownerUserId = ownerUserId;
      }

      @Generated
      public void setCertLevel(final String certLevel) {
         this.certLevel = certLevel;
      }

      @Generated
      public void setInternetFacing(final Boolean internetFacing) {
         this.internetFacing = internetFacing;
      }
   }
}
