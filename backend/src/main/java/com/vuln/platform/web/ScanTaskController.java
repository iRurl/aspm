package com.vuln.platform.web;

import com.vuln.platform.domain.SysUser;
import com.vuln.platform.service.DiscoverySyncService;
import com.vuln.platform.service.IngestService;
import com.vuln.platform.service.MenuPermissionService;
import com.vuln.platform.service.ScanCompareService;
import com.vuln.platform.service.ScanTaskService;
import com.vuln.platform.service.SonarScanOrchestrator;
import com.vuln.platform.web.dto.IngestBatchResultDto;
import com.vuln.platform.web.dto.NormalizedFindingDto;
import com.vuln.platform.web.dto.ScanCompareResponseDto;
import com.vuln.platform.web.dto.SyncPullResponseDto;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping({"/api/v1"})
public class ScanTaskController {
   private final IngestService ingestService;
   private final ScanCompareService scanCompareService;
   private final ScanTaskService scanTaskService;
   private final SonarScanOrchestrator sonarScanOrchestrator;
   private final DiscoverySyncService discoverySyncService;
   private final MenuPermissionService menuPermissionService;
   private final CurrentUserResolver currentUserResolver;

   @GetMapping({"/scan-tasks"})
   public Page<Map<String, Object>> listScanTasks(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) String keyword,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String toolInstanceId,
      @RequestParam(required = false) Long createdBy,
      @RequestParam(required = false) Long projectAssetId,
      @RequestParam(required = false) Long appSystemId,
      @RequestParam(required = false) Long appSubsystemId,
      @RequestParam(required = false) String createdFrom,
      @RequestParam(required = false) String createdTo,
      @RequestParam(required = false) String gateResult,
      @RequestParam(required = false) String gateFrom,
      @RequestParam(required = false) String gateTo,
      @RequestParam(defaultValue = "false") boolean postureScope,
      HttpServletRequest request
   ) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.tasks", "discovery.compare", "discovery.sync.run");
      return this.scanTaskService
         .search(
            keyword,
            status,
            toolInstanceId,
            createdBy,
            projectAssetId,
            appSystemId,
            appSubsystemId,
            createdFrom,
            createdTo,
            gateResult,
            gateFrom,
            gateTo,
            postureScope,
            page,
            size,
            op.getId()
         );
   }

   @GetMapping({"/scan-tasks/compare"})
   public ScanCompareResponseDto compare(
      @RequestParam Long base,
      @RequestParam Long target,
      @RequestParam(required = false) Long baseJob,
      @RequestParam(required = false) Long targetJob,
      @RequestParam(defaultValue = "both") String view,
      HttpServletRequest request
   ) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.compare", "discovery.tasks");
      this.scanTaskService.requireAccessible(base, op.getId());
      this.scanTaskService.requireAccessible(target, op.getId());
      return this.scanCompareService.compare(base, target, baseJob, targetJob, view);
   }

   @PostMapping({"/scan-tasks/batch-delete"})
   public Map<String, Object> batchDelete(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.tasks.delete", "discovery.tasks.sync");
      List<Long> ids = body.get("ids") instanceof List<?> list
         ? list.stream().map(o -> o instanceof Number n ? n.longValue() : Long.parseLong(String.valueOf(o))).toList()
         : List.of();
      return this.scanTaskService.deleteBatch(ids, op.getId());
   }

   @PostMapping({"/scan-tasks/draft"})
   public Map<String, Object> saveDraftScanTask(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.tasks.sync", "discovery.tasks.edit");
      return this.scanTaskService.saveDraft(body, op.getId());
   }

   @GetMapping({"/scan-tasks/{id}"})
   public Map<String, Object> getScanTask(@PathVariable Long id, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.tasks", "discovery.compare", "discovery.tasks.sync", "discovery.tasks.edit");
      return this.scanTaskService.get(id, op.getId());
   }

   @GetMapping({"/scan-tasks/{id}/detail"})
   public Map<String, Object> getScanTaskDetail(@PathVariable Long id, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.tasks", "discovery.compare", "discovery.sync.run", "discovery.tasks.sync");
      return this.scanTaskService.getDetail(id, op.getId());
   }

   @PutMapping({"/scan-tasks/{id}"})
   public Map<String, Object> updateScanTask(@PathVariable Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.tasks.edit", "discovery.tasks.sync");
      return this.scanTaskService.update(id, body, op.getId());
   }

   @PostMapping({"/scan-tasks/{id}/rerun"})
   public SyncPullResponseDto rerunScanTask(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.tasks.sync", "discovery.sync.run", "discovery.tasks.edit");
      this.scanTaskService.requireAccessible(id, op.getId());
      if (this.discoverySyncService.isDependencyTrackTask(id)) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Dependency-Track 执行必须上传 SBOM。不上传文件请使用重新拉取。");
      } else {
         return this.sonarScanOrchestrator.rerun(id, body, op.getId());
      }
   }

   @PostMapping({"/scan-tasks/{id}/sync-pull"})
   public SyncPullResponseDto syncPullScanTask(@PathVariable Long id, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.tasks.pull");
      this.scanTaskService.requireAccessible(id, op.getId());
      return this.discoverySyncService.isDependencyTrackTask(id)
         ? this.discoverySyncService.rerunDependencyTrack(id)
         : this.sonarScanOrchestrator.syncPullOnly(id, op.getId());
   }

   @DeleteMapping({"/scan-tasks/{id}"})
   public Map<String, Object> deleteScanTask(@PathVariable Long id, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.tasks.delete", "discovery.tasks.sync");
      this.scanTaskService.delete(id, op.getId());
      return Map.of("ok", true);
   }

   @PostMapping({"/scan-tasks/{taskId}/findings"})
   public IngestBatchResultDto ingestFindings(@PathVariable Long taskId, @Valid @RequestBody List<NormalizedFindingDto> findings, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "discovery.tasks.sync", "discovery.sync.run");
      this.scanTaskService.requireAccessible(taskId, op.getId());
      return this.ingestService.ingestFindings(taskId, findings);
   }

   @Generated
   public ScanTaskController(
      final IngestService ingestService,
      final ScanCompareService scanCompareService,
      final ScanTaskService scanTaskService,
      final SonarScanOrchestrator sonarScanOrchestrator,
      final DiscoverySyncService discoverySyncService,
      final MenuPermissionService menuPermissionService,
      final CurrentUserResolver currentUserResolver
   ) {
      this.ingestService = ingestService;
      this.scanCompareService = scanCompareService;
      this.scanTaskService = scanTaskService;
      this.sonarScanOrchestrator = sonarScanOrchestrator;
      this.discoverySyncService = discoverySyncService;
      this.menuPermissionService = menuPermissionService;
      this.currentUserResolver = currentUserResolver;
   }
}
