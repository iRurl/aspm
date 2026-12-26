package com.vuln.platform.service;

import com.vuln.platform.domain.IngestResult;
import com.vuln.platform.domain.ScanFinding;
import com.vuln.platform.domain.SyncJob;
import com.vuln.platform.domain.Vulnerability;
import com.vuln.platform.repository.ScanFindingRepository;
import com.vuln.platform.repository.ScanTaskRepository;
import com.vuln.platform.repository.SyncJobRepository;
import com.vuln.platform.repository.VulnerabilityRepository;
import com.vuln.platform.web.dto.FindingDiffDto;
import com.vuln.platform.web.dto.FindingDiffItemDto;
import com.vuln.platform.web.dto.ScanCompareResponseDto;
import com.vuln.platform.web.dto.ScanCompareStatsDto;
import com.vuln.platform.web.dto.VulnDiffDto;
import com.vuln.platform.web.dto.VulnDiffItemDto;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.Map.Entry;
import java.util.stream.Collectors;
import lombok.Generated;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ScanCompareService {
   private final ScanTaskRepository scanTaskRepository;
   private final SyncJobRepository syncJobRepository;
   private final ScanFindingRepository scanFindingRepository;
   private final VulnerabilityRepository vulnerabilityRepository;

   @Transactional(
      readOnly = true
   )
   public ScanCompareResponseDto compare(Long baseTaskId, Long targetTaskId, String view) {
      return this.compare(baseTaskId, targetTaskId, null, null, view);
   }

   @Transactional(
      readOnly = true
   )
   public ScanCompareResponseDto compare(Long baseTaskId, Long targetTaskId, Long baseSyncJobId, Long targetSyncJobId, String view) {
      if (!this.scanTaskRepository.existsById(baseTaskId)) {
         throw new ResponseStatusException(HttpStatus.NOT_FOUND, "base scan task not found");
      } else if (!this.scanTaskRepository.existsById(targetTaskId)) {
         throw new ResponseStatusException(HttpStatus.NOT_FOUND, "target scan task not found");
      } else {
         List<ScanFinding> baseFindings = this.loadFindings(baseTaskId, baseSyncJobId);
         List<ScanFinding> targetFindings = this.loadFindings(targetTaskId, targetSyncJobId);
         Map<String, ScanFinding> baseByKey = this.indexByMatchKey(baseFindings);
         Map<String, ScanFinding> targetByKey = this.indexByMatchKey(targetFindings);
         FindingDiffDto findingDiff = null;
         VulnDiffDto vulnDiff = null;
         if ("findings".equalsIgnoreCase(view) || "both".equalsIgnoreCase(view)) {
            findingDiff = this.buildFindingDiff(baseByKey, targetByKey);
         }

         if ("vulns".equalsIgnoreCase(view) || "both".equalsIgnoreCase(view)) {
            vulnDiff = this.buildVulnDiff(baseFindings, targetFindings);
         }

         int skippedInTarget = (int)targetFindings.stream().filter(f -> f.getIngestResult() == IngestResult.SKIPPED_EXISTING).count();
         return ScanCompareResponseDto.builder()
            .baseTaskId(baseTaskId)
            .targetTaskId(targetTaskId)
            .baseSyncJobId(baseSyncJobId)
            .targetSyncJobId(targetSyncJobId)
            .view(view)
            .findingDiff(findingDiff)
            .vulnDiff(vulnDiff)
            .stats(
               ScanCompareStatsDto.builder()
                  .skippedExistingInTarget(skippedInTarget)
                  .baseFindingCount(baseFindings.size())
                  .targetFindingCount(targetFindings.size())
                  .build()
            )
            .build();
      }
   }

   private List<ScanFinding> loadFindings(Long taskId, Long syncJobId) {
      if (syncJobId == null) {
         return this.scanFindingRepository.findByScanTaskId(taskId);
      } else {
         SyncJob job = (SyncJob)this.syncJobRepository
            .findById(syncJobId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "sync job not found: " + syncJobId));
         if (!taskId.equals(job.getScanTaskId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "同步作业 #" + syncJobId + " 不属于扫描任务 #" + taskId);
         } else {
            return this.scanFindingRepository.findBySyncJobId(syncJobId);
         }
      }
   }

   private Map<String, ScanFinding> indexByMatchKey(List<ScanFinding> findings) {
      Map<String, ScanFinding> map = new LinkedHashMap<>();

      for (ScanFinding f : findings) {
         map.putIfAbsent(f.getMatchKey(), f);
      }

      return map;
   }

   private FindingDiffDto buildFindingDiff(Map<String, ScanFinding> baseByKey, Map<String, ScanFinding> targetByKey) {
      List<FindingDiffItemDto> newlyReported = new ArrayList<>();
      List<FindingDiffItemDto> reReported = new ArrayList<>();
      List<FindingDiffItemDto> notReportedAgain = new ArrayList<>();
      List<FindingDiffItemDto> updatedIngest = new ArrayList<>();

      for (Entry<String, ScanFinding> entry : targetByKey.entrySet()) {
         String key = entry.getKey();
         ScanFinding target = entry.getValue();
         ScanFinding base = baseByKey.get(key);
         if (base == null) {
            if (target.getIngestResult() == IngestResult.INSERTED) {
               newlyReported.add(this.toFindingItem(target));
            } else if (target.getIngestResult() == IngestResult.SKIPPED_EXISTING) {
               reReported.add(this.toFindingItem(target));
            } else if (target.getIngestResult() == IngestResult.UPDATED) {
               updatedIngest.add(this.toFindingItem(target));
            }
         } else {
            if (target.getIngestResult() == IngestResult.SKIPPED_EXISTING
               || target.getIngestResult() == IngestResult.UPDATED
               || base.getIngestResult() != IngestResult.REJECTED) {
               reReported.add(this.toFindingItem(target));
            }

            if (target.getIngestResult() == IngestResult.UPDATED) {
               updatedIngest.add(this.toFindingItem(target));
            }
         }
      }

      for (Entry<String, ScanFinding> entryx : baseByKey.entrySet()) {
         if (!targetByKey.containsKey(entryx.getKey())) {
            notReportedAgain.add(this.toFindingItem(entryx.getValue()));
         }
      }

      return FindingDiffDto.builder()
         .newlyReported(newlyReported)
         .reReported(reReported)
         .notReportedAgain(notReportedAgain)
         .updatedIngest(updatedIngest)
         .build();
   }

   private VulnDiffDto buildVulnDiff(List<ScanFinding> baseFindings, List<ScanFinding> targetFindings) {
      Set<Long> baseVulnIds = this.vulnIds(baseFindings);
      Set<Long> targetInsertedVulnIds = targetFindings.stream()
         .filter(f -> f.getIngestResult() == IngestResult.INSERTED && f.getVulnerabilityId() != null)
         .map(ScanFinding::getVulnerabilityId)
         .collect(Collectors.toSet());
      Set<Long> targetAllVulnIds = this.vulnIds(targetFindings);
      List<VulnDiffItemDto> added = this.loadVulnItems(targetInsertedVulnIds.stream().filter(id -> !baseVulnIds.contains(id)).collect(Collectors.toSet()));
      Set<Long> fixedIds = new HashSet<>();
      Set<Long> openIds = new HashSet<>();
      Set<Long> regressedIds = new HashSet<>();

      for (Long vulnId : this.union(baseVulnIds, targetAllVulnIds)) {
         Vulnerability v = (Vulnerability)this.vulnerabilityRepository.findById(vulnId).orElse(null);
         if (v != null) {
            boolean inBase = baseVulnIds.contains(vulnId);
            boolean inTarget = targetAllVulnIds.contains(vulnId);
            boolean closed = "CLOSED".equalsIgnoreCase(v.getDispositionStatus()) || v.getClosedAt() != null;
            if (!inTarget || !targetInsertedVulnIds.contains(vulnId) || inBase) {
               if (inBase && !inTarget && closed) {
                  fixedIds.add(vulnId);
               } else if (inBase && inTarget && !closed) {
                  openIds.add(vulnId);
               } else if (inBase && inTarget && closed) {
                  fixedIds.add(vulnId);
               } else if (!inBase && inTarget && closed) {
                  regressedIds.add(vulnId);
               }
            }
         }
      }

      return VulnDiffDto.builder()
         .added(added)
         .fixed(this.loadVulnItems(fixedIds))
         .open(this.loadVulnItems(openIds))
         .regressed(this.loadVulnItems(regressedIds))
         .build();
   }

   private Set<Long> vulnIds(List<ScanFinding> findings) {
      return findings.stream().map(ScanFinding::getVulnerabilityId).filter(Objects::nonNull).collect(Collectors.toCollection(LinkedHashSet::new));
   }

   private Set<Long> union(Set<Long> a, Set<Long> b) {
      Set<Long> all = new LinkedHashSet<>(a);
      all.addAll(b);
      return all;
   }

   private List<VulnDiffItemDto> loadVulnItems(Set<Long> ids) {
      return ids.isEmpty() ? List.of() : this.vulnerabilityRepository.findAllById(ids).stream().map(this::toVulnItem).toList();
   }

   private FindingDiffItemDto toFindingItem(ScanFinding f) {
      return FindingDiffItemDto.builder()
         .matchKey(f.getMatchKey())
         .vendorVulnId(f.getVendorVulnId())
         .title(f.getTitle())
         .severityLevel(f.getSeverityLevel())
         .ingestResult(f.getIngestResult())
         .vulnerabilityId(f.getVulnerabilityId())
         .rawFindingId(f.getRawFindingId())
         .build();
   }

   private VulnDiffItemDto toVulnItem(Vulnerability v) {
      return VulnDiffItemDto.builder()
         .vulnerabilityId(v.getId())
         .title(v.getTitle())
         .severityLevel(v.getSeverityLevel())
         .dispositionStatus(v.getDispositionStatus())
         .vendorVulnId(v.getVendorVulnId())
         .build();
   }

   @Generated
   public ScanCompareService(
      final ScanTaskRepository scanTaskRepository,
      final SyncJobRepository syncJobRepository,
      final ScanFindingRepository scanFindingRepository,
      final VulnerabilityRepository vulnerabilityRepository
   ) {
      this.scanTaskRepository = scanTaskRepository;
      this.syncJobRepository = syncJobRepository;
      this.scanFindingRepository = scanFindingRepository;
      this.vulnerabilityRepository = vulnerabilityRepository;
   }
}
