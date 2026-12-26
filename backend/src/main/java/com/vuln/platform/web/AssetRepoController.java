package com.vuln.platform.web;

import com.vuln.platform.domain.AppSubsystem;
import com.vuln.platform.domain.AppSystem;
import com.vuln.platform.domain.AssetRepo;
import com.vuln.platform.domain.SysUser;
import com.vuln.platform.repository.AppSubsystemRepository;
import com.vuln.platform.repository.AppSystemRepository;
import com.vuln.platform.repository.AssetRepoRepository;
import com.vuln.platform.service.DataScopeService;
import com.vuln.platform.service.ExcelImportService;
import com.vuln.platform.service.MenuPermissionService;
import com.vuln.platform.service.OpLogService;
import jakarta.servlet.http.HttpServletRequest;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
public class AssetRepoController {
   private static final String APP_SYSTEM = "APP_SYSTEM";
   private static final String APP_SUBSYSTEM = "APP_SUBSYSTEM";
   private final AssetRepoRepository assetRepoRepository;
   private final AppSystemRepository appSystemRepository;
   private final AppSubsystemRepository appSubsystemRepository;
   private final MenuPermissionService menuPermissionService;
   private final DataScopeService dataScopeService;
   private final CurrentUserResolver currentUserResolver;
   private final OpLogService opLogService;
   private final ExcelImportService excelImportService;

   @GetMapping({"/repos"})
   @Transactional(
      readOnly = true
   )
   public List<Map<String, Object>> listRepos(
      @RequestParam(required = false) String keyword,
      @RequestParam(required = false) String scopeType,
      @RequestParam(required = false) String repoType,
      HttpServletRequest request
   ) {
      this.requireAdmin(request);
      String kw = keyword == null ? "" : keyword.trim().toLowerCase();
      String scope = normalizeScopeFilter(scopeType);
      String kind = normalizeRepoFilter(repoType);
      Map<Long, AppSystem> systems = new LinkedHashMap<>();
      this.appSystemRepository.findAll().forEach(s -> systems.put(s.getId(), s));
      Map<Long, AppSubsystem> subsystems = new LinkedHashMap<>();
      this.appSubsystemRepository.findAll().forEach(s -> subsystems.put(s.getId(), s));
      return this.assetRepoRepository
         .findAll()
         .stream()
         .sorted((a, b) -> Long.compare(b.getId(), a.getId()))
         .filter(repo -> scope == null || scope.equals(repo.getScopeType()))
         .filter(repo -> kind == null || kind.equals(repo.getRepoType()))
         .map(repo -> this.toAdminView(repo, systems, subsystems))
         .filter(view -> kw.isEmpty() || matchesKeyword((Map<String, Object>)view, kw))
         .toList();
   }

   @GetMapping({"/repos/import-template"})
   public ResponseEntity<byte[]> repoImportTemplate(HttpServletRequest request) {
      this.requireAdmin(request);
      return ((BodyBuilder)ResponseEntity.ok().header("Content-Disposition", new String[]{"attachment; filename=\"asset-repo-import-template.xlsx\""}))
         .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
         .body(this.excelImportService.buildAssetRepoTemplate());
   }

   @PostMapping(
      value = {"/repos/import"},
      consumes = {"multipart/form-data"}
   )
   public Map<String, Object> importRepos(@RequestParam("file") MultipartFile file, HttpServletRequest request) {
      SysUser op = this.requireAdmin(request);
      ExcelImportService.ImportResult result = this.excelImportService.importAssetRepos(file, op);
      this.opLogService.info("ASSET", "IMPORT_ASSET_REPO", "导入仓库地址", "success=" + result.success() + ", failed=" + result.failed(), op, request);
      Map<String, Object> body = new LinkedHashMap<>();
      body.put("success", result.success());
      body.put("skipped", result.skipped());
      body.put("failed", result.failed());
      body.put("errors", result.errors());
      return body;
   }

   @GetMapping({"/app-systems/{id}/repos"})
   @Transactional(
      readOnly = true
   )
   public List<Map<String, Object>> listSystemRepos(@PathVariable Long id, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.requireRepoRead(op, "APP_SYSTEM", id);
      return this.assetRepoRepository.findByScopeTypeAndScopeIdOrderByIdAsc("APP_SYSTEM", id).stream().map(this::toView).toList();
   }

   @PostMapping({"/app-systems/{id}/repos"})
   @Transactional
   public Map<String, Object> createSystemRepo(@PathVariable Long id, @RequestBody AssetRepoController.RepoBody body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.requireAccess(op, "APP_SYSTEM", id);
      AssetRepo saved = this.create("APP_SYSTEM", id, body, op);
      this.opLogService.info("ASSET", "CREATE_ASSET_REPO", "新增应用系统仓库", summary(saved), op, request);
      return this.toView(saved);
   }

   @PutMapping({"/app-systems/{id}/repos/{repoId}"})
   @Transactional
   public Map<String, Object> updateSystemRepo(
      @PathVariable Long id, @PathVariable Long repoId, @RequestBody AssetRepoController.RepoBody body, HttpServletRequest request
   ) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.requireAccess(op, "APP_SYSTEM", id);
      AssetRepo saved = this.update("APP_SYSTEM", id, repoId, body, op);
      this.opLogService.info("ASSET", "UPDATE_ASSET_REPO", "修改应用系统仓库", summary(saved), op, request);
      return this.toView(saved);
   }

   @DeleteMapping({"/app-systems/{id}/repos/{repoId}"})
   @Transactional
   public void deleteSystemRepo(@PathVariable Long id, @PathVariable Long repoId, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.requireAccess(op, "APP_SYSTEM", id);
      AssetRepo repo = this.load("APP_SYSTEM", id, repoId);
      this.assetRepoRepository.delete(repo);
      this.opLogService.info("ASSET", "DELETE_ASSET_REPO", "删除应用系统仓库", summary(repo), op, request);
   }

   @GetMapping({"/app-subsystems/{id}/repos"})
   @Transactional(
      readOnly = true
   )
   public List<Map<String, Object>> listSubsystemRepos(@PathVariable Long id, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.requireRepoRead(op, "APP_SUBSYSTEM", id);
      return this.assetRepoRepository.findByScopeTypeAndScopeIdOrderByIdAsc("APP_SUBSYSTEM", id).stream().map(this::toView).toList();
   }

   @PostMapping({"/app-subsystems/{id}/repos"})
   @Transactional
   public Map<String, Object> createSubsystemRepo(@PathVariable Long id, @RequestBody AssetRepoController.RepoBody body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.requireAccess(op, "APP_SUBSYSTEM", id);
      AssetRepo saved = this.create("APP_SUBSYSTEM", id, body, op);
      this.opLogService.info("ASSET", "CREATE_ASSET_REPO", "新增系统模块仓库", summary(saved), op, request);
      return this.toView(saved);
   }

   @PutMapping({"/app-subsystems/{id}/repos/{repoId}"})
   @Transactional
   public Map<String, Object> updateSubsystemRepo(
      @PathVariable Long id, @PathVariable Long repoId, @RequestBody AssetRepoController.RepoBody body, HttpServletRequest request
   ) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.requireAccess(op, "APP_SUBSYSTEM", id);
      AssetRepo saved = this.update("APP_SUBSYSTEM", id, repoId, body, op);
      this.opLogService.info("ASSET", "UPDATE_ASSET_REPO", "修改系统模块仓库", summary(saved), op, request);
      return this.toView(saved);
   }

   @DeleteMapping({"/app-subsystems/{id}/repos/{repoId}"})
   @Transactional
   public void deleteSubsystemRepo(@PathVariable Long id, @PathVariable Long repoId, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.requireAccess(op, "APP_SUBSYSTEM", id);
      AssetRepo repo = this.load("APP_SUBSYSTEM", id, repoId);
      this.assetRepoRepository.delete(repo);
      this.opLogService.info("ASSET", "DELETE_ASSET_REPO", "删除系统模块仓库", summary(repo), op, request);
   }

   private AssetRepo create(String scopeType, Long scopeId, AssetRepoController.RepoBody body, SysUser op) {
      AssetRepo repo = new AssetRepo();
      repo.setScopeType(scopeType);
      repo.setScopeId(scopeId);
      this.apply(repo, body, true);
      OffsetDateTime now = OffsetDateTime.now();
      repo.setCreatedBy(op.getId());
      repo.setUpdatedBy(op.getId());
      repo.setCreatedAt(now);
      repo.setUpdatedAt(now);
      this.ensureUnique(repo, null);
      return (AssetRepo)this.assetRepoRepository.save(repo);
   }

   private AssetRepo update(String scopeType, Long scopeId, Long repoId, AssetRepoController.RepoBody body, SysUser op) {
      AssetRepo repo = this.load(scopeType, scopeId, repoId);
      this.apply(repo, body, false);
      repo.setUpdatedBy(op.getId());
      repo.setUpdatedAt(OffsetDateTime.now());
      this.ensureUnique(repo, repo.getId());
      return (AssetRepo)this.assetRepoRepository.save(repo);
   }

   private AssetRepo load(String scopeType, Long scopeId, Long repoId) {
      AssetRepo repo = (AssetRepo)this.assetRepoRepository.findById(repoId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "仓库不存在"));
      if (scopeType.equals(repo.getScopeType()) && scopeId.equals(repo.getScopeId())) {
         return repo;
      } else {
         throw new ResponseStatusException(HttpStatus.NOT_FOUND, "仓库不存在");
      }
   }

   private void apply(AssetRepo repo, AssetRepoController.RepoBody body, boolean creating) {
      String type = body.getRepoType() == null ? "" : body.getRepoType().trim().toUpperCase();
      if (!"GIT".equals(type) && !"SVN".equals(type)) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "仓库类型仅支持 Git 或 SVN");
      } else {
         String url = body.getRepoUrl() == null ? "" : body.getRepoUrl().trim();
         if (url.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请填写仓库地址");
         } else if (url.length() > 1024) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "仓库地址过长");
         } else {
            repo.setRepoType(type);
            repo.setRepoUrl(url);
            repo.setBranch(blankToNull(body.getBranch()));
            repo.setUsername(blankToNull(body.getUsername()));
            repo.setRemark(blankToNull(body.getRemark()));
            String password = body.getPassword();
            if (creating) {
               repo.setPassword(blankToNull(password));
            } else if (password != null && !password.isBlank()) {
               repo.setPassword(password.trim());
            }
         }
      }
   }

   private void ensureUnique(AssetRepo repo, Long ignoreId) {
      String branch = normalizeBranch(repo.getBranch());
      boolean dup = this.assetRepoRepository
         .findByScopeTypeAndScopeIdOrderByIdAsc(repo.getScopeType(), repo.getScopeId())
         .stream()
         .anyMatch(
            other -> (ignoreId == null || !ignoreId.equals(other.getId()))
               && repo.getRepoType().equals(other.getRepoType())
               && repo.getRepoUrl().equals(other.getRepoUrl())
               && branch.equals(normalizeBranch(other.getBranch()))
         );
      if (dup) {
         throw new ResponseStatusException(HttpStatus.CONFLICT, "相同类型、地址和分支的仓库已存在");
      }
   }

   private void requireRepoRead(SysUser op, String scopeType, Long scopeId) {
      if (!this.canMaintainRepo(op, scopeType, scopeId)) {
         if (!this.menuPermissionService.hasAny(op.getId(), "discovery.tasks.sync", "discovery.tasks.edit", "discovery.sync.run")) {
            this.requireAccess(op, scopeType, scopeId);
         } else {
            Long systemId = "APP_SYSTEM".equals(scopeType) ? scopeId : null;
            Long subsystemId = "APP_SUBSYSTEM".equals(scopeType) ? scopeId : null;
            if ("APP_SYSTEM".equals(scopeType) && !this.appSystemRepository.existsById(scopeId)) {
               throw new ResponseStatusException(HttpStatus.NOT_FOUND, "应用系统不存在");
            } else {
               if ("APP_SUBSYSTEM".equals(scopeType)) {
                  AppSubsystem sub = (AppSubsystem)this.appSubsystemRepository
                     .findById(scopeId)
                     .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "系统模块不存在"));
                  systemId = sub.getAppSystemId();
               }

               this.dataScopeService.requireAssetsAssignable(op.getId(), null, systemId, subsystemId);
            }
         }
      }
   }

   private boolean canMaintainRepo(SysUser op, String scopeType, Long scopeId) {
      try {
         this.requireAccess(op, scopeType, scopeId);
         return true;
      } catch (ResponseStatusException var5) {
         if (var5.getStatusCode().value() == HttpStatus.FORBIDDEN.value()) {
            return false;
         } else {
            throw var5;
         }
      }
   }

   private void requireAccess(SysUser op, String scopeType, Long scopeId) {
      if ("APP_SYSTEM".equals(scopeType)) {
         this.menuPermissionService.requireAny(op, "asset.app-systems");
         AppSystem sys = (AppSystem)this.appSystemRepository.findById(scopeId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "应用系统不存在"));
         if (!this.menuPermissionService.isPlatformAdmin(op.getId()) && !Objects.equals(op.getId(), sys.getOwnerUserId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "仅该应用系统负责人或管理员可查看和维护仓库");
         }
      } else if ("APP_SUBSYSTEM".equals(scopeType)) {
         this.menuPermissionService.requireAny(op, "asset.app-subsystems");
         AppSubsystem sub = (AppSubsystem)this.appSubsystemRepository
            .findById(scopeId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "系统模块不存在"));
         Long systemOwner = this.appSystemRepository.findById(sub.getAppSystemId()).map(AppSystem::getOwnerUserId).orElse(null);
         if (!this.menuPermissionService.isPlatformAdmin(op.getId())
            && !Objects.equals(op.getId(), sub.getOwnerUserId())
            && !Objects.equals(op.getId(), systemOwner)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "仅该系统模块负责人、所属系统负责人或管理员可查看和维护仓库");
         }
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不支持的资产范围");
      }
   }

   private SysUser requireAdmin(HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      if (!this.menuPermissionService.isPlatformAdmin(op.getId())) {
         throw new ResponseStatusException(HttpStatus.FORBIDDEN, "仅平台管理员可查询和导入全部仓库地址");
      } else {
         return op;
      }
   }

   private Map<String, Object> toAdminView(AssetRepo repo, Map<Long, AppSystem> systems, Map<Long, AppSubsystem> subsystems) {
      Map<String, Object> m = this.toView(repo);
      m.put("scopeType", repo.getScopeType());
      m.put("scopeId", repo.getScopeId());
      if ("APP_SYSTEM".equals(repo.getScopeType())) {
         AppSystem sys = systems.get(repo.getScopeId());
         m.put("scopeName", sys == null ? null : sys.getName());
         m.put("scopeCode", sys == null ? null : sys.getCode());
         m.put("appSystemName", sys == null ? null : sys.getName());
      } else if ("APP_SUBSYSTEM".equals(repo.getScopeType())) {
         AppSubsystem sub = subsystems.get(repo.getScopeId());
         m.put("scopeName", sub == null ? null : sub.getName());
         m.put("scopeCode", sub == null ? null : sub.getCode());
         AppSystem parent = sub == null ? null : systems.get(sub.getAppSystemId());
         m.put("appSystemName", parent == null ? null : parent.getName());
      }

      return m;
   }

   private static boolean matchesKeyword(Map<String, Object> view, String kw) {
      for (String key : List.of("repoUrl", "branch", "username", "remark", "scopeName", "scopeCode", "appSystemName")) {
         Object v = view.get(key);
         if (v != null && String.valueOf(v).toLowerCase().contains(kw)) {
            return true;
         }
      }

      return false;
   }

   private static String normalizeScopeFilter(String scopeType) {
      if (scopeType != null && !scopeType.isBlank()) {
         String v = scopeType.trim().toUpperCase();
         return !"APP_SYSTEM".equals(v) && !"APP_SUBSYSTEM".equals(v) ? null : v;
      } else {
         return null;
      }
   }

   private static String normalizeRepoFilter(String repoType) {
      if (repoType != null && !repoType.isBlank()) {
         String v = repoType.trim().toUpperCase();
         return !"GIT".equals(v) && !"SVN".equals(v) ? null : v;
      } else {
         return null;
      }
   }

   private Map<String, Object> toView(AssetRepo repo) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", repo.getId());
      m.put("repoType", repo.getRepoType());
      m.put("repoUrl", repo.getRepoUrl());
      m.put("branch", repo.getBranch());
      m.put("username", repo.getUsername());
      m.put("passwordSet", repo.getPassword() != null && !repo.getPassword().isBlank());
      m.put("remark", repo.getRemark());
      m.put("updatedAt", repo.getUpdatedAt());
      return m;
   }

   private static String summary(AssetRepo repo) {
      return repo.getScopeType()
         + "#"
         + repo.getScopeId()
         + " "
         + repo.getRepoType()
         + " "
         + repo.getRepoUrl()
         + (repo.getBranch() != null && !repo.getBranch().isBlank() ? " @" + repo.getBranch() : "");
   }

   private static String normalizeBranch(String branch) {
      return branch == null ? "" : branch.trim();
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
   public AssetRepoController(
      final AssetRepoRepository assetRepoRepository,
      final AppSystemRepository appSystemRepository,
      final AppSubsystemRepository appSubsystemRepository,
      final MenuPermissionService menuPermissionService,
      final DataScopeService dataScopeService,
      final CurrentUserResolver currentUserResolver,
      final OpLogService opLogService,
      final ExcelImportService excelImportService
   ) {
      this.assetRepoRepository = assetRepoRepository;
      this.appSystemRepository = appSystemRepository;
      this.appSubsystemRepository = appSubsystemRepository;
      this.menuPermissionService = menuPermissionService;
      this.dataScopeService = dataScopeService;
      this.currentUserResolver = currentUserResolver;
      this.opLogService = opLogService;
      this.excelImportService = excelImportService;
   }

   public static class RepoBody {
      private String repoType;
      private String repoUrl;
      private String branch;
      private String username;
      private String password;
      private String remark;

      @Generated
      public String getRepoType() {
         return this.repoType;
      }

      @Generated
      public String getRepoUrl() {
         return this.repoUrl;
      }

      @Generated
      public String getBranch() {
         return this.branch;
      }

      @Generated
      public String getUsername() {
         return this.username;
      }

      @Generated
      public String getPassword() {
         return this.password;
      }

      @Generated
      public String getRemark() {
         return this.remark;
      }

      @Generated
      public void setRepoType(final String repoType) {
         this.repoType = repoType;
      }

      @Generated
      public void setRepoUrl(final String repoUrl) {
         this.repoUrl = repoUrl;
      }

      @Generated
      public void setBranch(final String branch) {
         this.branch = branch;
      }

      @Generated
      public void setUsername(final String username) {
         this.username = username;
      }

      @Generated
      public void setPassword(final String password) {
         this.password = password;
      }

      @Generated
      public void setRemark(final String remark) {
         this.remark = remark;
      }
   }
}
