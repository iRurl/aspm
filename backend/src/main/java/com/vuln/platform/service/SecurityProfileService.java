package com.vuln.platform.service;

import com.vuln.platform.domain.AppSubsystem;
import com.vuln.platform.domain.AppSystem;
import com.vuln.platform.domain.ProjectAppSystem;
import com.vuln.platform.domain.ProjectAsset;
import com.vuln.platform.domain.ScopeType;
import com.vuln.platform.domain.VulnStatsDaily;
import com.vuln.platform.domain.Vulnerability;
import com.vuln.platform.repository.AppSubsystemRepository;
import com.vuln.platform.repository.AppSystemRepository;
import com.vuln.platform.repository.ProjectAppSystemRepository;
import com.vuln.platform.repository.ProjectAssetRepository;
import com.vuln.platform.repository.ScanTaskRepository;
import com.vuln.platform.repository.VulnStatsDailyRepository;
import com.vuln.platform.repository.VulnerabilityRepository;
import com.vuln.platform.web.dto.SecurityProfileOverviewDto;
import com.vuln.platform.web.dto.SecurityProfileTrendsDto;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import lombok.Generated;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SecurityProfileService {
   private final ProjectAssetRepository projectAssetRepository;
   private final AppSystemRepository appSystemRepository;
   private final AppSubsystemRepository appSubsystemRepository;
   private final ProjectAppSystemRepository projectAppSystemRepository;
   private final VulnerabilityRepository vulnerabilityRepository;
   private final VulnStatsDailyRepository vulnStatsDailyRepository;
   private final ProfileStatsAggregationService profileStatsAggregationService;
   private final ScanTaskRepository scanTaskRepository;
   private final EntityManager entityManager;

   @Transactional
   public SecurityProfileOverviewDto overview(ScopeType scopeType, Long scopeId, LocalDate from, LocalDate to, String granularity) {
      this.refreshQuietly(scopeType, scopeId);
      String title = this.resolveTitle(scopeType, scopeId);
      long total = this.countTotal(scopeType, scopeId);
      long pending = this.countPending(scopeType, scopeId);
      Map<String, Object> scanStats = this.buildScanStats(scopeType, scopeId, granularity);
      Object lastScanAt = scanStats.get("lastScanAt");
      return SecurityProfileOverviewDto.builder()
         .scopeType(scopeType.name())
         .scopeId(scopeId)
         .title(title)
         .from(from)
         .to(to)
         .vulnStats(
            Map.of(
               "total",
               total,
               "critical",
               this.countSeverity(scopeType, scopeId, "CRITICAL"),
               "high",
               this.countSeverity(scopeType, scopeId, "HIGH"),
               "medium",
               this.countSeverity(scopeType, scopeId, "MEDIUM"),
               "low",
               this.countSeverity(scopeType, scopeId, "LOW"),
               "pending",
               pending,
               "newCount",
               this.countNewInRange(scopeType, scopeId, from, to),
               "baseline",
               this.countBaseline(scopeType, scopeId),
               "whitelist",
               0
            )
         )
         .scanStats(scanStats)
         .share(this.buildShare(scopeType, scopeId))
         .assetSummary(this.buildAssetSummary(scopeType, scopeId))
         .assetTree(this.buildAssetTree(scopeType, scopeId, title))
         .baselineScanAt(lastScanAt == null ? null : String.valueOf(lastScanAt))
         .build();
   }

   @Transactional
   public SecurityProfileOverviewDto overview(ScopeType scopeType, Long scopeId, LocalDate from, LocalDate to) {
      return this.overview(scopeType, scopeId, from, to, "DAY");
   }

   private Map<String, Object> buildScanStats(ScopeType scopeType, Long scopeId, String granularity) {
      String g = granularity == null ? "DAY" : granularity.toUpperCase(Locale.ROOT);

      LocalDate recentFromDate = switch (g) {
         case "WEEK" -> LocalDate.now().minusDays(6L);
         case "MONTH" -> LocalDate.now().minusDays(29L);
         case "QUARTER" -> LocalDate.now().minusDays(89L);
         default -> LocalDate.now();
      };
      OffsetDateTime recentFrom = recentFromDate.atStartOfDay().atOffset(ZoneOffset.ofHours(8));

      long totalScans = switch (scopeType) {
         case PROJECT -> this.scanTaskRepository.countByProjectAssetId(scopeId);
         case APP_SYSTEM -> this.scanTaskRepository.countByAppSystemId(scopeId);
         case APP_SUBSYSTEM -> this.scanTaskRepository.countByAppSubsystemId(scopeId);
      };

      long recentScans = switch (scopeType) {
         case PROJECT -> this.scanTaskRepository.countByProjectAssetIdAndCreatedAtGreaterThanEqual(scopeId, recentFrom);
         case APP_SYSTEM -> this.scanTaskRepository.countByAppSystemIdAndCreatedAtGreaterThanEqual(scopeId, recentFrom);
         case APP_SUBSYSTEM -> this.scanTaskRepository.countByAppSubsystemIdAndCreatedAtGreaterThanEqual(scopeId, recentFrom);
      };

      OffsetDateTime lastAt = switch (scopeType) {
         case PROJECT -> this.scanTaskRepository.findLastScanAtByProject(scopeId);
         case APP_SYSTEM -> this.scanTaskRepository.findLastScanAtByAppSystem(scopeId);
         case APP_SUBSYSTEM -> this.scanTaskRepository.findLastScanAtByAppSubsystem(scopeId);
      };
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("recentCount", recentScans);
      m.put("totalCount", totalScans);
      m.put("granularity", g);
      m.put("recentFrom", recentFromDate.toString());
      m.put("lastScanAt", lastAt == null ? null : lastAt.toString());
      return m;
   }

   @Transactional
   public SecurityProfileTrendsDto trends(ScopeType scopeType, Long scopeId, String granularity, LocalDate from, LocalDate to) {
      this.refreshQuietly(scopeType, scopeId);
      List<VulnStatsDaily> rows = this.vulnStatsDailyRepository.findRange(scopeType, scopeId, from, to);
      String g = granularity == null ? "DAY" : granularity.toUpperCase(Locale.ROOT);
      if ("WEEK".equals(g) && !rows.isEmpty()) {
         return this.aggregateWeekly(rows);
      } else if ("MONTH".equals(g) && !rows.isEmpty()) {
         return this.aggregateMonthly(rows);
      } else {
         return "QUARTER".equals(g) && !rows.isEmpty() ? this.aggregateQuarterly(rows) : this.buildDailyContinuous(rows, from, to);
      }
   }

   @Transactional(
      readOnly = true
   )
   public Page<Vulnerability> pendingVulns(ScopeType scopeType, Long scopeId, int page, int size, String keyword, String severity) {
      PageRequest pr = PageRequest.of(page, Math.min(Math.max(size, 1), 100), Sort.by(Direction.DESC, new String[]{"id"}));
      String kw = keyword == null ? null : keyword.trim();
      if (kw != null && kw.isEmpty()) {
         kw = null;
      }

      String sev = severity == null ? null : severity.trim();
      if (sev != null && sev.isEmpty()) {
         sev = null;
      }

      return this.vulnerabilityRepository.findPendingByScope(scopeType.name(), scopeId, "PENDING", kw, sev, pr);
   }

   private void refreshQuietly(ScopeType scopeType, Long scopeId) {
      try {
         this.profileStatsAggregationService.refreshScope(scopeType, scopeId, true);
      } catch (Exception var4) {
      }
   }

   private SecurityProfileTrendsDto buildDailyContinuous(List<VulnStatsDaily> rows, LocalDate from, LocalDate to) {
      Map<LocalDate, VulnStatsDaily> byDate = new LinkedHashMap<>();
      if (rows != null) {
         for (VulnStatsDaily r : rows) {
            byDate.put(r.getStatDate(), r);
         }
      }

      List<String> labels = new ArrayList<>();
      List<Integer> newVuln = new ArrayList<>();
      List<Integer> total = new ArrayList<>();
      List<Integer> pending = new ArrayList<>();
      List<Integer> baseline = new ArrayList<>();
      int lastTotal = 0;
      int lastPending = 0;
      int lastBaseline = 0;

      for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1L)) {
         labels.add(d.toString());
         VulnStatsDaily r = byDate.get(d);
         if (r != null) {
            newVuln.add(nullToZero(r.getNewCount()));
            lastTotal = nullToZero(r.getTotalCount());
            lastPending = nullToZero(r.getPendingCount());
            lastBaseline = nullToZero(r.getBaselineCount());
         } else {
            newVuln.add(0);
         }

         total.add(lastTotal);
         pending.add(lastPending);
         baseline.add(lastBaseline);
      }

      return SecurityProfileTrendsDto.builder()
         .granularity("DAY")
         .labels(labels)
         .newVuln(newVuln)
         .total(total)
         .pending(pending)
         .baseline(baseline)
         .rangeHint(from + " ~ " + to)
         .build();
   }

   private static int nullToZero(Integer v) {
      return v == null ? 0 : v;
   }

   private String resolveTitle(ScopeType scopeType, Long scopeId) {
      return switch (scopeType) {
         case PROJECT -> (String)this.projectAssetRepository.findById(scopeId).map(ProjectAsset::getName).orElseThrow(notFound());
         case APP_SYSTEM -> (String)this.appSystemRepository.findById(scopeId).map(AppSystem::getName).orElseThrow(notFound());
         case APP_SUBSYSTEM -> (String)this.appSubsystemRepository.findById(scopeId).map(AppSubsystem::getName).orElseThrow(notFound());
      };
   }

   private long countTotal(ScopeType scopeType, Long scopeId) {
      return switch (scopeType) {
         case PROJECT -> this.vulnerabilityRepository.countByProjectAssetId(scopeId);
         case APP_SYSTEM -> this.vulnerabilityRepository.countByAppSystemId(scopeId);
         case APP_SUBSYSTEM -> this.vulnerabilityRepository.countByAppSubsystemId(scopeId);
      };
   }

   private long countPending(ScopeType scopeType, Long scopeId) {
      return switch (scopeType) {
         case PROJECT -> this.vulnerabilityRepository.countByProjectAssetIdAndDispositionStatus(scopeId, "PENDING");
         case APP_SYSTEM -> this.vulnerabilityRepository.countByAppSystemIdAndDispositionStatus(scopeId, "PENDING");
         case APP_SUBSYSTEM -> this.vulnerabilityRepository.countByAppSubsystemIdAndDispositionStatus(scopeId, "PENDING");
      };
   }

   private long countSeverity(ScopeType scopeType, Long scopeId, String severity) {
      return switch (scopeType) {
         case PROJECT -> this.vulnerabilityRepository.countByProjectAssetIdAndSeverity(scopeId, severity);
         case APP_SYSTEM -> this.vulnerabilityRepository.countByAppSystemIdAndSeverity(scopeId, severity);
         case APP_SUBSYSTEM -> this.vulnerabilityRepository.countByAppSubsystemIdAndSeverity(scopeId, severity);
      };
   }

   private long countNewInRange(ScopeType scopeType, Long scopeId, LocalDate from, LocalDate to) {
      return this.vulnStatsDailyRepository.findRange(scopeType, scopeId, from, to).stream().mapToInt(VulnStatsDaily::getNewCount).sum();
   }

   private long countBaseline(ScopeType scopeType, Long scopeId) {
      List<VulnStatsDaily> latest = this.vulnStatsDailyRepository.findRange(scopeType, scopeId, LocalDate.now().minusDays(30L), LocalDate.now());
      return latest.isEmpty() ? 0L : latest.get(latest.size() - 1).getBaselineCount();
   }

   private List<Map<String, Object>> buildShare(ScopeType scopeType, Long scopeId) {
      return switch (scopeType) {
         case PROJECT -> this.buildProjectShare(scopeId);
         case APP_SYSTEM -> this.buildAppSystemShare(scopeId);
         case APP_SUBSYSTEM -> List.of();
      };
   }

   private List<Map<String, Object>> buildProjectShare(Long projectId) {
      String sysSql = "SELECT app_system_id,\n       COUNT(*) AS cnt,\n       COUNT(*) FILTER (WHERE disposition_status = 'PENDING') AS pending,\n       COUNT(*) FILTER (WHERE UPPER(severity_level) IN ('HIGH', 'CRITICAL')) AS high\nFROM vulnerability\nWHERE project_asset_id = :projectId\n  AND deleted_at IS NULL\nGROUP BY app_system_id\n";
      Query sysQ = this.entityManager.createNativeQuery(sysSql);
      sysQ.setParameter("projectId", projectId);
      List<Object[]> sysRows = sysQ.getResultList();
      Map<Long, long[]> bySystem = new LinkedHashMap<>();
      long total = 0L;
      long unassignedCount = 0L;
      long unassignedPending = 0L;
      long unassignedHigh = 0L;

      for (Object[] r : sysRows) {
         Long sysId = r[0] == null ? null : ((Number)r[0]).longValue();
         long cnt = ((Number)r[1]).longValue();
         long pending = ((Number)r[2]).longValue();
         long high = ((Number)r[3]).longValue();
         total += cnt;
         if (sysId == null) {
            unassignedCount = cnt;
            unassignedPending = pending;
            unassignedHigh = high;
         } else {
            bySystem.put(sysId, new long[]{cnt, pending, high});
         }
      }

      Set<Long> allSysIds = new LinkedHashSet<>();
      this.projectAppSystemRepository.findByProjectId(projectId).forEach(l -> allSysIds.add(l.getAppSystemId()));
      allSysIds.addAll(bySystem.keySet());
      Map<Long, AppSystem> systems = allSysIds.isEmpty()
         ? Map.of()
         : this.appSystemRepository.findAllById(allSysIds).stream().collect(Collectors.toMap(AppSystem::getId, s -> (AppSystem)s, (a, b) -> a));
      String subSql = "SELECT app_system_id, app_subsystem_id,\n       COUNT(*) AS cnt,\n       COUNT(*) FILTER (WHERE disposition_status = 'PENDING') AS pending,\n       COUNT(*) FILTER (WHERE UPPER(severity_level) IN ('HIGH', 'CRITICAL')) AS high\nFROM vulnerability\nWHERE project_asset_id = :projectId\n  AND deleted_at IS NULL\n  AND app_system_id IS NOT NULL\nGROUP BY app_system_id, app_subsystem_id\n";
      Query subQ = this.entityManager.createNativeQuery(subSql);
      subQ.setParameter("projectId", projectId);
      List<Object[]> subRows = subQ.getResultList();
      Map<Long, Map<Long, long[]>> childrenBySys = new HashMap<>();
      Set<Long> subIds = new HashSet<>();

      for (Object[] rx : subRows) {
         Long sysId = ((Number)rx[0]).longValue();
         Long subId = rx[1] == null ? null : ((Number)rx[1]).longValue();
         long cnt = ((Number)rx[2]).longValue();
         long pending = ((Number)rx[3]).longValue();
         long high = ((Number)rx[4]).longValue();
         childrenBySys.computeIfAbsent(sysId, k -> new LinkedHashMap<>()).put(subId, new long[]{cnt, pending, high});
         if (subId != null) {
            subIds.add(subId);
         }
      }

      Map<Long, AppSubsystem> subsystems = subIds.isEmpty()
         ? Map.of()
         : this.appSubsystemRepository.findAllById(subIds).stream().collect(Collectors.toMap(AppSubsystem::getId, s -> (AppSubsystem)s, (a, b) -> a));
      if (total == 0L && allSysIds.isEmpty()) {
         return List.of();
      } else {
         List<Map<String, Object>> share = new ArrayList<>();

         for (Long sysId : allSysIds) {
            AppSystem sys = systems.get(sysId);
            long[] m = bySystem.getOrDefault(sysId, new long[]{0L, 0L, 0L});
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", sysId);
            item.put("type", "APP_SYSTEM");
            item.put("name", sys != null ? sys.getName() : "应用#" + sysId);
            item.put("code", sys != null ? sys.getCode() : null);
            item.put("count", m[0]);
            item.put("pending", m[1]);
            item.put("high", m[2]);
            item.put("percent", total == 0L ? 0L : Math.round(m[0] * 100.0 / total));
            List<Map<String, Object>> children = new ArrayList<>();
            Map<Long, long[]> childMap = childrenBySys.getOrDefault(sysId, Map.of());
            List<AppSubsystem> linkedSubs = this.appSubsystemRepository.findByAppSystemId(sysId);
            Set<Long> seenSub = new HashSet<>();

            for (AppSubsystem sub : linkedSubs) {
               seenSub.add(sub.getId());
               long[] cm = childMap.getOrDefault(sub.getId(), new long[]{0L, 0L, 0L});
               children.add(childItem(sub.getId(), sub.getName(), sub.getCode(), cm, m[0]));
            }

            for (Entry<Long, long[]> e : childMap.entrySet()) {
               if (e.getKey() == null) {
                  children.add(childItem(null, "未归属系统模块", null, e.getValue(), m[0]));
               } else if (!seenSub.contains(e.getKey())) {
                  AppSubsystem sub = subsystems.get(e.getKey());
                  children.add(
                     childItem(e.getKey(), sub != null ? sub.getName() : "系统模块#" + e.getKey(), sub != null ? sub.getCode() : null, e.getValue(), m[0])
                  );
               }
            }

            children.sort((a, b) -> Long.compare(((Number)b.get("count")).longValue(), ((Number)a.get("count")).longValue()));
            item.put("children", children);
            share.add(item);
         }

         if (unassignedCount > 0L) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", null);
            item.put("type", "UNASSIGNED");
            item.put("name", "未归属应用");
            item.put("code", null);
            item.put("count", unassignedCount);
            item.put("pending", unassignedPending);
            item.put("high", unassignedHigh);
            item.put("percent", total == 0L ? 0L : Math.round(unassignedCount * 100.0 / total));
            item.put("children", List.of());
            share.add(item);
         }

         share.sort((a, b) -> Long.compare(((Number)b.get("count")).longValue(), ((Number)a.get("count")).longValue()));
         return share;
      }
   }

   private static Map<String, Object> childItem(Long id, String name, String code, long[] m, long parentTotal) {
      Map<String, Object> c = new LinkedHashMap<>();
      c.put("id", id);
      c.put("type", id == null ? "UNASSIGNED" : "APP_SUBSYSTEM");
      c.put("name", name);
      c.put("code", code);
      c.put("count", m[0]);
      c.put("pending", m[1]);
      c.put("high", m[2]);
      c.put("percent", parentTotal == 0L ? 0L : Math.round(m[0] * 100.0 / parentTotal));
      return c;
   }

   private List<Map<String, Object>> buildAppSystemShare(Long systemId) {
      List<AppSubsystem> subs = this.appSubsystemRepository.findByAppSystemId(systemId);
      long total = subs.stream().mapToLong(s -> this.vulnerabilityRepository.countByAppSubsystemId(s.getId())).sum();
      if (total == 0L) {
         return List.of();
      } else {
         List<Map<String, Object>> share = new ArrayList<>();

         for (AppSubsystem sub : subs) {
            long cnt = this.vulnerabilityRepository.countByAppSubsystemId(sub.getId());
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", sub.getId());
            item.put("type", "APP_SUBSYSTEM");
            item.put("name", sub.getName());
            item.put("code", sub.getCode());
            item.put("count", cnt);
            item.put("percent", Math.round(cnt * 100.0 / total));
            item.put("children", List.of());
            share.add(item);
         }

         share.sort((a, b) -> Long.compare(((Number)b.get("count")).longValue(), ((Number)a.get("count")).longValue()));
         return share;
      }
   }

   private Map<String, Object> buildAssetSummary(ScopeType scopeType, Long scopeId) {
      return switch (scopeType) {
         case PROJECT -> {
            List<Long> sysIds = this.projectAppSystemRepository.findByProjectId(scopeId).stream().map(ProjectAppSystem::getAppSystemId).toList();
            long subCount = sysIds.stream().mapToLong(id -> this.appSubsystemRepository.findByAppSystemId(id).size()).sum();
            yield Map.of("type", "PROJECT", "id", scopeId, "systems", sysIds.size(), "subsystems", subCount);
         }
         case APP_SYSTEM -> Map.of("type", "APP_SYSTEM", "id", scopeId, "subsystems", this.appSubsystemRepository.findByAppSystemId(scopeId).size());
         case APP_SUBSYSTEM -> Map.of("type", "APP_SUBSYSTEM", "id", scopeId);
      };
   }

   private Map<String, Object> buildAssetTree(ScopeType scopeType, Long scopeId, String title) {
      return Map.of("root", title, "type", scopeType.name(), "id", scopeId, "branches", List.of());
   }

   private SecurityProfileTrendsDto aggregateWeekly(List<VulnStatsDaily> rows) {
      Map<String, List<VulnStatsDaily>> grouped = new LinkedHashMap<>();

      for (VulnStatsDaily row : rows) {
         int week = row.getStatDate().get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
         int year = row.getStatDate().get(IsoFields.WEEK_BASED_YEAR);
         String key = year + "-W" + String.format("%02d", week);
         grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(row);
      }

      return this.buildAggregated("WEEK", grouped);
   }

   private SecurityProfileTrendsDto aggregateMonthly(List<VulnStatsDaily> rows) {
      Map<String, List<VulnStatsDaily>> grouped = new LinkedHashMap<>();

      for (VulnStatsDaily row : rows) {
         String key = row.getStatDate().getYear() + "-" + String.format("%02d", row.getStatDate().getMonthValue());
         grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(row);
      }

      return this.buildAggregated("MONTH", grouped);
   }

   private SecurityProfileTrendsDto aggregateQuarterly(List<VulnStatsDaily> rows) {
      Map<String, List<VulnStatsDaily>> grouped = new LinkedHashMap<>();

      for (VulnStatsDaily row : rows) {
         int q = (row.getStatDate().getMonthValue() - 1) / 3 + 1;
         String key = row.getStatDate().getYear() + "-Q" + q;
         grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(row);
      }

      return this.buildAggregated("QUARTER", grouped);
   }

   private SecurityProfileTrendsDto buildAggregated(String granularity, Map<String, List<VulnStatsDaily>> grouped) {
      List<String> labels = new ArrayList<>();
      List<Integer> newVuln = new ArrayList<>();
      List<Integer> total = new ArrayList<>();
      List<Integer> pending = new ArrayList<>();
      List<Integer> baseline = new ArrayList<>();

      for (Entry<String, List<VulnStatsDaily>> e : grouped.entrySet()) {
         labels.add(e.getKey());
         newVuln.add(e.getValue().stream().mapToInt(VulnStatsDaily::getNewCount).sum());
         VulnStatsDaily last = e.getValue().get(e.getValue().size() - 1);
         total.add(nullToZero(last.getTotalCount()));
         pending.add(nullToZero(last.getPendingCount()));
         baseline.add(nullToZero(last.getBaselineCount()));
      }

      return SecurityProfileTrendsDto.builder()
         .granularity(granularity)
         .labels(labels)
         .newVuln(newVuln)
         .total(total)
         .pending(pending)
         .baseline(baseline)
         .build();
   }

   private static Supplier<ResponseStatusException> notFound() {
      return () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "scope not found");
   }

   @Generated
   public SecurityProfileService(
      final ProjectAssetRepository projectAssetRepository,
      final AppSystemRepository appSystemRepository,
      final AppSubsystemRepository appSubsystemRepository,
      final ProjectAppSystemRepository projectAppSystemRepository,
      final VulnerabilityRepository vulnerabilityRepository,
      final VulnStatsDailyRepository vulnStatsDailyRepository,
      final ProfileStatsAggregationService profileStatsAggregationService,
      final ScanTaskRepository scanTaskRepository,
      final EntityManager entityManager
   ) {
      this.projectAssetRepository = projectAssetRepository;
      this.appSystemRepository = appSystemRepository;
      this.appSubsystemRepository = appSubsystemRepository;
      this.projectAppSystemRepository = projectAppSystemRepository;
      this.vulnerabilityRepository = vulnerabilityRepository;
      this.vulnStatsDailyRepository = vulnStatsDailyRepository;
      this.profileStatsAggregationService = profileStatsAggregationService;
      this.scanTaskRepository = scanTaskRepository;
      this.entityManager = entityManager;
   }
}
