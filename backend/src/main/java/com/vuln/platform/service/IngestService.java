package com.vuln.platform.service;

import com.vuln.platform.domain.IngestResult;
import com.vuln.platform.domain.IngestSkipRule;
import com.vuln.platform.domain.ScanFinding;
import com.vuln.platform.domain.ScanTask;
import com.vuln.platform.domain.ScopeType;
import com.vuln.platform.domain.SourceType;
import com.vuln.platform.domain.SyncJob;
import com.vuln.platform.domain.ToolType;
import com.vuln.platform.domain.Vulnerability;
import com.vuln.platform.repository.IngestSkipRuleRepository;
import com.vuln.platform.repository.ScanFindingRepository;
import com.vuln.platform.repository.ScanTaskRepository;
import com.vuln.platform.repository.SourceTypeRepository;
import com.vuln.platform.repository.SyncJobRepository;
import com.vuln.platform.repository.ToolInstanceRepository;
import com.vuln.platform.repository.ToolTypeRepository;
import com.vuln.platform.repository.VulnerabilityRepository;
import com.vuln.platform.util.MatchKeyUtil;
import com.vuln.platform.util.VulnSourceIdentity;
import com.vuln.platform.web.dto.IngestBatchResultDto;
import com.vuln.platform.web.dto.IngestItemResultDto;
import com.vuln.platform.web.dto.NormalizedFindingDto;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.Generated;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class IngestService {
   private final ScanTaskRepository scanTaskRepository;
   private final SyncJobRepository syncJobRepository;
   private final VulnerabilityRepository vulnerabilityRepository;
   private final IngestSkipRuleRepository ingestSkipRuleRepository;
   private final ScanFindingRepository scanFindingRepository;
   private final ToolInstanceRepository toolInstanceRepository;
   private final ToolTypeRepository toolTypeRepository;
   private final SourceTypeRepository sourceTypeRepository;
   private final SourceTypeService sourceTypeService;
   private final VulnOrgAttributionService vulnOrgAttributionService;
   private final VulnDuplicateGuard vulnDuplicateGuard;
   private final VulnManagementService vulnManagementService;
   private final VulnAutoCloseService vulnAutoCloseService;
   private final VulnWhitelistService vulnWhitelistService;
   private final ObjectProvider<RegulatoryVulnService> regulatoryVulnServiceProvider;
   private final TaskGateService taskGateService;

   @Transactional
   public IngestBatchResultDto ingestFindings(Long scanTaskId, List<NormalizedFindingDto> findings) {
      ScanTask task = (ScanTask)this.scanTaskRepository
         .findById(scanTaskId)
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "scan task not found"));
      SyncJob job = new SyncJob();
      job.setScanTaskId(task.getId());
      job.setStatus("RUNNING");
      job.setCreatedAt(OffsetDateTime.now());
      job = (SyncJob)this.syncJobRepository.save(job);
      List<IngestSkipRule> rules = this.ingestSkipRuleRepository.findByEnabledTrueOrderByPriorityAsc();
      Set<String> batchKeys = new HashSet<>();
      List<IngestItemResultDto> items = new ArrayList<>();
      int inserted = 0;
      int updated = 0;
      int skipped = 0;
      int rejected = 0;

      for (NormalizedFindingDto finding : findings) {
         IngestItemResultDto item = this.processFinding(task, job, finding, rules, batchKeys);
         items.add(item);
         switch (item.getIngestResult()) {
            case INSERTED:
               inserted++;
               break;
            case UPDATED:
               updated++;
               break;
            case SKIPPED_EXISTING:
               skipped++;
               break;
            case REJECTED:
               rejected++;
         }
      }

      int autoClosed = this.vulnAutoCloseService.closeAbsent(task.getId(), findings);
      job.setInsertedCount(inserted);
      job.setUpdatedCount(updated);
      job.setSkippedCount(skipped);
      job.setRejectedCount(rejected);
      job.setAutoClosedCount(autoClosed);
      job.setStatus("COMPLETED");
      job.setFinishedAt(OffsetDateTime.now());
      job = (SyncJob)this.syncJobRepository.save(job);
      this.taskGateService.evaluateAfterIngest(task, job);
      return IngestBatchResultDto.builder()
         .syncJobId(job.getId())
         .inserted(inserted)
         .updated(updated)
         .skipped(skipped)
         .rejected(rejected)
         .autoClosed(autoClosed)
         .gateResult(job.getGateResult())
         .gateReason(job.getGateReason())
         .items(items)
         .build();
   }

   private IngestItemResultDto processFinding(ScanTask task, SyncJob job, NormalizedFindingDto finding, List<IngestSkipRule> rules, Set<String> batchKeys) {
      OffsetDateTime now = OffsetDateTime.now();
      this.applyTaskSnapshot(task, finding);
      String externalId = finding.getExternalId() == null ? null : finding.getExternalId().trim();
      if (externalId != null && !externalId.isEmpty()) {
         finding.setExternalId(externalId);
         VulnDuplicateGuard.FieldSnapshot fields = VulnDuplicateGuard.FieldSnapshot.of(
            finding.getExternalId(),
            finding.getVendorVulnId(),
            finding.getCveId(),
            finding.getTitle(),
            finding.getFingerprint(),
            finding.getSourceRepoUrl(),
            finding.getSourceRepoBranch(),
            finding.getAppSubsystemVersion(),
            finding.getToolInstanceId()
         );

         for (IngestSkipRule rule : rules) {
            Optional<Vulnerability> matched = this.vulnDuplicateGuard
               .matchRule(rule, finding.getAppSubsystemId(), finding.getAppSystemId(), finding.getProjectAssetId(), fields, null);
            if (!matched.isEmpty()) {
               Vulnerability existing = matched.get();
               String matchKey = MatchKeyUtil.build(rule.getScopeType(), this.resolveScopeId(rule.getScopeType(), finding), finding);
               if (batchKeys.contains(matchKey)) {
                  this.saveScanFinding(task, job, finding, matchKey, IngestResult.SKIPPED_EXISTING, existing.getId(), now);
                  return IngestItemResultDto.builder()
                     .rawFindingId(finding.getRawFindingId())
                     .ingestResult(IngestResult.SKIPPED_EXISTING)
                     .vulnerabilityId(existing.getId())
                     .matchKey(matchKey)
                     .skipRuleId(rule.getId())
                     .reason("SKIP_DUPLICATE_IN_BATCH")
                     .build();
               }

               this.updateVulnFields(existing, finding, now);
               boolean reopened = VulnDuplicateGuard.isClosedLike(existing);
               if (reopened) {
                  existing = this.vulnManagementService.reopenClosedOnRediscovery(existing, null, "工具同步命中已关闭漏洞（规则：" + rule.getName() + "），自动重开为未处置");
               } else {
                  this.vulnerabilityRepository.save(existing);
               }

               this.saveScanFinding(task, job, finding, matchKey, IngestResult.UPDATED, existing.getId(), now);
               batchKeys.add(matchKey);
               this.vulnWhitelistService.evaluateAndApply(existing);
               this.matchRegulatory(existing);
               return IngestItemResultDto.builder()
                  .rawFindingId(finding.getRawFindingId())
                  .ingestResult(IngestResult.UPDATED)
                  .vulnerabilityId(existing.getId())
                  .matchKey(matchKey)
                  .skipRuleId(rule.getId())
                  .reason(reopened ? "REOPENED_CLOSED" : "DEDUP_RULE")
                  .build();
            }
         }

         Vulnerability vuln = new Vulnerability();
         vuln.setTitle(finding.getTitle());
         vuln.setSeverityLevel(finding.getSeverityLevel());
         vuln.setDispositionStatus("PENDING");
         vuln.setVendorVulnId(finding.getVendorVulnId());
         vuln.setCveId(finding.getCveId());
         vuln.setFingerprint(finding.getFingerprint());
         vuln.setVulnType(finding.getVulnType());
         vuln.setLocation(finding.getLocation());
         vuln.setToolInstanceId(finding.getToolInstanceId());
         vuln.setExternalId(externalId);
         vuln.setProjectAssetId(finding.getProjectAssetId());
         vuln.setAppSystemId(finding.getAppSystemId());
         vuln.setAppSubsystemId(finding.getAppSubsystemId());
         vuln.setAppSubsystemVersionId(finding.getAppSubsystemVersionId());
         vuln.setAppSubsystemVersion(blankToNull(finding.getAppSubsystemVersion()));
         vuln.setSourceRepoUrl(blankToNull(finding.getSourceRepoUrl()));
         vuln.setSourceRepoBranch(blankToNull(finding.getSourceRepoBranch()));
         vuln.setSourceTypeId(this.resolveSourceTypeId(finding));
         this.applyFindingDetailFields(vuln, finding);
         this.vulnOrgAttributionService.applyOrgSnapshot(vuln, null);
         vuln.setDiscoveredAt(now);
         vuln.setCreatedAt(now);
         vuln.setUpdatedAt(now);
         vuln = (Vulnerability)this.vulnerabilityRepository.save(vuln);
         String matchKeyx = MatchKeyUtil.build(ScopeType.APP_SUBSYSTEM, finding.getAppSubsystemId(), finding);
         this.saveScanFinding(task, job, finding, matchKeyx, IngestResult.INSERTED, vuln.getId(), now);
         batchKeys.add(matchKeyx);
         this.vulnWhitelistService.evaluateAndApply(vuln);
         this.matchRegulatory(vuln);
         return IngestItemResultDto.builder()
            .rawFindingId(finding.getRawFindingId())
            .ingestResult(IngestResult.INSERTED)
            .vulnerabilityId(vuln.getId())
            .matchKey(matchKeyx)
            .build();
      } else {
         return IngestItemResultDto.builder().rawFindingId(finding.getRawFindingId()).ingestResult(IngestResult.REJECTED).reason("MISSING_EXTERNAL_ID").build();
      }
   }

   private void applyTaskSnapshot(ScanTask task, NormalizedFindingDto finding) {
      if (finding.getAppSystemId() == null) {
         finding.setAppSystemId(task.getAppSystemId());
      }

      if (finding.getAppSubsystemId() == null) {
         finding.setAppSubsystemId(task.getAppSubsystemId());
      }

      if (finding.getProjectAssetId() == null) {
         finding.setProjectAssetId(task.getProjectAssetId());
      }

      if (finding.getAppSubsystemVersionId() == null) {
         finding.setAppSubsystemVersionId(task.getAppSubsystemVersionId());
      }

      if (blankToNull(finding.getAppSubsystemVersion()) == null) {
         finding.setAppSubsystemVersion(VulnSourceIdentity.resolveVersion(task, finding));
      }

      if (blankToNull(finding.getSourceRepoUrl()) == null && blankToNull(task.getRepoUrl()) != null) {
         finding.setSourceRepoUrl(blankToNull(task.getRepoUrl()));
         finding.setSourceRepoBranch(blankToNull(task.getRepoBranch()));
      }
   }

   private static String nullSafe(String v) {
      return v == null ? "" : v;
   }

   private Long resolveScopeId(ScopeType scopeType, NormalizedFindingDto finding) {
      return switch (scopeType) {
         case APP_SUBSYSTEM -> finding.getAppSubsystemId();
         case APP_SYSTEM -> finding.getAppSystemId();
         case PROJECT -> finding.getProjectAssetId();
      };
   }

   private static boolean hasSourceTypeOverride(NormalizedFindingDto finding) {
      return finding.getSourceTypeCode() != null && !finding.getSourceTypeCode().isBlank();
   }

   private Long resolveSourceTypeId(NormalizedFindingDto finding) {
      Long fromFinding = this.sourceTypeService.resolveEnabledId(finding.getSourceTypeCode()).orElse(null);
      return fromFinding != null ? fromFinding : this.resolveSourceTypeIdFromTool(finding.getToolInstanceId());
   }

   private Long resolveSourceTypeIdFromTool(String toolInstanceCode) {
      return toolInstanceCode != null
            && !toolInstanceCode.isBlank()
            && !"manual".equalsIgnoreCase(toolInstanceCode)
            && !toolInstanceCode.toLowerCase().startsWith("manual-")
         ? this.toolInstanceRepository
            .findByCode(toolInstanceCode)
            .flatMap(ti -> this.toolTypeRepository.findById(ti.getToolTypeId()))
            .map(ToolType::getSourceTypeId)
            .orElseGet(() -> this.sourceTypeRepository.findByCode("SAST").map(SourceType::getId).orElse(null))
         : this.sourceTypeRepository.findByCode("PENTEST").map(SourceType::getId).orElse(null);
   }

   private void updateVulnFields(Vulnerability vuln, NormalizedFindingDto finding, OffsetDateTime now) {
      vuln.setTitle(finding.getTitle());
      vuln.setSeverityLevel(finding.getSeverityLevel());
      vuln.setVendorVulnId(finding.getVendorVulnId());
      vuln.setCveId(finding.getCveId());
      vuln.setFingerprint(finding.getFingerprint());
      vuln.setVulnType(finding.getVulnType());
      vuln.setLocation(finding.getLocation());
      Long resolvedType = this.resolveSourceTypeId(finding);
      if ((vuln.getSourceTypeId() == null || hasSourceTypeOverride(finding)) && resolvedType != null) {
         vuln.setSourceTypeId(resolvedType);
      }

      this.applyFindingDetailFields(vuln, finding);
      vuln.setUpdatedAt(now);
   }

   private void applyFindingDetailFields(Vulnerability vuln, NormalizedFindingDto finding) {
      if (finding.getDescription() != null) {
         vuln.setDescription(blankToNull(finding.getDescription()));
      }

      if (finding.getImpact() != null) {
         vuln.setImpact(blankToNull(finding.getImpact()));
      }

      if (finding.getRemediation() != null) {
         vuln.setRemediation(blankToNull(finding.getRemediation()));
      }

      if (finding.getCweId() != null) {
         vuln.setCweId(blankToNull(finding.getCweId()));
      }

      if (finding.getCvssScore() != null) {
         vuln.setCvssScore(finding.getCvssScore());
      }

      if (finding.getCvssVector() != null) {
         vuln.setCvssVector(blankToNull(finding.getCvssVector()));
      }

      if (finding.getGhsaId() != null) {
         vuln.setGhsaId(blankToNull(finding.getGhsaId()));
      }

      if (finding.getOsvId() != null) {
         vuln.setOsvId(blankToNull(finding.getOsvId()));
      }

      if (finding.getPublishedAt() != null) {
         vuln.setPublishedAt(finding.getPublishedAt());
      }

      if (finding.getVulnIntelStatus() != null) {
         String intel = blankToNull(finding.getVulnIntelStatus());
         vuln.setVulnIntelStatus(intel == null ? null : intel.trim().toUpperCase(Locale.ROOT));
      }

      if (finding.getAffectedVersionRange() != null) {
         vuln.setAffectedVersionRange(blankToNull(finding.getAffectedVersionRange()));
      }

      if (finding.getFixedVersion() != null) {
         vuln.setFixedVersion(blankToNull(finding.getFixedVersion()));
      }

      if (finding.getCpe() != null) {
         vuln.setCpe(blankToNull(finding.getCpe()));
      }

      if (finding.getDependencyScope() != null) {
         String scope = blankToNull(finding.getDependencyScope());
         vuln.setDependencyScope(scope == null ? null : scope.trim().toUpperCase(Locale.ROOT));
      }

      if (finding.getAttackVector() != null) {
         String av = blankToNull(finding.getAttackVector());
         vuln.setAttackVector(av == null ? null : av.trim().toUpperCase(Locale.ROOT));
      } else if (vuln.getAttackVector() == null && finding.getCvssVector() != null) {
         vuln.setAttackVector(VulnManagementService.parseAttackVector(finding.getCvssVector()));
      }

      String componentName = blankToNull(finding.getComponentName());
      String affected = blankToNull(finding.getAffectedComponent());
      if (componentName != null) {
         vuln.setComponentName(componentName);
         vuln.setAffectedComponent(affected != null ? affected : componentName);
      } else if (affected != null) {
         vuln.setAffectedComponent(affected);
         if (this.isScaSource(vuln.getSourceTypeId())) {
            vuln.setComponentName(affected);
         }
      }

      if (finding.getCustomFields() != null && !finding.getCustomFields().isEmpty()) {
         Map<String, Object> merged = new HashMap<>();
         if (vuln.getCustomFields() != null) {
            merged.putAll(vuln.getCustomFields());
         }

         merged.putAll(finding.getCustomFields());
         vuln.setCustomFields(merged);
      }
   }

   private boolean isScaSource(Long sourceTypeId) {
      return sourceTypeId == null ? false : this.sourceTypeRepository.findById(sourceTypeId).map(st -> "SCA".equalsIgnoreCase(st.getCode())).orElse(false);
   }

   private void matchRegulatory(Vulnerability vuln) {
      RegulatoryVulnService svc = (RegulatoryVulnService)this.regulatoryVulnServiceProvider.getIfAvailable();
      if (svc != null) {
         svc.matchForVulnerability(vuln);
      }
   }

   private static String blankToNull(String s) {
      return s != null && !s.isBlank() ? s.trim() : null;
   }

   private void saveScanFinding(ScanTask task, SyncJob job, NormalizedFindingDto finding, String matchKey, IngestResult result, Long vulnId, OffsetDateTime now) {
      ScanFinding sf = new ScanFinding();
      sf.setScanTaskId(task.getId());
      sf.setSyncJobId(job.getId());
      sf.setMatchKey(matchKey);
      sf.setVendorVulnId(finding.getVendorVulnId());
      sf.setCveId(finding.getCveId());
      sf.setFingerprint(finding.getFingerprint());
      sf.setAppSystemId(finding.getAppSystemId());
      sf.setAppSubsystemId(finding.getAppSubsystemId());
      sf.setIngestResult(result);
      sf.setVulnerabilityId(vulnId);
      sf.setRawFindingId(finding.getRawFindingId());
      sf.setTitle(finding.getTitle());
      sf.setSeverityLevel(finding.getSeverityLevel());
      sf.setCreatedAt(now);
      this.scanFindingRepository.save(sf);
   }

   @Generated
   public IngestService(
      final ScanTaskRepository scanTaskRepository,
      final SyncJobRepository syncJobRepository,
      final VulnerabilityRepository vulnerabilityRepository,
      final IngestSkipRuleRepository ingestSkipRuleRepository,
      final ScanFindingRepository scanFindingRepository,
      final ToolInstanceRepository toolInstanceRepository,
      final ToolTypeRepository toolTypeRepository,
      final SourceTypeRepository sourceTypeRepository,
      final SourceTypeService sourceTypeService,
      final VulnOrgAttributionService vulnOrgAttributionService,
      final VulnDuplicateGuard vulnDuplicateGuard,
      final VulnManagementService vulnManagementService,
      final VulnAutoCloseService vulnAutoCloseService,
      final VulnWhitelistService vulnWhitelistService,
      final ObjectProvider<RegulatoryVulnService> regulatoryVulnServiceProvider,
      final TaskGateService taskGateService
   ) {
      this.scanTaskRepository = scanTaskRepository;
      this.syncJobRepository = syncJobRepository;
      this.vulnerabilityRepository = vulnerabilityRepository;
      this.ingestSkipRuleRepository = ingestSkipRuleRepository;
      this.scanFindingRepository = scanFindingRepository;
      this.toolInstanceRepository = toolInstanceRepository;
      this.toolTypeRepository = toolTypeRepository;
      this.sourceTypeRepository = sourceTypeRepository;
      this.sourceTypeService = sourceTypeService;
      this.vulnOrgAttributionService = vulnOrgAttributionService;
      this.vulnDuplicateGuard = vulnDuplicateGuard;
      this.vulnManagementService = vulnManagementService;
      this.vulnAutoCloseService = vulnAutoCloseService;
      this.vulnWhitelistService = vulnWhitelistService;
      this.regulatoryVulnServiceProvider = regulatoryVulnServiceProvider;
      this.taskGateService = taskGateService;
   }
}
