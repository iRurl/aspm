package com.vuln.platform.service;

import com.vuln.platform.discovery.SonarQubeAdapter;
import com.vuln.platform.discovery.ToolExchangeLogger;
import com.vuln.platform.domain.AppSubsystem;
import com.vuln.platform.domain.AppSubsystemVersion;
import com.vuln.platform.domain.AppSystem;
import com.vuln.platform.domain.AppSystemVersion;
import com.vuln.platform.domain.ScanTask;
import com.vuln.platform.domain.ToolInstance;
import com.vuln.platform.domain.ToolType;
import com.vuln.platform.repository.AppSubsystemRepository;
import com.vuln.platform.repository.AppSystemRepository;
import com.vuln.platform.repository.ScanTaskRepository;
import com.vuln.platform.repository.ToolInstanceRepository;
import com.vuln.platform.repository.ToolTypeRepository;
import com.vuln.platform.util.TaskRepoCreds;
import com.vuln.platform.web.dto.SyncPullRequestDto;
import com.vuln.platform.web.dto.SyncPullResponseDto;
import jakarta.annotation.PostConstruct;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.task.TaskExecutor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SonarScanOrchestrator {
   @Generated
   private static final Logger log = LoggerFactory.getLogger(SonarScanOrchestrator.class);
   private static final Pattern CE_TASK_ID = Pattern.compile("ceTaskId[=:]\\s*([A-Za-z0-9_-]+)");
   private static final Pattern CE_TASK_URL = Pattern.compile("/api/ce/task\\?id=([A-Za-z0-9_-]+)");
   private final ScanTaskRepository scanTaskRepository;
   private final ToolInstanceRepository toolInstanceRepository;
   private final ToolTypeRepository toolTypeRepository;
   private final AppSystemRepository appSystemRepository;
   private final AppSubsystemRepository appSubsystemRepository;
   private final ScannerPackageService scannerPackageService;
   private final DiscoverySyncService discoverySyncService;
   private final SonarQubeAdapter sonarQubeAdapter;
   private final AssetVersionService assetVersionService;
   private final PlatformTransactionManager transactionManager;
   private final TaskExecutor sonarScanExecutor;
   private final ToolExchangeLogger toolExchangeLogger;
   private TransactionTemplate tx;
   private final Semaphore scanSlots = new Semaphore(2);
   private final ConcurrentHashMap<Long, SonarScanOrchestrator.RepoCreds> credsByTask = new ConcurrentHashMap<>();
   @Value("${vuln.sonar.scan.ce-timeout-ms:1800000}")
   private long ceTimeoutMs;
   @Value("${vuln.sonar.scan.send-branch-name:false}")
   private boolean sendBranchName;

   public SonarScanOrchestrator(
      ScanTaskRepository scanTaskRepository,
      ToolInstanceRepository toolInstanceRepository,
      ToolTypeRepository toolTypeRepository,
      AppSystemRepository appSystemRepository,
      AppSubsystemRepository appSubsystemRepository,
      ScannerPackageService scannerPackageService,
      DiscoverySyncService discoverySyncService,
      SonarQubeAdapter sonarQubeAdapter,
      AssetVersionService assetVersionService,
      PlatformTransactionManager transactionManager,
      @Qualifier("sonarScanExecutor") TaskExecutor sonarScanExecutor,
      ToolExchangeLogger toolExchangeLogger
   ) {
      this.scanTaskRepository = scanTaskRepository;
      this.toolInstanceRepository = toolInstanceRepository;
      this.toolTypeRepository = toolTypeRepository;
      this.appSystemRepository = appSystemRepository;
      this.appSubsystemRepository = appSubsystemRepository;
      this.scannerPackageService = scannerPackageService;
      this.discoverySyncService = discoverySyncService;
      this.sonarQubeAdapter = sonarQubeAdapter;
      this.assetVersionService = assetVersionService;
      this.transactionManager = transactionManager;
      this.sonarScanExecutor = sonarScanExecutor;
      this.toolExchangeLogger = toolExchangeLogger;
   }

   @PostConstruct
   void init() {
      this.tx = new TransactionTemplate(this.transactionManager);
      this.tx.setPropagationBehavior(3);
   }

   @EventListener({ApplicationReadyEvent.class})
   public void recoverOrphanedScans() {
      Thread t = new Thread(() -> {
         try {
            for (ScanTask task : this.scanTaskRepository.findByStatusIn(List.of("RUNNING", "PENDING"))) {
               if (task.getRepoUrl() != null && !task.getRepoUrl().isBlank()) {
                  String phase = task.getScanPhase() == null ? "" : task.getScanPhase().toUpperCase(Locale.ROOT);
                  if (!"WAIT_CE".equals(phase) && !"INGEST".equals(phase) && !"SCAN".equals(phase)) {
                     this.failTask(task.getId(), "服务重启导致扫描任务中断，请重新执行", task.getWorkspacePath());
                  } else {
                     this.tryResumeAfterScanner(task);
                  }
               }
            }
         } catch (Exception var5) {
            log.warn("recover orphaned sonar scans failed: {}", var5.getMessage());
         }
      }, "sonar-scan-orphan-recover");
      t.setDaemon(true);
      t.start();
   }

   private void tryResumeAfterScanner(ScanTask task) {
      Long taskId = task.getId();
      Path workspace = task.getWorkspacePath() != null
         ? Path.of(task.getWorkspacePath())
         : this.scannerPackageService.storageRoot().resolve("workspaces").resolve("task-" + taskId);
      Path logFile = workspace.resolve("scanner.log");

      try {
         if (!Files.isRegularFile(logFile)) {
            this.failTask(taskId, "服务重启导致扫描中断（无 scanner 日志），请重新执行", workspace.toString());
            return;
         }

         String logText = Files.readString(logFile, StandardCharsets.UTF_8);
         if (!logText.contains("EXECUTION SUCCESS") && !logText.contains("ANALYSIS SUCCESSFUL")) {
            this.failTask(taskId, "服务重启导致扫描中断，请重新执行", workspace.toString());
            return;
         }

         ToolInstance instance = this.toolInstanceRepository
            .findByCode(task.getToolInstanceId())
            .orElseThrow(() -> new IllegalStateException("tool instance missing"));
         String ceTaskId = parseCeTaskId(logText);
         this.updateTask(taskId, t -> t.setScanPhase("WAIT_CE"));
         if (ceTaskId != null && !ceTaskId.isBlank()) {
            try {
               this.sonarQubeAdapter.waitForCeTask(instance, ceTaskId, Math.min(this.ceTimeoutMs, 120000L), 3000L);
            } catch (ResponseStatusException var10) {
               log.warn("task {} CE wait on recover: {}", taskId, var10.getReason());
            }
         }

         this.updateTask(taskId, t -> t.setScanPhase("INGEST"));
         SyncPullRequestDto ingestReq = this.buildIngestRequest(this.buildRequestFromTask(task, null, null), task);
         SyncPullResponseDto ingest = this.discoverySyncService.pullIntoExistingTask(taskId, ingestReq);
         this.updateTask(taskId, t -> {
            t.setStatus("COMPLETED");
            t.setScanPhase("INGEST");
            t.setErrorMessage(null);
            t.setFinishedAt(OffsetDateTime.now());
         });
         log.info("Recovered sonar scan task {} after restart: inserted={} updated={}", new Object[]{taskId, ingest.getInserted(), ingest.getUpdated()});
      } catch (Exception var11) {
         log.error("Failed to resume sonar scan task {}", taskId, var11);
         String msg = var11 instanceof ResponseStatusException rse && rse.getReason() != null
            ? rse.getReason()
            : (var11.getMessage() == null ? var11.getClass().getSimpleName() : var11.getMessage());
         this.failTask(taskId, "服务重启后续跑失败: " + msg + "；请重新执行", workspace.toString());
      }
   }

   public static boolean hasRepositoryUrl(SyncPullRequestDto request) {
      if (request != null && request.getTaskConfig() != null) {
         String url = str(request.getTaskConfig().get("repositoryUrl"));
         if (url == null) {
            url = str(request.getTaskConfig().get("repoUrl"));
         }

         return url != null && !url.isBlank();
      } else {
         return false;
      }
   }

   public SyncPullResponseDto enqueue(SyncPullRequestDto request, Long createdByUserId) {
      Map<String, Object> cfg = request.getTaskConfig() == null ? Map.of() : request.getTaskConfig();
      String repoUrl = firstNonBlank(str(cfg.get("repositoryUrl")), str(cfg.get("repoUrl")));
      if (repoUrl == null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "仓库地址不能为空");
      } else {
         String branch = firstNonBlank(str(cfg.get("branch")), str(cfg.get("repoBranch")), "main");
         SonarScanOrchestrator.RepoRef ref = splitRepoUrlAndBranch(repoUrl, branch);
         repoUrl = ref.url();
         branch = ref.branch();
         String repoType = normalizeRepoType(firstNonBlank(str(cfg.get("repoType")), str(cfg.get("vcsType"))), repoUrl);
         String username = firstNonBlank(str(cfg.get("username")), str(cfg.get("account")), str(cfg.get("user")));
         String password = str(cfg.get("password"));
         ToolInstance instance = this.toolInstanceRepository
            .findByCode(request.getToolInstanceCode())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "tool instance not found"));
         ToolType toolType = (ToolType)this.toolTypeRepository
            .findById(instance.getToolTypeId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "tool type missing"));
         if (!"sonarqube".equalsIgnoreCase(toolType.getAdapterCode())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "平台代跑扫描仅支持 SonarQube 工具实例");
         } else if (instance.getCleansingProfileId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "cleansing profile not bound");
         } else if (SonarQubeAdapter.isDemoConfig(instance)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "演示配置无法代跑扫描，请配置真实 SonarQube Token");
         } else if (!this.scannerPackageService.scannerAvailable()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "未找到可用 Scanner：请在「集成配置」上传安装包，或配置 vuln.sonar.scanner-home");
         } else {
            SonarScanOrchestrator.RepoCreds creds = resolveRepoCreds(instance, username, password);
            String sonarKey = this.resolveSonarProjectKey(request, cfg);
            OffsetDateTime now = OffsetDateTime.now();
            ScanTask task = new ScanTask();
            task.setName(
               request.getTaskName() != null && !request.getTaskName().isBlank()
                  ? request.getTaskName()
                  : "scan-" + instance.getCode() + "-" + now.toEpochSecond()
            );
            task.setToolInstanceId(instance.getCode());
            task.setStatus("PENDING");
            task.setScanPhase(null);
            task.setCreatedAt(now);
            task.setRepoType(repoType);
            task.setRepoUrl(repoUrl);
            task.setRepoBranch(branch);
            TaskRepoCreds.applyUserOverride(task, instance, username, password, false);
            task.setSonarProjectKey(sonarKey);
            if (createdByUserId != null) {
               task.setCreatedBy(createdByUserId);
               task.markHandledBy(createdByUserId);
            }

            this.applyScope(task, request);
            task = (ScanTask)this.scanTaskRepository.save(task);
            this.credsByTask.put(task.getId(), creds);
            Long taskId = task.getId();
            this.sonarScanExecutor.execute(() -> this.runJob(taskId, request));
            return SyncPullResponseDto.builder()
               .scanTaskId(task.getId())
               .syncJobId(null)
               .rawUpserted(0)
               .inserted(0)
               .updated(0)
               .skipped(0)
               .rejected(0)
               .asyncAccepted(true)
               .status("PENDING")
               .message("已提交扫描任务")
               .build();
         }
      }
   }

   public Map<String, Object> testRepoConnectivity(SyncPullRequestDto request) {
      if (request != null && request.getToolInstanceCode() != null && !request.getToolInstanceCode().isBlank()) {
         Map<String, Object> cfg = request.getTaskConfig() == null ? Map.of() : request.getTaskConfig();
         String repoUrl = firstNonBlank(str(cfg.get("repositoryUrl")), str(cfg.get("repoUrl")));
         if (repoUrl == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "仓库地址不能为空");
         } else {
            String branchInput = firstNonBlank(str(cfg.get("branch")), str(cfg.get("repoBranch")));
            SonarScanOrchestrator.RepoRef ref = splitRepoUrlAndBranch(repoUrl, branchInput != null ? branchInput : "main");
            repoUrl = ref.url();
            String branch = branchInput != null && !branchInput.isBlank() ? ref.branch() : null;
            String repoType = normalizeRepoType(firstNonBlank(str(cfg.get("repoType")), str(cfg.get("vcsType"))), repoUrl);
            ToolInstance instance = this.toolInstanceRepository
               .findByCode(request.getToolInstanceCode())
               .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "tool instance not found"));
            String username = firstNonBlank(str(cfg.get("username")), str(cfg.get("account")), str(cfg.get("user")));
            String password = str(cfg.get("password"));
            SonarScanOrchestrator.RepoCreds creds = resolveRepoCreds(instance, username, password);

            try {
               this.probeRepo(repoType, repoUrl, branch, creds);
            } catch (ResponseStatusException var14) {
               throw var14;
            } catch (Exception var15) {
               String msg = var15.getMessage() == null ? var15.getClass().getSimpleName() : var15.getMessage();
               throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "仓库连通失败: " + msg, var15);
            }

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("ok", true);
            out.put("message", ("SVN".equals(repoType) ? "SVN" : "Git") + " 仓库连通成功");
            return out;
         }
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "toolInstanceCode required");
      }
   }

   public SyncPullResponseDto rerun(Long taskId, Map<String, Object> body, Long operatorId) {
      ScanTask task = (ScanTask)this.scanTaskRepository
         .findById(taskId)
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "scan task not found"));
      String status = task.getStatus() == null ? "" : task.getStatus().toUpperCase(Locale.ROOT);
      if ("RUNNING".equals(status)) {
         throw new ResponseStatusException(HttpStatus.CONFLICT, "任务正在执行，请勿重复提交");
      } else if (task.getRepoUrl() == null || task.getRepoUrl().isBlank()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "任务无仓库地址，无法重扫");
      } else if (task.getToolInstanceId() != null && !task.getToolInstanceId().isBlank()) {
         Map<String, Object> cfg = body == null ? Map.of() : body;
         String username = firstNonBlank(str(cfg.get("username")), str(cfg.get("account")), str(cfg.get("user")), task.getRepoUsername());
         String password = isBlankOrMasked(str(cfg.get("password"))) ? task.getRepoPassword() : str(cfg.get("password"));
         if (cfg.containsKey("repoType")
            || cfg.containsKey("repoUrl")
            || cfg.containsKey("repoBranch")
            || cfg.containsKey("name")
            || cfg.containsKey("sonarProjectKey")) {
            this.tx.executeWithoutResult(st -> this.scanTaskRepository.findById(taskId).ifPresent(t -> {
               if (cfg.containsKey("name") && str(cfg.get("name")) != null) {
                  t.setName(str(cfg.get("name")));
               }

               if (cfg.containsKey("repoType") && str(cfg.get("repoType")) != null) {
                  String rt = str(cfg.get("repoType"));
                  t.setRepoType(rt.toUpperCase(Locale.ROOT).startsWith("SVN") ? "SVN" : "GIT");
               }

               if (cfg.containsKey("repoUrl") && str(cfg.get("repoUrl")) != null) {
                  String rawUrl = str(cfg.get("repoUrl"));
                  String rawBranch = cfg.containsKey("repoBranch") ? str(cfg.get("repoBranch")) : t.getRepoBranch();
                  SonarScanOrchestrator.RepoRef ref = splitRepoUrlAndBranch(rawUrl, rawBranch != null ? rawBranch : "main");
                  t.setRepoUrl(ref.url());
                  t.setRepoBranch(ref.branch());
               } else if (cfg.containsKey("repoBranch")) {
                  t.setRepoBranch(str(cfg.get("repoBranch")));
               }

               if (cfg.containsKey("sonarProjectKey")) {
                  t.setSonarProjectKey(str(cfg.get("sonarProjectKey")));
               }

               this.scanTaskRepository.save(t);
            }));
         }

         this.updateTask(taskId, t -> {
            t.setStatus("PENDING");
            t.setScanPhase("QUEUED");
            t.setErrorMessage(null);
            t.setFinishedAt(null);
            t.setStartedAt(null);
            t.setWorkspacePath(null);
            t.markHandledBy(operatorId);
         });
         ScanTask latest = (ScanTask)this.scanTaskRepository.findById(taskId).orElseThrow();
         ToolInstance instance = this.toolInstanceRepository
            .findByCode(latest.getToolInstanceId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "task tool instance missing"));
         SonarScanOrchestrator.RepoCreds creds = resolveRepoCreds(instance, username, password);
         SyncPullRequestDto request = this.buildRequestFromTask(latest, creds.username(), creds.password());
         this.credsByTask.put(taskId, creds);
         this.sonarScanExecutor.execute(() -> this.runJob(taskId, request));
         return SyncPullResponseDto.builder()
            .scanTaskId(taskId)
            .syncJobId(null)
            .rawUpserted(0)
            .inserted(0)
            .updated(0)
            .skipped(0)
            .rejected(0)
            .asyncAccepted(true)
            .status("PENDING")
            .message("已重新提交扫描任务")
            .build();
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "任务未绑定工具实例");
      }
   }

   public SyncPullResponseDto syncPullOnly(Long taskId, Long operatorId) {
      ScanTask task = (ScanTask)this.scanTaskRepository
         .findById(taskId)
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "scan task not found"));
      String status = task.getStatus() == null ? "" : task.getStatus().toUpperCase(Locale.ROOT);
      if ("RUNNING".equals(status)) {
         throw new ResponseStatusException(HttpStatus.CONFLICT, "任务正在执行，请勿重复提交");
      } else if (task.getToolInstanceId() != null && !task.getToolInstanceId().isBlank()) {
         String sonarKey = firstNonBlank(task.getSonarProjectKey());
         if (sonarKey == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "任务未配置 Sonar 项目 Key，无法仅拉取；请先完整扫描一次或编辑补全");
         } else {
            this.updateTask(taskId, t -> {
               t.setStatus("PENDING");
               t.setScanPhase("QUEUED");
               t.setErrorMessage(null);
               t.setFinishedAt(null);
               t.setStartedAt(null);
               t.markHandledBy(operatorId);
            });
            ScanTask latest = (ScanTask)this.scanTaskRepository.findById(taskId).orElseThrow();
            SyncPullRequestDto request = this.buildRequestFromTask(latest, null, null);
            this.sonarScanExecutor.execute(() -> this.runSyncPullOnly(taskId, request));
            return SyncPullResponseDto.builder()
               .scanTaskId(taskId)
               .syncJobId(null)
               .rawUpserted(0)
               .inserted(0)
               .updated(0)
               .skipped(0)
               .rejected(0)
               .asyncAccepted(true)
               .status("PENDING")
               .message("已提交拉取同步（不扫描，仅同步 Sonar 现有结果）")
               .build();
         }
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "任务未绑定工具实例");
      }
   }

   private void runSyncPullOnly(Long taskId, SyncPullRequestDto request) {
      try {
         this.updateTask(taskId, t -> {
            t.setStatus("RUNNING");
            t.setStartedAt(OffsetDateTime.now());
            t.setFinishedAt(null);
            t.setErrorMessage(null);
            t.setScanPhase("INGEST");
         });
         ScanTask task = (ScanTask)this.scanTaskRepository.findById(taskId).orElseThrow(() -> new IllegalStateException("scan task missing: " + taskId));
         SyncPullRequestDto ingestReq = this.buildIngestRequest(request, task);
         SyncPullResponseDto ingest = this.discoverySyncService.pullIntoExistingTask(taskId, ingestReq);
         this.updateTask(taskId, t -> {
            t.setStatus("COMPLETED");
            t.setScanPhase("INGEST");
            t.setErrorMessage(null);
            t.setFinishedAt(OffsetDateTime.now());
         });
         log.info(
            "Sonar sync-pull-only task {} done: inserted={} updated={} autoClosed={}",
            new Object[]{taskId, ingest.getInserted(), ingest.getUpdated(), ingest.getAutoClosed()}
         );
      } catch (Exception var6) {
         String msg = var6 instanceof ResponseStatusException rse && rse.getReason() != null
            ? rse.getReason()
            : (var6.getMessage() == null ? var6.getClass().getSimpleName() : var6.getMessage());
         this.failTask(taskId, "拉取同步失败: " + msg, null);
      }
   }

   private SyncPullRequestDto buildRequestFromTask(ScanTask task, String username, String password) {
      SyncPullRequestDto req = new SyncPullRequestDto();
      req.setToolInstanceCode(task.getToolInstanceId());
      req.setTaskName(task.getName());
      req.setDefaultProjectAssetId(task.getProjectAssetId());
      req.setDefaultAppSystemId(task.getAppSystemId());
      req.setDefaultAppSubsystemId(task.getAppSubsystemId());
      req.setDefaultAppSystemVersionId(task.getAppSystemVersionId());
      req.setDefaultAppSubsystemVersionId(task.getAppSubsystemVersionId());
      Map<String, Object> cfg = new LinkedHashMap<>();
      if (task.getRepoType() != null) {
         cfg.put("repoType", task.getRepoType());
      }

      cfg.put("repositoryUrl", task.getRepoUrl());
      if (task.getRepoBranch() != null) {
         cfg.put("branch", task.getRepoBranch());
      }

      if (task.getSonarProjectKey() != null) {
         cfg.put("sonarProjectKey", task.getSonarProjectKey());
      }

      if (username != null) {
         cfg.put("username", username);
      }

      if (password != null) {
         cfg.put("password", password);
      }

      req.setTaskConfig(cfg);
      return req;
   }

   private void runJob(Long taskId, SyncPullRequestDto request) {
      boolean acquired = false;

      try {
         this.updateTask(taskId, t -> {
            t.setStatus("PENDING");
            t.setScanPhase("QUEUED");
         });
         this.scanSlots.acquire();
         acquired = true;
         this.execute(taskId, request);
      } catch (InterruptedException var11) {
         Thread.currentThread().interrupt();
         this.failTask(taskId, "扫描排队被中断", null);
      } catch (Exception var12) {
         log.error("Sonar scan task {} failed", taskId, var12);
         String msg = var12 instanceof ResponseStatusException rse && rse.getReason() != null
            ? rse.getReason()
            : (var12.getMessage() == null ? var12.getClass().getSimpleName() : var12.getMessage());
         this.failTask(taskId, msg, null);
      } finally {
         this.credsByTask.remove(taskId);
         if (acquired) {
            this.scanSlots.release();
         }
      }
   }

   private void execute(Long taskId, SyncPullRequestDto request) throws Exception {
      ScanTask task = (ScanTask)this.scanTaskRepository.findById(taskId).orElseThrow(() -> new IllegalStateException("scan task missing: " + taskId));
      if (task.getSonarProjectKey() == null || task.getSonarProjectKey().isBlank()) {
         Map<String, Object> cfg = request.getTaskConfig() == null ? Map.of() : request.getTaskConfig();
         String sonarKey = this.resolveSonarProjectKey(request, cfg);
         this.updateTask(taskId, t -> t.setSonarProjectKey(sonarKey));
         task.setSonarProjectKey(sonarKey);
      }

      ToolInstance instance = this.toolInstanceRepository
         .findByCode(task.getToolInstanceId())
         .orElseThrow(() -> new IllegalStateException("tool instance missing"));
      SonarScanOrchestrator.RepoCreds creds = this.credsByTask.getOrDefault(taskId, new SonarScanOrchestrator.RepoCreds(null, null));
      Path workspace = this.scannerPackageService.storageRoot().resolve("workspaces").resolve("task-" + taskId);
      Path sourceDir = workspace.resolve("src");
      Path logFile = workspace.resolve("scanner.log");
      this.updateTask(taskId, t -> {
         t.setStatus("RUNNING");
         t.setStartedAt(OffsetDateTime.now());
         t.setFinishedAt(null);
         t.setErrorMessage(null);
         t.setWorkspacePath(workspace.toString());
         t.setScanPhase("CLONE");
      });

      try {
         prepareCleanWorkspace(workspace, sourceDir);
         this.cloneRepo(task.getRepoType(), task.getRepoUrl(), task.getRepoBranch(), creds, sourceDir);
         this.updateTask(taskId, t -> t.setScanPhase("SCAN"));
         Path scannerHome = this.scannerPackageService.ensureScannerHome();
         String projectName = this.resolveSonarProjectName(task);

         try {
            this.sonarQubeAdapter.createRemoteProject(instance, task.getSonarProjectKey(), projectName);
         } catch (ResponseStatusException var22) {
            log.warn("createRemoteProject skipped/failed: {}", var22.getReason());
         }

         this.writeSonarProperties(sourceDir, instance, task.getSonarProjectKey(), projectName, task.getRepoBranch());
         String ceTaskId = this.runScanner(scannerHome, sourceDir, logFile);
         this.updateTask(taskId, t -> t.setScanPhase("WAIT_CE"));
         if (ceTaskId != null && !ceTaskId.isBlank()) {
            this.sonarQubeAdapter.waitForCeTask(instance, ceTaskId, this.ceTimeoutMs, 5000L);
         } else {
            log.warn("task {} no ceTaskId parsed; wait briefly then ingest", taskId);
            Thread.sleep(15000L);
         }

         this.updateTask(taskId, t -> t.setScanPhase("INGEST"));
         SyncPullRequestDto ingestReq = this.buildIngestRequest(request, task);
         SyncPullResponseDto ingest = this.discoverySyncService.pullIntoExistingTask(taskId, ingestReq);
         this.updateTask(taskId, t -> {
            t.setStatus("COMPLETED");
            t.setScanPhase("INGEST");
            t.setErrorMessage(null);
            t.setFinishedAt(OffsetDateTime.now());
         });
         log.info("Sonar scan task {} completed: inserted={} updated={}", new Object[]{taskId, ingest.getInserted(), ingest.getUpdated()});
      } catch (Exception var23) {
         String msg = var23 instanceof ResponseStatusException rse && rse.getReason() != null
            ? rse.getReason()
            : (var23.getMessage() == null ? var23.getClass().getSimpleName() : var23.getMessage());
         if (Files.isRegularFile(logFile)) {
            msg = msg + "；日志: " + logFile;
         }

         throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, msg, var23);
      } finally {
         deleteRecursiveQuiet(workspace.resolve("src"));

         try {
            if (Files.isDirectory(workspace) && !Files.list(workspace).findAny().isPresent()) {
               Files.deleteIfExists(workspace);
            }
         } catch (Exception var21) {
         }
      }
   }

   private SyncPullRequestDto buildIngestRequest(SyncPullRequestDto original, ScanTask task) {
      SyncPullRequestDto req = new SyncPullRequestDto();
      req.setToolInstanceCode(task.getToolInstanceId());
      req.setTaskName(task.getName());
      req.setDefaultProjectAssetId(original.getDefaultProjectAssetId() != null ? original.getDefaultProjectAssetId() : task.getProjectAssetId());
      req.setDefaultAppSystemId(original.getDefaultAppSystemId() != null ? original.getDefaultAppSystemId() : task.getAppSystemId());
      req.setDefaultAppSubsystemId(original.getDefaultAppSubsystemId() != null ? original.getDefaultAppSubsystemId() : task.getAppSubsystemId());
      req.setDefaultAppSystemVersionId(task.getAppSystemVersionId());
      req.setDefaultAppSubsystemVersionId(task.getAppSubsystemVersionId());
      Map<String, Object> cfg = new LinkedHashMap<>();
      if (task.getSonarProjectKey() != null && !task.getSonarProjectKey().isBlank()) {
         cfg.put("sonarProjectKey", task.getSonarProjectKey());
         cfg.put("projectKeys", List.of(task.getSonarProjectKey()));
         if (this.sendBranchName && task.getRepoBranch() != null && !task.getRepoBranch().isBlank()) {
            cfg.put("branch", task.getRepoBranch());
         }

         req.setTaskConfig(cfg);
         return req;
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "sonarProjectKey required for ingest");
      }
   }

   private void cloneRepo(String repoType, String repoUrl, String branch, SonarScanOrchestrator.RepoCreds creds, Path target) throws IOException, InterruptedException {
      SonarScanOrchestrator.RepoRef ref = splitRepoUrlAndBranch(repoUrl, branch);
      repoUrl = ref.url();
      branch = ref.branch();
      if ("SVN".equals(repoType)) {
         List<String> cmd = new ArrayList<>();
         cmd.add("svn");
         cmd.add("checkout");
         cmd.add("--non-interactive");
         cmd.add("--trust-server-cert-failures");
         cmd.add("unknown-ca,cn-mismatch,expired,not-yet-valid,other");
         if (creds.username != null && !creds.username.isBlank()) {
            cmd.add("--username");
            cmd.add(creds.username);
         }

         if (creds.password != null) {
            cmd.add("--password");
            cmd.add(creds.password);
         }

         String url = repoUrl;
         if (branch != null && !branch.isBlank() && !repoUrl.contains(branch) && !repoUrl.matches(".*/(trunk|branches|tags)(/.*)?$")) {
            if (!repoUrl.endsWith("/")) {
               url = repoUrl + "/";
            }

            url = url + "branches/" + branch;
         }

         cmd.add(url);
         cmd.add(target.toAbsolutePath().toString());
         this.runProcess(cmd, target.getParent(), "SVN checkout", 1800000L);
      } else {
         List<String> cmdx = new ArrayList<>();
         cmdx.add("git");
         cmdx.add("clone");
         cmdx.add("--depth");
         cmdx.add("1");
         if (branch != null && !branch.isBlank()) {
            cmdx.add("--branch");
            cmdx.add(branch);
         }

         cmdx.add(embedGitCreds(repoUrl, creds));
         cmdx.add(target.toAbsolutePath().toString());
         this.runProcess(cmdx, target.getParent(), "Git clone", 1800000L);
      }
   }

   private void probeRepo(String repoType, String repoUrl, String branch, SonarScanOrchestrator.RepoCreds creds) throws IOException, InterruptedException {
      SonarScanOrchestrator.RepoRef ref = splitRepoUrlAndBranch(repoUrl, branch != null ? branch : "main");
      repoUrl = ref.url();
      if ("SVN".equals(repoType)) {
         List<String> cmd = new ArrayList<>();
         cmd.add("svn");
         cmd.add("info");
         cmd.add("--non-interactive");
         cmd.add("--trust-server-cert-failures");
         cmd.add("unknown-ca,cn-mismatch,expired,not-yet-valid,other");
         if (creds.username() != null && !creds.username().isBlank()) {
            cmd.add("--username");
            cmd.add(creds.username());
         }

         if (creds.password() != null) {
            cmd.add("--password");
            cmd.add(creds.password());
         }

         cmd.add(repoUrl);
         this.runProcess(cmd, null, "SVN 连通性测试", 20000L);
      } else {
         List<String> cmdx = new ArrayList<>();
         cmdx.add("git");
         cmdx.add("ls-remote");
         cmdx.add("--heads");
         cmdx.add(embedGitCreds(repoUrl, creds));
         if (branch != null && !branch.isBlank()) {
            cmdx.add(branch);
         }

         this.runProcess(cmdx, null, "Git 连通性测试", 20000L);
      }
   }

   private static String embedGitCreds(String repoUrl, SonarScanOrchestrator.RepoCreds creds) {
      if (creds != null && creds.username != null && !creds.username.isBlank()) {
         try {
            URI uri = URI.create(repoUrl);
            String scheme = uri.getScheme();
            if (scheme != null && (scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))) {
               String user = URLEncoder.encode(creds.username, StandardCharsets.UTF_8);
               String pass = creds.password == null ? "" : URLEncoder.encode(creds.password, StandardCharsets.UTF_8);
               String auth = user + ":" + pass;
               String host = uri.getHost();
               int port = uri.getPort();
               String authority = port > 0 ? host + ":" + port : host;
               String path = uri.getRawPath() == null ? "" : uri.getRawPath();
               String q = uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery();
               return scheme + "://" + auth + "@" + authority + path + q;
            } else {
               return repoUrl;
            }
         } catch (Exception var12) {
            return repoUrl;
         }
      } else {
         return repoUrl;
      }
   }

   private void writeSonarProperties(Path sourceDir, ToolInstance instance, String projectKey, String projectName, String branch) throws IOException {
      if (projectKey != null && !projectKey.isBlank()) {
         String baseUrl = instance.getBaseUrl() == null ? "" : instance.getBaseUrl().trim().replaceAll("/+$", "");
         String token = tokenOf(instance);
         StringBuilder sb = new StringBuilder();
         sb.append("sonar.projectKey=").append(escapeProp(projectKey)).append('\n');
         sb.append("sonar.projectName=").append(escapeProp(projectName)).append('\n');
         sb.append("sonar.sources=.\n");
         sb.append("sonar.sourceEncoding=UTF-8\n");
         sb.append("sonar.host.url=").append(escapeProp(baseUrl)).append('\n');
         if (token != null) {
            sb.append("sonar.token=").append(escapeProp(token)).append('\n');
         }

         if (this.sendBranchName && branch != null && !branch.isBlank()) {
            sb.append("sonar.branch.name=").append(escapeProp(branch)).append('\n');
         }

         String javaBinaries = resolveJavaBinaries(sourceDir);
         if (javaBinaries != null) {
            sb.append("sonar.java.binaries=").append(escapeProp(javaBinaries)).append('\n');
         }

         sb.append("sonar.exclusions=")
            .append("**/node_modules/**,**/.git/**,**/.svn/**,**/executables/**,")
            .append("**/*.jar,**/*.war,**/*.ear,**/*.min.js\n");
         Files.writeString(sourceDir.resolve("sonar-project.properties"), sb.toString(), StandardCharsets.UTF_8);
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "缺少 Sonar 项目 Key，无法开始扫描");
      }
   }

   private static String resolveJavaBinaries(Path sourceDir) throws IOException {
      List<String> found = new ArrayList<>();
      String[] candidates = new String[]{"target/classes", "build/classes/java/main", "build/classes", "out/production/classes", "bin"};

      for (String c : candidates) {
         if (Files.isDirectory(sourceDir.resolve(c))) {
            found.add(c);
         }
      }

      try (Stream<Path> stream = Files.list(sourceDir)) {
         for (Path child : stream.toList()) {
            if (Files.isDirectory(child)) {
               Path moduleClasses = child.resolve("target/classes");
               if (Files.isDirectory(moduleClasses)) {
                  found.add(sourceDir.relativize(moduleClasses).toString().replace('\\', '/'));
               }
            }
         }
      }

      if (!found.isEmpty()) {
         return String.join(",", found);
      } else if (!hasJavaSources(sourceDir)) {
         return null;
      } else {
         Path placeholder = sourceDir.resolve(".sonar-java-binaries");
         Files.createDirectories(placeholder);
         return ".sonar-java-binaries";
      }
   }

   private static boolean hasJavaSources(Path sourceDir) throws IOException {
      boolean var2;
      try (Stream<Path> walk = Files.walk(sourceDir, 12)) {
         var2 = walk.filter(x$0 -> Files.isRegularFile(x$0)).filter(p -> p.getFileName().toString().endsWith(".java")).anyMatch(p -> {
            String rel = sourceDir.relativize(p).toString().replace('\\', '/');
            return !rel.contains("/node_modules/") && !rel.contains("/.git/") && !rel.contains("/target/") && !rel.contains("/build/");
         });
      }

      return var2;
   }

   private String runScanner(Path scannerHome, Path sourceDir, Path logFile) throws IOException, InterruptedException {
      boolean win = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
      Path bin = scannerHome.resolve("bin").resolve(win ? "sonar-scanner.bat" : "sonar-scanner");
      if (!Files.isRegularFile(bin)) {
         throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "找不到 sonar-scanner 可执行文件: " + bin);
      } else {
         List<String> cmd = new ArrayList<>();
         if (win) {
            cmd.add("cmd.exe");
            cmd.add("/c");
            cmd.add(bin.toAbsolutePath().toString());
         } else {
            cmd.add(bin.toAbsolutePath().toString());
         }

         cmd.add("-Dsonar.projectBaseDir=" + sourceDir.toAbsolutePath());
         Files.createDirectories(logFile.getParent());
         ProcessBuilder pb = new ProcessBuilder(cmd);
         pb.directory(sourceDir.toFile());
         pb.redirectErrorStream(true);
         Map<String, String> env = pb.environment();
         env.remove("JAVA_TOOL_OPTIONS");
         if (!win) {
            String path = env.getOrDefault("PATH", "");
            if (!path.contains("/usr/bin")) {
               env.put("PATH", "/usr/local/bin:/usr/bin:/bin" + (path.isBlank() ? "" : ":" + path));
            }
         }

         long started = System.nanoTime();
         Process p = pb.start();
         StringBuilder logBuf = new StringBuilder();
         BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8));

         String line;
         try {
            while ((line = reader.readLine()) != null) {
               logBuf.append(line).append('\n');
            }
         } catch (Throwable var20) {
            try {
               reader.close();
            } catch (Throwable var19) {
               var20.addSuppressed(var19);
            }

            throw var20;
         }

         reader.close();
         int var22 = p.waitFor();
         long var23 = (System.nanoTime() - started) / 1000000L;
         this.toolExchangeLogger.command("sonar-scanner", cmd, var22, logBuf.toString(), var23, var22 == 0 ? null : "sonar-scanner 退出码 " + var22);
         Files.writeString(logFile, logBuf.toString(), StandardCharsets.UTF_8);
         String ceTaskId = parseCeTaskId(logBuf.toString());
         if (var22 != 0) {
            String raw = logBuf.toString();
            String tail = raw.length() > 2000 ? raw.substring(raw.length() - 2000) : raw;
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, scannerFailureMessage(var22, raw, tail));
         } else {
            return ceTaskId;
         }
      }
   }

   private static String scannerFailureMessage(int code, String raw, String tail) {
      String t = raw == null ? "" : raw.toLowerCase(Locale.ROOT);
      if (t.contains("cannot run program \"node\"") || t.contains("is node.js available")) {
         return "分析脚本需要 Node.js，当前安装里没有 node";
      } else if (t.contains("cannot run program \"git\"") || t.contains("本机未找到 git")) {
         return "当前安装里没有 Git，无法克隆仓库";
      } else if (t.contains("you must define the following mandatory properties: sonar.projectkey")) {
         return "缺少 Sonar 项目键，无法开始扫描";
      } else {
         return t.contains("permission denied") && t.contains("sonar-scanner") ? "扫描器没有执行权限" : "sonar-scanner 退出码 " + code + ": " + tail;
      }
   }

   static String parseCeTaskId(String log) {
      if (log == null) {
         return null;
      } else {
         Matcher m1 = CE_TASK_ID.matcher(log);
         if (m1.find()) {
            return m1.group(1);
         } else {
            Matcher m2 = CE_TASK_URL.matcher(log);
            return m2.find() ? m2.group(1) : null;
         }
      }
   }

   private void runProcess(List<String> cmd, Path workDir, String label, long timeoutMs) throws IOException, InterruptedException {
      ProcessBuilder pb = new ProcessBuilder(cmd);
      if (workDir != null) {
         Files.createDirectories(workDir);
         pb.directory(workDir.toFile());
      }

      pb.redirectErrorStream(true);
      Map<String, String> env = pb.environment();
      env.put("GIT_TERMINAL_PROMPT", "0");
      env.put("GCM_INTERACTIVE", "never");

      Process p;
      try {
         p = pb.start();
      } catch (IOException var13) {
         throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, friendlyVcsError(label, var13.getMessage() == null ? "" : var13.getMessage()), var13);
      }

      StringBuilder out = new StringBuilder();
      Thread gobbler = new Thread(() -> {
         String line;
         try (BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
            while ((line = reader.readLine()) != null) {
               if (out.length() < 50000) {
                  out.append(line).append('\n');
               }
            }
         } catch (IOException var7x) {
         }
      }, "proc-" + label);
      gobbler.setDaemon(true);
      gobbler.start();
      boolean finished = p.waitFor(timeoutMs, TimeUnit.MILLISECONDS);
      if (!finished) {
         p.destroyForcibly();
         throw new ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT, friendlyVcsTimeout(label));
      } else {
         gobbler.join(5000L);
         if (p.exitValue() != 0) {
            String msg = out.length() > 1500 ? out.substring(out.length() - 1500) : out.toString();
            msg = msg.replaceAll("://[^\\s/@]+:[^\\s/@]+@", "://***:***@");
            throw new ResponseStatusException(vcsStatus(msg), friendlyVcsError(label, msg));
         }
      }
   }

   private static HttpStatus vcsStatus(String raw) {
      String t = raw == null ? "" : raw.toLowerCase(Locale.ROOT);
      return isAuthFailure(t) ? HttpStatus.BAD_REQUEST : HttpStatus.BAD_GATEWAY;
   }

   private static boolean isAuthFailure(String t) {
      return t.contains("authentication failed")
         || t.contains("auth required")
         || t.contains("authorization failed")
         || t.contains("invalid credentials")
         || t.contains("401")
         || t.contains("e170001")
         || t.contains("access denied");
   }

   private static String friendlyVcsTimeout(String label) {
      return label != null && label.contains("连通") ? "连接仓库超时，请确认地址、端口正确，以及 Git/SVN 服务已启动" : label + "超时，请稍后重试";
   }

   private static String friendlyVcsError(String label, String raw) {
      String t = raw == null ? "" : raw.toLowerCase(Locale.ROOT);
      String kind = label != null && label.toUpperCase(Locale.ROOT).contains("SVN") ? "SVN" : "Git";
      if (isAuthFailure(t)) {
         return kind + " 账号或密码不正确，请核对后重试";
      } else if (t.contains("could not resolve host") || t.contains("name or service not known") || t.contains("nodename nor servname")) {
         return "仓库地址无法解析，请检查主机名是否正确";
      } else if (t.contains("connection refused")
         || t.contains("failed to connect")
         || t.contains("couldn't connect")
         || t.contains("connection reset")
         || t.contains("e170013")
         || t.contains("no connection could be made")) {
         return "无法连上仓库服务，请确认地址、端口，以及 Git/SVN 服务是否已启动";
      } else if (t.contains("couldn't find remote ref") || t.contains("remote ref does not exist")) {
         return "找不到指定分支，请检查分支名称";
      } else if (t.contains("repository not found") || t.contains("does not appear to be a git repository") || t.contains("not a git repository")) {
         return "仓库不存在，或当前账号没有访问权限";
      } else if (!t.contains("cannot run program")
         && !t.contains("is not recognized")
         && (!t.contains("not found") || !t.contains("git") && !t.contains("svn"))) {
         if (!t.contains("timed out") && !t.contains("timeout") && !t.contains("超时")) {
            String brief = raw == null ? "" : raw.trim().replaceAll("\\s+", " ");
            if (brief.length() > 80) {
               brief = brief.substring(0, 80) + "…";
            }

            return brief.isBlank() ? kind + " 仓库无法连通，请检查地址和账号密码" : kind + " 仓库无法连通：" + brief;
         } else {
            return friendlyVcsTimeout(label);
         }
      } else {
         return "本机未找到 " + kind + " 命令行，无法访问仓库";
      }
   }

   private String resolveSonarProjectKey(SyncPullRequestDto request, Map<String, Object> cfg) {
      String explicit = firstNonBlank(str(cfg.get("sonarProjectKey")), str(cfg.get("projectKey")));
      if (explicit != null) {
         return sanitizeKey(explicit);
      } else {
         String base = null;
         if (request.getDefaultAppSubsystemId() != null) {
            base = this.appSubsystemRepository.findById(request.getDefaultAppSubsystemId()).map(AppSubsystem::getCode).orElse(null);
         }

         if (base == null && request.getDefaultAppSystemId() != null) {
            base = this.appSystemRepository.findById(request.getDefaultAppSystemId()).map(AppSystem::getCode).orElse(null);
         }

         if (base == null) {
            base = "scan-" + System.currentTimeMillis();
         }

         String version = null;
         if (request.getDefaultAppSubsystemId() != null) {
            AppSubsystemVersion v = this.assetVersionService
               .resolveSubsystemVersion(request.getDefaultAppSubsystemId(), request.getDefaultAppSubsystemVersionId());
            if (v != null) {
               version = v.getVersion();
            }
         }

         if (version == null && request.getDefaultAppSystemId() != null) {
            AppSystemVersion v = this.assetVersionService.resolveSystemVersion(request.getDefaultAppSystemId(), request.getDefaultAppSystemVersionId());
            if (v != null) {
               version = v.getVersion();
            }
         }

         String key = version != null && !version.isBlank() ? base + ":" + version : base;
         return sanitizeKey(key);
      }
   }

   private String resolveSonarProjectName(ScanTask task) {
      if (task.getSonarProjectKey() != null && !task.getSonarProjectKey().isBlank()) {
         return task.getSonarProjectKey().trim();
      } else {
         String code = null;
         if (task.getAppSubsystemId() != null) {
            code = this.appSubsystemRepository.findById(task.getAppSubsystemId()).map(AppSubsystem::getCode).orElse(null);
         }

         String version = firstNonBlank(task.getAppSubsystemVersion(), task.getAppSystemVersion());
         if (code != null && version != null) {
            return sanitizeKey(code + ":" + version);
         } else {
            return code != null ? sanitizeKey(code) : firstNonBlank(task.getName(), "scan-project");
         }
      }
   }

   private void applyScope(ScanTask task, SyncPullRequestDto request) {
      if (request.getDefaultProjectAssetId() != null) {
         task.setProjectAssetId(request.getDefaultProjectAssetId());
      }

      if (request.getDefaultAppSystemId() != null) {
         task.setAppSystemId(request.getDefaultAppSystemId());
         AppSystemVersion sv = this.assetVersionService.resolveSystemVersion(request.getDefaultAppSystemId(), request.getDefaultAppSystemVersionId());
         if (sv != null) {
            task.setAppSystemVersionId(sv.getId());
            task.setAppSystemVersion(sv.getVersion());
         }
      }

      if (request.getDefaultAppSubsystemId() != null) {
         task.setAppSubsystemId(request.getDefaultAppSubsystemId());
         AppSubsystemVersion ssv = this.assetVersionService
            .resolveSubsystemVersion(request.getDefaultAppSubsystemId(), request.getDefaultAppSubsystemVersionId());
         if (ssv != null) {
            task.setAppSubsystemVersionId(ssv.getId());
            task.setAppSubsystemVersion(ssv.getVersion());
         }
      }
   }

   private void updateTask(Long taskId, Consumer<ScanTask> mutator) {
      this.tx.executeWithoutResult(status -> this.scanTaskRepository.findById(taskId).ifPresent(t -> {
         mutator.accept(t);
         this.scanTaskRepository.save(t);
      }));
   }

   private void failTask(Long taskId, String message, String workspacePath) {
      String msg = message == null ? "unknown error" : message;
      if (msg.length() > 4000) {
         msg = msg.substring(0, 4000);
      }

      String errorMsg = msg;
      this.tx.executeWithoutResult(status -> this.scanTaskRepository.findById(taskId).ifPresent(t -> {
         t.setStatus("FAILED");
         t.setErrorMessage(errorMsg);
         t.setFinishedAt(OffsetDateTime.now());
         if (workspacePath != null) {
            t.setWorkspacePath(workspacePath);
         }

         this.scanTaskRepository.save(t);
      }));
   }

   private static String normalizeRepoType(String typed, String url) {
      if (typed != null) {
         String u = typed.trim().toUpperCase(Locale.ROOT);
         if (u.startsWith("SVN")) {
            return "SVN";
         }

         if (u.startsWith("GIT")) {
            return "GIT";
         }
      }

      String lower = url == null ? "" : url.toLowerCase(Locale.ROOT);
      return !lower.contains("svn") && !lower.startsWith("svn://") ? "GIT" : "SVN";
   }

   private static String sanitizeKey(String key) {
      String k = key.trim().replaceAll("[^a-zA-Z0-9_:.-]", "_");
      if (k.length() > 200) {
         k = k.substring(0, 200);
      }

      return k.isBlank() ? "scan-project" : k;
   }

   private static SonarScanOrchestrator.RepoCreds resolveRepoCreds(ToolInstance instance, String username, String password) {
      String user = isBlankOrMasked(username) ? authStr(instance, "repoUsername", "repoUser") : username;
      String pass = isBlankOrMasked(password) ? authStr(instance, "repoPassword") : password;
      return new SonarScanOrchestrator.RepoCreds(user, pass);
   }

   private static boolean isBlankOrMasked(String v) {
      return v == null || v.isBlank() || "******".equals(v);
   }

   private static String authStr(ToolInstance instance, String... keys) {
      if (instance != null && instance.getAuthConfig() != null) {
         Map<String, Object> auth = instance.getAuthConfig();

         for (String k : keys) {
            String s = str(auth.get(k));
            if (s != null && !"******".equals(s)) {
               return s;
            }
         }

         return null;
      } else {
         return null;
      }
   }

   private static String tokenOf(ToolInstance instance) {
      Map<String, Object> auth = instance.getAuthConfig();
      if (auth == null) {
         return null;
      } else {
         Object t = auth.get("token");
         if (t == null) {
            t = auth.get("apiToken");
         }

         return t == null ? null : String.valueOf(t).trim();
      }
   }

   private static String escapeProp(String v) {
      return v == null ? "" : v.replace("\\", "\\\\").replace("\n", " ");
   }

   private static String str(Object o) {
      if (o == null) {
         return null;
      } else {
         String s = String.valueOf(o).trim();
         return s.isEmpty() ? null : s;
      }
   }

   private static String firstNonBlank(String... vals) {
      if (vals == null) {
         return null;
      } else {
         for (String v : vals) {
            if (v != null && !v.isBlank()) {
               return v;
            }
         }

         return null;
      }
   }

   private static SonarScanOrchestrator.RepoRef splitRepoUrlAndBranch(String repoUrl, String defaultBranch) {
      String url = repoUrl == null ? "" : repoUrl.trim();
      String branch = defaultBranch != null && !defaultBranch.isBlank() ? defaultBranch.trim() : "main";
      int at = url.lastIndexOf(" @ ");
      if (at > 0) {
         String maybeBranch = url.substring(at + 3).trim();
         if (!maybeBranch.isEmpty() && !maybeBranch.contains("/") && !maybeBranch.contains("\\") && maybeBranch.matches("[A-Za-z0-9._/-]+")) {
            url = url.substring(0, at).trim();
            branch = maybeBranch;
         }
      }

      if (!url.startsWith("file:///") && !url.matches("^[A-Za-z]:\\\\.*") && url.matches("^[A-Za-z]:/.*")) {
      }

      if (url.isBlank()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "仓库地址不能为空");
      } else {
         return new SonarScanOrchestrator.RepoRef(url, branch);
      }
   }

   private static void prepareCleanWorkspace(Path workspace, Path sourceDir) throws IOException {
      for (int i = 0; i < 5; i++) {
         deleteRecursiveQuiet(workspace);
         if (!Files.exists(sourceDir) && (!Files.exists(workspace) || isDirEmpty(workspace))) {
            break;
         }

         try {
            Thread.sleep(200L * (i + 1));
         } catch (InterruptedException var4) {
            Thread.currentThread().interrupt();
            break;
         }
      }

      if (Files.exists(sourceDir)) {
         deleteRecursiveQuiet(sourceDir);
      }

      if (Files.exists(sourceDir)) {
         throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "无法清理工作区目录（可能被占用）: " + sourceDir);
      } else {
         Files.createDirectories(workspace);
      }
   }

   private static boolean isDirEmpty(Path dir) {
      if (!Files.isDirectory(dir)) {
         return true;
      } else {
         try {
            boolean var2;
            try (Stream<Path> s = Files.list(dir)) {
               var2 = s.findAny().isEmpty();
            }

            return var2;
         } catch (IOException var6) {
            return false;
         }
      }
   }

   private static void deleteRecursiveQuiet(Path root) {
      if (root != null && Files.exists(root)) {
         try (Stream<Path> walk = Files.walk(root)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
               try {
                  Files.deleteIfExists(p);
               } catch (IOException var2) {
                  p.toFile().delete();
               }
            });
         } catch (IOException var6) {
         }
      }
   }

   private record RepoCreds(String username, String password) {
   }

   private record RepoRef(String url, String branch) {
   }
}
