package com.vuln.platform.service;

import com.vuln.platform.discovery.AdapterRegistry;
import com.vuln.platform.discovery.DependencyTrackAdapter;
import com.vuln.platform.discovery.ToolAdapter;
import com.vuln.platform.domain.AppSubsystem;
import com.vuln.platform.domain.AppSubsystemVersion;
import com.vuln.platform.domain.AppSystemVersion;
import com.vuln.platform.domain.RawFinding;
import com.vuln.platform.domain.ScanTask;
import com.vuln.platform.domain.ScopeType;
import com.vuln.platform.domain.ToolInstance;
import com.vuln.platform.domain.ToolType;
import com.vuln.platform.repository.AppSubsystemRepository;
import com.vuln.platform.repository.RawFindingRepository;
import com.vuln.platform.repository.ScanTaskRepository;
import com.vuln.platform.repository.ToolInstanceRepository;
import com.vuln.platform.repository.ToolTypeRepository;
import com.vuln.platform.util.SeverityLevels;
import com.vuln.platform.web.dto.IngestBatchResultDto;
import com.vuln.platform.web.dto.NormalizedFindingDto;
import com.vuln.platform.web.dto.SyncPreviewResponseDto;
import com.vuln.platform.web.dto.SyncPullRequestDto;
import com.vuln.platform.web.dto.SyncPullResponseDto;
import jakarta.annotation.PostConstruct;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.Generated;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DiscoverySyncService {
   private final ToolInstanceRepository toolInstanceRepository;
   private final ToolTypeRepository toolTypeRepository;
   private final ScanTaskRepository scanTaskRepository;
   private final RawFindingRepository rawFindingRepository;
   private final AdapterRegistry adapterRegistry;
   private final CleansingService cleansingService;
   private final IngestService ingestService;
   private final ToolProjectAssetResolver toolProjectAssetResolver;
   private final AssetVersionService assetVersionService;
   private final AppSubsystemRepository appSubsystemRepository;
   private final PlatformTransactionManager transactionManager;
   private final ProfileStatsAggregationService profileStatsAggregationService;
   private TransactionTemplate requiresNewTx;

   @PostConstruct
   void initTx() {
      this.requiresNewTx = new TransactionTemplate(this.transactionManager);
      this.requiresNewTx.setPropagationBehavior(3);
   }

   @Transactional(
      readOnly = true
   )
   public SyncPreviewResponseDto preview(SyncPullRequestDto request, int limit) {
      int max = Math.min(Math.max(limit, 1), 50);
      ToolInstance instance = this.toolInstanceRepository
         .findByCode(request.getToolInstanceCode())
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "tool instance not found"));
      ToolType toolType = (ToolType)this.toolTypeRepository
         .findById(instance.getToolTypeId())
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "tool type missing"));
      instance = this.prepareInstance(instance, toolType, request);
      if (instance.getCleansingProfileId() == null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "cleansing profile not bound");
      } else {
         ToolAdapter adapter = this.adapterRegistry.require(toolType.getAdapterCode());
         boolean hasSupplied = request.getPayloads() != null && !request.getPayloads().isEmpty();
         if (!hasSupplied) {
            adapter.validateConnection(instance);
         }

         ToolAdapter.PullResult pull = adapter.pull(instance, request.getPayloads());
         List<Map<String, Object>> samples = new ArrayList<>();
         int n = 0;

         for (Map<String, Object> payload : pull.payloads()) {
            if (n >= max) {
               break;
            }

            NormalizedFindingDto dto = this.cleansingService.cleanse(instance.getCleansingProfileId(), instance.getCode(), payload);
            this.enrichFromPayload(dto, payload);
            this.toolProjectAssetResolver
               .resolve(dto, payload, instance, request.getDefaultProjectAssetId(), request.getDefaultAppSystemId(), request.getDefaultAppSubsystemId());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("raw", payload);
            Map<String, Object> mapped = new LinkedHashMap<>();
            mapped.put("externalId", dto.getExternalId());
            mapped.put("title", dto.getTitle());
            mapped.put("severityLevel", dto.getSeverityLevel());
            mapped.put("vendorVulnId", dto.getVendorVulnId());
            mapped.put("vulnType", dto.getVulnType());
            mapped.put("location", dto.getLocation());
            mapped.put("projectAssetId", dto.getProjectAssetId());
            mapped.put("appSystemId", dto.getAppSystemId());
            mapped.put("appSubsystemId", dto.getAppSubsystemId());
            row.put("mapped", mapped);
            samples.add(row);
            n++;
         }

         return SyncPreviewResponseDto.builder().totalPulled(pull.payloads().size()).previewCount(samples.size()).samples(samples).build();
      }
   }

   @Transactional
   public SyncPullResponseDto sync(SyncPullRequestDto request) {
      return this.sync(request, null);
   }

   @Transactional
   public SyncPullResponseDto sync(SyncPullRequestDto request, Long createdByUserId) {
      ToolInstance instance = this.toolInstanceRepository
         .findByCode(request.getToolInstanceCode())
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "tool instance not found"));
      ToolType toolType = (ToolType)this.toolTypeRepository
         .findById(instance.getToolTypeId())
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "tool type missing"));
      instance = this.prepareInstance(instance, toolType, request);
      if (instance.getCleansingProfileId() == null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "cleansing profile not bound");
      } else {
         ToolAdapter adapter = this.adapterRegistry.require(toolType.getAdapterCode());
         boolean hasSupplied = request.getPayloads() != null && !request.getPayloads().isEmpty();
         if (!hasSupplied) {
            adapter.validateConnection(instance);
         }

         ToolAdapter.PullResult pull = adapter.pull(instance, request.getPayloads());
         return this.ingestPull(
            instance,
            toolType,
            pull,
            request.getTaskName(),
            request.getDefaultProjectAssetId(),
            request.getDefaultAppSystemId(),
            request.getDefaultAppSubsystemId(),
            request.getDefaultAppSystemVersionId(),
            request.getDefaultAppSubsystemVersionId(),
            createdByUserId,
            null
         );
      }
   }

   @Transactional
   public SyncPullResponseDto syncWithBom(SyncPullRequestDto request, byte[] bom, String filename, Long createdByUserId, Long existingTaskId) {
      ToolInstance instance = this.toolInstanceRepository
         .findByCode(request.getToolInstanceCode())
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "tool instance not found"));
      ToolType toolType = (ToolType)this.toolTypeRepository
         .findById(instance.getToolTypeId())
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "tool type missing"));
      if (!"dependency-track".equalsIgnoreCase(toolType.getAdapterCode())) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "只有 Dependency-Track 实例可以上传 SBOM");
      } else {
         instance = this.prepareInstance(instance, toolType, request);
         if (instance.getCleansingProfileId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "cleansing profile not bound");
         } else if (this.adapterRegistry.require(toolType.getAdapterCode()) instanceof DependencyTrackAdapter dependencyTrack) {
            dependencyTrack.uploadBom(instance, bom, filename);
            ToolAdapter.PullResult pull = dependencyTrack.pull(instance, null);
            ScanTask existing = null;
            if (existingTaskId != null) {
               existing = (ScanTask)this.scanTaskRepository
                  .findById(existingTaskId)
                  .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "scan task not found"));
            }

            return this.ingestPull(
               instance,
               toolType,
               pull,
               request.getTaskName(),
               request.getDefaultProjectAssetId(),
               request.getDefaultAppSystemId(),
               request.getDefaultAppSubsystemId(),
               request.getDefaultAppSystemVersionId(),
               request.getDefaultAppSubsystemVersionId(),
               existing == null ? createdByUserId : existing.getCreatedBy(),
               existing
            );
         } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "只有 Dependency-Track 实例可以上传 SBOM");
         }
      }
   }

   @Transactional
   public SyncPullResponseDto pullIntoExistingTask(Long scanTaskId, SyncPullRequestDto request) {
      ScanTask existing = (ScanTask)this.scanTaskRepository
         .findById(scanTaskId)
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "scan task not found"));
      ToolInstance instance = this.toolInstanceRepository
         .findByCode(request.getToolInstanceCode())
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "tool instance not found"));
      ToolType toolType = (ToolType)this.toolTypeRepository
         .findById(instance.getToolTypeId())
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "tool type missing"));
      instance = this.prepareInstance(instance, toolType, request);
      instance.setSyncCursor(null);
      if (instance.getCleansingProfileId() == null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "cleansing profile not bound");
      } else {
         ToolAdapter adapter = this.adapterRegistry.require(toolType.getAdapterCode());
         adapter.validateConnection(instance);
         ToolAdapter.PullResult pull = adapter.pull(instance, request.getPayloads());
         return this.ingestPull(
            instance,
            toolType,
            pull,
            existing.getName(),
            request.getDefaultProjectAssetId(),
            request.getDefaultAppSystemId(),
            request.getDefaultAppSubsystemId(),
            request.getDefaultAppSystemVersionId(),
            request.getDefaultAppSubsystemVersionId(),
            existing.getCreatedBy(),
            existing
         );
      }
   }

   @Transactional
   public SyncPullResponseDto importFile(
      String toolInstanceCode,
      byte[] content,
      String formatHint,
      String taskName,
      Long defaultProjectAssetId,
      Long defaultAppSystemId,
      Long defaultAppSubsystemId,
      Long createdByUserId
   ) {
      return this.importFile(
         toolInstanceCode, content, formatHint, taskName, defaultProjectAssetId, defaultAppSystemId, defaultAppSubsystemId, null, null, createdByUserId
      );
   }

   @Transactional
   public SyncPullResponseDto importFile(
      String toolInstanceCode,
      byte[] content,
      String formatHint,
      String taskName,
      Long defaultProjectAssetId,
      Long defaultAppSystemId,
      Long defaultAppSubsystemId,
      Long defaultAppSystemVersionId,
      Long defaultAppSubsystemVersionId,
      Long createdByUserId
   ) {
      ToolInstance instance = this.toolInstanceRepository
         .findByCode(toolInstanceCode)
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "tool instance not found"));
      ToolType toolType = (ToolType)this.toolTypeRepository
         .findById(instance.getToolTypeId())
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "tool type missing"));
      if (instance.getCleansingProfileId() == null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "cleansing profile not bound");
      } else {
         ToolAdapter adapter = this.adapterRegistry.require(toolType.getAdapterCode());

         ToolAdapter.PullResult pull;
         try {
            pull = adapter.parseFile(instance, content, formatHint);
         } catch (UnsupportedOperationException var16) {
            throw new ResponseStatusException(
               HttpStatus.BAD_REQUEST, var16.getMessage() != null && !var16.getMessage().isBlank() ? var16.getMessage() : "该工具不支持文件导入"
            );
         }

         return this.ingestPull(
            instance,
            toolType,
            pull,
            taskName != null ? taskName : "file-import-" + instance.getCode(),
            defaultProjectAssetId,
            defaultAppSystemId,
            defaultAppSubsystemId,
            defaultAppSystemVersionId,
            defaultAppSubsystemVersionId,
            createdByUserId,
            null
         );
      }
   }

   @Transactional
   public SyncPullResponseDto ingestWebhook(
      String toolInstanceCode, Map<String, String> headers, byte[] body, Long defaultProjectAssetId, Long defaultAppSystemId, Long defaultAppSubsystemId
   ) {
      ToolInstance instance = this.toolInstanceRepository
         .findByCode(toolInstanceCode)
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "tool instance not found"));
      ToolType toolType = (ToolType)this.toolTypeRepository
         .findById(instance.getToolTypeId())
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "tool type missing"));
      if (instance.getCleansingProfileId() == null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "cleansing profile not bound");
      } else {
         ToolAdapter adapter = this.adapterRegistry.require(toolType.getAdapterCode());
         ToolAdapter.PullResult pull = adapter.parseWebhook(instance, headers, body);
         return this.ingestPull(
            instance, toolType, pull, "webhook-" + instance.getCode(), defaultProjectAssetId, defaultAppSystemId, defaultAppSubsystemId, null, null, null, null
         );
      }
   }

   @Transactional
   public SyncPullResponseDto ingestNormalizedBatch(
      String toolInstanceCode,
      String taskName,
      List<NormalizedFindingDto> findings,
      Long defaultProjectAssetId,
      Long defaultAppSystemId,
      Long defaultAppSubsystemId
   ) {
      return this.ingestNormalizedBatch(
         toolInstanceCode, taskName, findings, defaultProjectAssetId, defaultAppSystemId, defaultAppSubsystemId, null, null, null
      );
   }

   @Transactional
   public SyncPullResponseDto ingestNormalizedBatch(
      String toolInstanceCode,
      String taskName,
      List<NormalizedFindingDto> findings,
      Long defaultProjectAssetId,
      Long defaultAppSystemId,
      Long defaultAppSubsystemId,
      Long createdByUserId
   ) {
      return this.ingestNormalizedBatch(
         toolInstanceCode, taskName, findings, defaultProjectAssetId, defaultAppSystemId, defaultAppSubsystemId, null, null, createdByUserId
      );
   }

   @Transactional
   public SyncPullResponseDto ingestNormalizedBatch(
      String toolInstanceCode,
      String taskName,
      List<NormalizedFindingDto> findings,
      Long defaultProjectAssetId,
      Long defaultAppSystemId,
      Long defaultAppSubsystemId,
      Long defaultAppSystemVersionId,
      Long defaultAppSubsystemVersionId,
      Long createdByUserId
   ) {
      ToolInstance instance = this.toolInstanceRepository
         .findByCode(toolInstanceCode)
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "tool instance not found"));
      OffsetDateTime now = OffsetDateTime.now();
      ScanTask task = new ScanTask();
      task.setName(taskName != null ? taskName : "open-batch-" + instance.getCode());
      task.setToolInstanceId(instance.getCode());
      task.setStatus("RUNNING");
      task.setStartedAt(now);
      task.setCreatedAt(now);
      this.applyTaskScope(
         task, createdByUserId, defaultProjectAssetId, defaultAppSystemId, defaultAppSubsystemId, defaultAppSystemVersionId, defaultAppSubsystemVersionId
      );
      task = (ScanTask)this.scanTaskRepository.save(task);

      try {
         List<NormalizedFindingDto> prepared = new ArrayList<>();

         for (NormalizedFindingDto dto : findings) {
            if (dto.getToolInstanceId() == null || dto.getToolInstanceId().isBlank()) {
               dto.setToolInstanceId(instance.getCode());
            }

            if (dto.getProjectAssetId() == null) {
               dto.setProjectAssetId(defaultProjectAssetId);
            }

            if (dto.getAppSystemId() == null) {
               dto.setAppSystemId(defaultAppSystemId);
            }

            if (dto.getAppSubsystemId() == null) {
               dto.setAppSubsystemId(defaultAppSubsystemId);
            }

            if (dto.getSeverityLevel() != null) {
               dto.setSeverityLevel(SeverityLevels.normalize(dto.getSeverityLevel()));
            }

            prepared.add(dto);
         }

         IngestBatchResultDto ingest = this.ingestService.ingestFindings(task.getId(), prepared);
         task.setStatus("COMPLETED");
         task.setErrorMessage(null);
         task.setFinishedAt(OffsetDateTime.now());
         this.scanTaskRepository.save(task);
         instance.setLastSyncedAt(OffsetDateTime.now());
         instance.setUpdatedAt(OffsetDateTime.now());
         this.toolInstanceRepository.save(instance);
         this.refreshProfileStats(prepared, defaultProjectAssetId, defaultAppSystemId, defaultAppSubsystemId);
         return SyncPullResponseDto.builder()
            .scanTaskId(task.getId())
            .syncJobId(ingest.getSyncJobId())
            .rawUpserted(prepared.size())
            .inserted(ingest.getInserted())
            .updated(ingest.getUpdated())
            .skipped(ingest.getSkipped())
            .rejected(ingest.getRejected())
            .autoClosed(ingest.getAutoClosed())
            .gateResult(ingest.getGateResult())
            .gateReason(ingest.getGateReason())
            .build();
      } catch (RuntimeException var16) {
         this.markTaskFailed(task.getId(), var16);
         throw var16;
      }
   }

   private SyncPullResponseDto ingestPull(
      ToolInstance instance,
      ToolType toolType,
      ToolAdapter.PullResult pull,
      String taskName,
      Long defaultProjectAssetId,
      Long defaultAppSystemId,
      Long defaultAppSubsystemId,
      Long defaultAppSystemVersionId,
      Long defaultAppSubsystemVersionId,
      Long createdByUserId,
      ScanTask existingTask
   ) {
      OffsetDateTime now = OffsetDateTime.now();
      ScanTask task;
      if (existingTask != null) {
         if (existingTask.getStartedAt() == null) {
            existingTask.setStartedAt(now);
         }

         existingTask.setStatus("RUNNING");
         this.applyTaskScope(
            existingTask,
            createdByUserId,
            defaultProjectAssetId,
            defaultAppSystemId,
            defaultAppSubsystemId,
            defaultAppSystemVersionId,
            defaultAppSubsystemVersionId
         );
         task = (ScanTask)this.scanTaskRepository.save(existingTask);
      } else {
         task = new ScanTask();
         task.setName(taskName != null ? taskName : "sync-" + instance.getCode() + "-" + now.toEpochSecond());
         task.setToolInstanceId(instance.getCode());
         task.setStatus("RUNNING");
         task.setStartedAt(now);
         task.setCreatedAt(now);
         this.applyTaskScope(
            task, createdByUserId, defaultProjectAssetId, defaultAppSystemId, defaultAppSubsystemId, defaultAppSystemVersionId, defaultAppSubsystemVersionId
         );
         task = (ScanTask)this.scanTaskRepository.save(task);
      }

      try {
         List<NormalizedFindingDto> normalized = new ArrayList<>();
         int rawUpserted = 0;

         for (Map<String, Object> payload : pull.payloads()) {
            Object keyObj = payload.get("key");
            if (keyObj == null) {
               keyObj = payload.get("externalId");
            }

            if (keyObj != null) {
               String externalId = String.valueOf(keyObj);
               RawFinding raw = this.rawFindingRepository.findByToolInstanceIdAndExternalId(instance.getCode(), externalId).orElseGet(RawFinding::new);
               raw.setToolInstanceId(instance.getCode());
               raw.setExternalId(externalId);
               raw.setPayload(payload);
               raw.setScanTaskId(task.getId());
               raw.setCreatedAt(raw.getCreatedAt() == null ? now : raw.getCreatedAt());
               raw = (RawFinding)this.rawFindingRepository.save(raw);
               rawUpserted++;
               NormalizedFindingDto dto = this.cleansingService.cleanse(instance.getCleansingProfileId(), instance.getCode(), payload);
               this.enrichFromPayload(dto, payload);
               if (dto.getRawFindingId() == null) {
                  dto.setRawFindingId("raw-" + raw.getId());
               }

               this.toolProjectAssetResolver.resolve(dto, payload, instance, defaultProjectAssetId, defaultAppSystemId, defaultAppSubsystemId);
               normalized.add(dto);
            }
         }

         IngestBatchResultDto ingest = this.ingestService.ingestFindings(task.getId(), normalized);
         task.setStatus("COMPLETED");
         task.setErrorMessage(null);
         task.setFinishedAt(OffsetDateTime.now());
         this.scanTaskRepository.save(task);
         this.toolInstanceRepository.findById(instance.getId()).ifPresent(db -> {
            if (pull.cursor() != null && !pull.cursor().isBlank()) {
               db.setSyncCursor(pull.cursor());
            }

            db.setLastSyncedAt(OffsetDateTime.now());
            db.setUpdatedAt(OffsetDateTime.now());
            this.toolInstanceRepository.save(db);
         });
         this.refreshProfileStats(normalized, defaultProjectAssetId, defaultAppSystemId, defaultAppSubsystemId);
         return SyncPullResponseDto.builder()
            .scanTaskId(task.getId())
            .syncJobId(ingest.getSyncJobId())
            .rawUpserted(rawUpserted)
            .inserted(ingest.getInserted())
            .updated(ingest.getUpdated())
            .skipped(ingest.getSkipped())
            .rejected(ingest.getRejected())
            .autoClosed(ingest.getAutoClosed())
            .gateResult(ingest.getGateResult())
            .gateReason(ingest.getGateReason())
            .build();
      } catch (RuntimeException var22) {
         this.markTaskFailed(task.getId(), var22);
         throw var22;
      }
   }

   @Transactional
   public SyncPullResponseDto rerunDependencyTrack(Long taskId) {
      ScanTask task = (ScanTask)this.scanTaskRepository
         .findById(taskId)
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "scan task not found"));
      String status = task.getStatus() == null ? "" : task.getStatus().toUpperCase(Locale.ROOT);
      if ("RUNNING".equals(status)) {
         throw new ResponseStatusException(HttpStatus.CONFLICT, "任务正在执行，请勿重复提交");
      } else if (task.getToolInstanceId() != null && !task.getToolInstanceId().isBlank()) {
         SyncPullRequestDto request = new SyncPullRequestDto();
         request.setToolInstanceCode(task.getToolInstanceId());
         request.setTaskName(task.getName());
         request.setDefaultProjectAssetId(task.getProjectAssetId());
         request.setDefaultAppSystemId(task.getAppSystemId());
         request.setDefaultAppSubsystemId(task.getAppSubsystemId());
         request.setDefaultAppSystemVersionId(task.getAppSystemVersionId());
         request.setDefaultAppSubsystemVersionId(task.getAppSubsystemVersionId());
         return this.pullIntoExistingTask(taskId, request);
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "任务未绑定工具实例");
      }
   }

   public boolean isDependencyTrackTask(Long taskId) {
      ScanTask task = (ScanTask)this.scanTaskRepository.findById(taskId).orElse(null);
      return task != null && task.getToolInstanceId() != null
         ? this.toolInstanceRepository
            .findByCode(task.getToolInstanceId())
            .flatMap(instance -> this.toolTypeRepository.findById(instance.getToolTypeId()))
            .map(type -> "dependency-track".equalsIgnoreCase(type.getAdapterCode()))
            .orElse(false)
         : false;
   }

   private ToolInstance prepareInstance(ToolInstance base, ToolType toolType, SyncPullRequestDto request) {
      ToolInstance instance = applyTaskConfig(base, request.getTaskConfig());
      if (toolType == null || !"dependency-track".equalsIgnoreCase(toolType.getAdapterCode())) {
         return instance;
      } else if (request.getPayloads() != null && !request.getPayloads().isEmpty()) {
         return instance == base ? copyInstance(base, authOf(base)) : instance;
      } else if (request.getDefaultAppSubsystemId() == null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择系统模块");
      } else {
         AppSubsystem subsystem = (AppSubsystem)this.appSubsystemRepository
            .findById(request.getDefaultAppSubsystemId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "系统模块不存在"));
         if (subsystem.getName() != null && !subsystem.getName().isBlank() && subsystem.getCode() != null && !subsystem.getCode().isBlank()) {
            AppSubsystemVersion version = this.assetVersionService.resolveSubsystemVersion(subsystem.getId(), request.getDefaultAppSubsystemVersionId());
            if (version != null && version.getVersion() != null && !version.getVersion().isBlank()) {
               Map<String, Object> auth = new LinkedHashMap<>();
               if (instance.getAuthConfig() != null) {
                  auth.putAll(instance.getAuthConfig());
               }

               auth.put("dtProjectName", subsystem.getName().trim() + "（" + subsystem.getCode().trim() + "）");
               auth.put("dtProjectVersion", version.getVersion().trim());
               auth.put("dtModuleCode", subsystem.getCode().trim());
               if (request.getDefaultProjectAssetId() != null) {
                  auth.put("projectAssetId", request.getDefaultProjectAssetId());
               }

               Long systemId = request.getDefaultAppSystemId() != null ? request.getDefaultAppSystemId() : subsystem.getAppSystemId();
               if (systemId != null) {
                  auth.put("appSystemId", systemId);
               }

               auth.put("appSubsystemId", subsystem.getId());
               return copyInstance(instance, auth);
            } else {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请为系统模块维护版本");
            }
         } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "系统模块缺少名称或编码");
         }
      }
   }

   private static Map<String, Object> authOf(ToolInstance instance) {
      Map<String, Object> auth = new LinkedHashMap<>();
      if (instance.getAuthConfig() != null) {
         auth.putAll(instance.getAuthConfig());
      }

      return auth;
   }

   private static ToolInstance applyTaskConfig(ToolInstance base, Map<String, Object> taskConfig) {
      if (taskConfig != null && !taskConfig.isEmpty()) {
         Map<String, Object> auth = new LinkedHashMap<>();
         if (base.getAuthConfig() != null) {
            auth.putAll(base.getAuthConfig());
         }

         String sonarKey = configStr(taskConfig, "sonarProjectKey", "projectKey");
         Object projectKeysObj = taskConfig.get("projectKeys");
         if (sonarKey != null) {
            auth.put("projectKeys", List.of(sonarKey));
         } else if (projectKeysObj instanceof List<?> list && !list.isEmpty()) {
            auth.put("projectKeys", list.stream().map(String::valueOf).toList());
         } else if (projectKeysObj instanceof String s && !s.isBlank()) {
            auth.put("projectKeys", List.of(s.trim()));
         }

         String repositoryUrl = configStr(taskConfig, "repositoryUrl", "repoUrl", "repository");
         if (repositoryUrl != null) {
            auth.put("repositoryUrl", repositoryUrl);
            if (!auth.containsKey("projectKeys") && !looksLikeVcsUrl(repositoryUrl)) {
               auth.put("projectKeys", List.of(repositoryUrl));
            }
         }

         String branch = configStr(taskConfig, "branch");
         if (branch != null) {
            auth.put("branch", branch);
         }

         String username = configStr(taskConfig, "username", "account", "user");
         if (username != null) {
            auth.put("username", username);
         }

         String password = configStr(taskConfig, "password");
         if (password != null) {
            auth.put("password", password);
            Object token = auth.get("token");
            if (token == null || String.valueOf(token).isBlank() || "demo".equalsIgnoreCase(String.valueOf(token))) {
               auth.put("token", password);
            }

            auth.remove("demo");
         }

         return copyInstance(base, auth);
      } else {
         return base;
      }
   }

   private static ToolInstance copyInstance(ToolInstance base, Map<String, Object> auth) {
      ToolInstance copy = new ToolInstance();
      copy.setId(base.getId());
      copy.setCode(base.getCode());
      copy.setName(base.getName());
      copy.setToolTypeId(base.getToolTypeId());
      copy.setBaseUrl(base.getBaseUrl());
      copy.setAuthConfig(auth);
      copy.setCleansingProfileId(base.getCleansingProfileId());
      copy.setStatus(base.getStatus());
      copy.setIntegrationMethod(base.getIntegrationMethod());
      copy.setSyncCursor(base.getSyncCursor());
      copy.setLastSyncedAt(base.getLastSyncedAt());
      copy.setCreatedAt(base.getCreatedAt());
      copy.setUpdatedAt(base.getUpdatedAt());
      return copy;
   }

   private static boolean looksLikeVcsUrl(String url) {
      String u = url.toLowerCase(Locale.ROOT);
      return u.startsWith("http://")
         || u.startsWith("https://")
         || u.startsWith("git@")
         || u.startsWith("ssh://")
         || u.startsWith("svn://")
         || u.endsWith(".git");
   }

   private static String configStr(Map<String, Object> cfg, String... keys) {
      for (String key : keys) {
         Object v = cfg.get(key);
         if (v != null) {
            String s = String.valueOf(v).trim();
            if (!s.isEmpty()) {
               return s;
            }
         }
      }

      return null;
   }

   private void applyTaskScope(
      ScanTask task, Long createdByUserId, Long projectAssetId, Long appSystemId, Long appSubsystemId, Long appSystemVersionId, Long appSubsystemVersionId
   ) {
      if (createdByUserId != null) {
         task.setCreatedBy(createdByUserId);
         task.markHandledBy(createdByUserId);
      }

      if (projectAssetId != null) {
         task.setProjectAssetId(projectAssetId);
      }

      if (appSystemId != null) {
         task.setAppSystemId(appSystemId);
      }

      if (appSubsystemId != null) {
         task.setAppSubsystemId(appSubsystemId);
      }

      if (appSystemId != null) {
         AppSystemVersion sv = this.assetVersionService.resolveSystemVersion(appSystemId, appSystemVersionId);
         if (sv != null) {
            task.setAppSystemVersionId(sv.getId());
            task.setAppSystemVersion(sv.getVersion());
         }
      }

      if (appSubsystemId != null) {
         AppSubsystemVersion ssv = this.assetVersionService.resolveSubsystemVersion(appSubsystemId, appSubsystemVersionId);
         if (ssv != null) {
            task.setAppSubsystemVersionId(ssv.getId());
            task.setAppSubsystemVersion(ssv.getVersion());
         }
      }
   }

   private void markTaskFailed(Long taskId, Throwable e) {
      String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
      if (msg.length() > 4000) {
         msg = msg.substring(0, 4000);
      }

      String errorMsg = msg;
      this.requiresNewTx.executeWithoutResult(status -> this.scanTaskRepository.findById(taskId).ifPresent(task -> {
         task.setStatus("FAILED");
         task.setErrorMessage(errorMsg);
         task.setFinishedAt(OffsetDateTime.now());
         this.scanTaskRepository.save(task);
      }));
   }

   private void refreshProfileStats(List<NormalizedFindingDto> findings, Long defaultProjectAssetId, Long defaultAppSystemId, Long defaultAppSubsystemId) {
      try {
         Set<Long> projects = new LinkedHashSet<>();
         Set<Long> systems = new LinkedHashSet<>();
         Set<Long> subsystems = new LinkedHashSet<>();
         if (defaultProjectAssetId != null) {
            projects.add(defaultProjectAssetId);
         }

         if (defaultAppSystemId != null) {
            systems.add(defaultAppSystemId);
         }

         if (defaultAppSubsystemId != null) {
            subsystems.add(defaultAppSubsystemId);
         }

         if (findings != null) {
            for (NormalizedFindingDto f : findings) {
               if (f.getProjectAssetId() != null) {
                  projects.add(f.getProjectAssetId());
               }

               if (f.getAppSystemId() != null) {
                  systems.add(f.getAppSystemId());
               }

               if (f.getAppSubsystemId() != null) {
                  subsystems.add(f.getAppSubsystemId());
               }
            }
         }

         for (Long id : projects) {
            this.profileStatsAggregationService.refreshScope(ScopeType.PROJECT, id, true);
         }

         for (Long id : systems) {
            this.profileStatsAggregationService.refreshScope(ScopeType.APP_SYSTEM, id, true);
         }

         for (Long id : subsystems) {
            this.profileStatsAggregationService.refreshScope(ScopeType.APP_SUBSYSTEM, id, true);
         }
      } catch (Exception var10) {
      }
   }

   private void enrichFromPayload(NormalizedFindingDto dto, Map<String, Object> payload) {
      if (blankToNull(dto.getSourceTypeCode()) == null) {
         String sourceType = configStr(payload, "sourceTypeCode", "sourceType", "source_type", "来源类型");
         if (sourceType != null) {
            dto.setSourceTypeCode(sourceType);
         }
      }

      if (dto.getCveId() == null && payload.get("cveId") != null) {
         dto.setCveId(String.valueOf(payload.get("cveId")));
      }

      if (dto.getComponentName() == null && payload.get("componentName") != null) {
         dto.setComponentName(String.valueOf(payload.get("componentName")));
      }

      if (dto.getAffectedVersionRange() == null && payload.get("affectedVersionRange") != null) {
         dto.setAffectedVersionRange(String.valueOf(payload.get("affectedVersionRange")));
      }

      if (dto.getFixedVersion() == null && payload.get("fixedVersion") != null) {
         dto.setFixedVersion(String.valueOf(payload.get("fixedVersion")));
      }

      if (dto.getFingerprint() == null && payload.get("fingerprint") != null) {
         dto.setFingerprint(String.valueOf(payload.get("fingerprint")));
      }
   }

   private static String blankToNull(String s) {
      return s != null && !s.isBlank() ? s.trim() : null;
   }

   @Generated
   public DiscoverySyncService(
      final ToolInstanceRepository toolInstanceRepository,
      final ToolTypeRepository toolTypeRepository,
      final ScanTaskRepository scanTaskRepository,
      final RawFindingRepository rawFindingRepository,
      final AdapterRegistry adapterRegistry,
      final CleansingService cleansingService,
      final IngestService ingestService,
      final ToolProjectAssetResolver toolProjectAssetResolver,
      final AssetVersionService assetVersionService,
      final AppSubsystemRepository appSubsystemRepository,
      final PlatformTransactionManager transactionManager,
      final ProfileStatsAggregationService profileStatsAggregationService
   ) {
      this.toolInstanceRepository = toolInstanceRepository;
      this.toolTypeRepository = toolTypeRepository;
      this.scanTaskRepository = scanTaskRepository;
      this.rawFindingRepository = rawFindingRepository;
      this.adapterRegistry = adapterRegistry;
      this.cleansingService = cleansingService;
      this.ingestService = ingestService;
      this.toolProjectAssetResolver = toolProjectAssetResolver;
      this.assetVersionService = assetVersionService;
      this.appSubsystemRepository = appSubsystemRepository;
      this.transactionManager = transactionManager;
      this.profileStatsAggregationService = profileStatsAggregationService;
   }
}
