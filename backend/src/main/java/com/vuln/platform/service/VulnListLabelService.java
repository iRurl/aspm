package com.vuln.platform.service;

import com.vuln.platform.domain.AppSubsystem;
import com.vuln.platform.domain.AppSystem;
import com.vuln.platform.domain.ProjectAppSystem;
import com.vuln.platform.domain.ProjectAsset;
import com.vuln.platform.domain.ScanFinding;
import com.vuln.platform.domain.ScanTask;
import com.vuln.platform.domain.Vulnerability;
import com.vuln.platform.repository.AppSubsystemRepository;
import com.vuln.platform.repository.AppSystemRepository;
import com.vuln.platform.repository.ProjectAppSystemRepository;
import com.vuln.platform.repository.ProjectAssetRepository;
import com.vuln.platform.repository.ScanFindingRepository;
import com.vuln.platform.repository.ScanTaskRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.Generated;
import org.springframework.stereotype.Service;

@Service
public class VulnListLabelService {
   private final ProjectAssetRepository projectAssetRepository;
   private final AppSystemRepository appSystemRepository;
   private final AppSubsystemRepository appSubsystemRepository;
   private final ProjectAppSystemRepository projectAppSystemRepository;
   private final ScanFindingRepository scanFindingRepository;
   private final ScanTaskRepository scanTaskRepository;
   private final VulnTagService vulnTagService;

   public void attach(List<Vulnerability> rows) {
      if (rows != null && !rows.isEmpty()) {
         Set<Long> subIds = new LinkedHashSet<>();
         Set<Long> sysIds = new LinkedHashSet<>();
         Set<Long> projectIds = new LinkedHashSet<>();

         for (Vulnerability v : rows) {
            if (v.getAppSubsystemId() != null) {
               subIds.add(v.getAppSubsystemId());
            }

            if (v.getAppSystemId() != null) {
               sysIds.add(v.getAppSystemId());
            }

            if (v.getProjectAssetId() != null) {
               projectIds.add(v.getProjectAssetId());
            }
         }

         Map<Long, AppSubsystem> subs = byId(this.appSubsystemRepository.findAllById(subIds), AppSubsystem::getId);

         for (AppSubsystem sub : subs.values()) {
            if (sub.getAppSystemId() != null) {
               sysIds.add(sub.getAppSystemId());
            }
         }

         Map<Long, AppSystem> systems = byId(this.appSystemRepository.findAllById(sysIds), AppSystem::getId);
         Map<Long, List<Long>> projectsBySystem = new HashMap<>();
         if (!sysIds.isEmpty()) {
            for (ProjectAppSystem link : this.projectAppSystemRepository.findByAppSystemIdIn(sysIds)) {
               if (link.getProjectId() != null && link.getAppSystemId() != null) {
                  projectsBySystem.computeIfAbsent(link.getAppSystemId(), k -> new ArrayList<>()).add(link.getProjectId());
                  projectIds.add(link.getProjectId());
               }
            }
         }

         Map<Long, ScanTask> taskByVuln = this.latestTasks(rows);

         for (ScanTask task : taskByVuln.values()) {
            if (task.getProjectAssetId() != null) {
               projectIds.add(task.getProjectAssetId());
            }
         }

         Map<Long, String> projectNames = new HashMap<>();

         for (ProjectAsset project : this.projectAssetRepository.findAllById(projectIds)) {
            projectNames.put(project.getId(), blankToNull(project.getName()));
         }

         for (Vulnerability v : rows) {
            AppSubsystem subx = v.getAppSubsystemId() == null ? null : subs.get(v.getAppSubsystemId());
            Long sysId = v.getAppSystemId();
            if (sysId == null && subx != null) {
               sysId = subx.getAppSystemId();
            }

            AppSystem sys = sysId == null ? null : systems.get(sysId);
            v.setAppSystemName(sys == null ? null : blankToNull(sys.getName()));
            v.setAppSubsystemName(subx == null ? null : blankToNull(subx.getName()));
            if (v.getProjectAssetId() != null) {
               v.setProjectName(projectNames.get(v.getProjectAssetId()));
            } else if (sysId != null) {
               String joined = projectsBySystem.getOrDefault(sysId, List.of())
                  .stream()
                  .map(projectNames::get)
                  .filter(name -> name != null && !name.isBlank())
                  .distinct()
                  .sorted()
                  .collect(Collectors.joining("、"));
               v.setProjectName(joined.isEmpty() ? null : joined);
            }

            ScanTask taskx = taskByVuln.get(v.getId());
            if (v.getProjectName() == null && taskx != null && taskx.getProjectAssetId() != null) {
               v.setProjectName(projectNames.get(taskx.getProjectAssetId()));
            }

            String repoUrl = blankToNull(v.getSourceRepoUrl());
            String repoBranch = blankToNull(v.getSourceRepoBranch());
            if (repoUrl == null && taskx != null) {
               repoUrl = blankToNull(taskx.getRepoUrl());
            }

            if (repoBranch == null && taskx != null) {
               repoBranch = blankToNull(taskx.getRepoBranch());
            }

            v.setScanRepoUrl(repoUrl);
            v.setScanRepoBranch(repoBranch);
         }

         this.vulnTagService.attach(rows);
      }
   }

   private Map<Long, ScanTask> latestTasks(List<Vulnerability> rows) {
      List<Long> ids = rows.stream().map(Vulnerability::getId).filter(id -> id != null).toList();
      if (ids.isEmpty()) {
         return Map.of();
      } else {
         List<ScanFinding> findings = this.scanFindingRepository.findByVulnerabilityIdIn(ids);
         if (findings.isEmpty()) {
            return Map.of();
         } else {
            Map<Long, ScanFinding> latest = new HashMap<>();

            for (ScanFinding finding : findings) {
               if (finding.getVulnerabilityId() != null && finding.getScanTaskId() != null) {
                  ScanFinding prev = latest.get(finding.getVulnerabilityId());
                  if (prev == null || finding.getId() > prev.getId()) {
                     latest.put(finding.getVulnerabilityId(), finding);
                  }
               }
            }

            Set<Long> taskIds = latest.values().stream().map(ScanFinding::getScanTaskId).collect(Collectors.toSet());
            Map<Long, ScanTask> tasks = byId(this.scanTaskRepository.findAllById(taskIds), ScanTask::getId);
            Map<Long, ScanTask> byVuln = new HashMap<>();

            for (Entry<Long, ScanFinding> e : latest.entrySet()) {
               ScanTask task = tasks.get(e.getValue().getScanTaskId());
               if (task != null) {
                  byVuln.put(e.getKey(), task);
               }
            }

            return byVuln;
         }
      }
   }

   private static <T> Map<Long, T> byId(Iterable<T> rows, Function<T, Long> id) {
      Map<Long, T> map = new HashMap<>();
      if (rows == null) {
         return map;
      } else {
         for (T row : rows) {
            Long key = id.apply(row);
            if (key != null) {
               map.put(key, row);
            }
         }

         return map;
      }
   }

   private static String blankToNull(String value) {
      if (value == null) {
         return null;
      } else {
         String trimmed = value.trim();
         return trimmed.isEmpty() ? null : trimmed;
      }
   }

   @Generated
   public VulnListLabelService(
      final ProjectAssetRepository projectAssetRepository,
      final AppSystemRepository appSystemRepository,
      final AppSubsystemRepository appSubsystemRepository,
      final ProjectAppSystemRepository projectAppSystemRepository,
      final ScanFindingRepository scanFindingRepository,
      final ScanTaskRepository scanTaskRepository,
      final VulnTagService vulnTagService
   ) {
      this.projectAssetRepository = projectAssetRepository;
      this.appSystemRepository = appSystemRepository;
      this.appSubsystemRepository = appSubsystemRepository;
      this.projectAppSystemRepository = projectAppSystemRepository;
      this.scanFindingRepository = scanFindingRepository;
      this.scanTaskRepository = scanTaskRepository;
      this.vulnTagService = vulnTagService;
   }
}
