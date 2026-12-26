package com.vuln.platform.service;

import com.vuln.platform.domain.AppSubsystem;
import com.vuln.platform.domain.AppSystem;
import com.vuln.platform.domain.ProjectAsset;
import com.vuln.platform.domain.ScopeType;
import com.vuln.platform.domain.VulnProfileSnapshot;
import com.vuln.platform.domain.VulnStatsDaily;
import com.vuln.platform.repository.AppSubsystemRepository;
import com.vuln.platform.repository.AppSystemRepository;
import com.vuln.platform.repository.ProjectAssetRepository;
import com.vuln.platform.repository.VulnProfileSnapshotRepository;
import com.vuln.platform.repository.VulnStatsDailyRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.stream.Collectors;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProfileStatsAggregationService {
   @Generated
   private static final Logger log = LoggerFactory.getLogger(ProfileStatsAggregationService.class);
   private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
   private final EntityManager entityManager;
   private final VulnProfileSnapshotRepository snapshotRepository;
   private final VulnStatsDailyRepository statsDailyRepository;
   private final ProjectAssetRepository projectAssetRepository;
   private final AppSystemRepository appSystemRepository;
   private final AppSubsystemRepository appSubsystemRepository;
   private final ProfileStatsCache profileStatsCache;

   @Transactional
   public int refreshAllScopes(boolean writeDaily) {
      int n = 0;

      for (ProjectAsset p : this.projectAssetRepository.findAll()) {
         this.refreshScope(ScopeType.PROJECT, p.getId(), writeDaily);
         n++;
      }

      for (AppSystem s : this.appSystemRepository.findAll()) {
         this.refreshScope(ScopeType.APP_SYSTEM, s.getId(), writeDaily);
         n++;
      }

      for (AppSubsystem sub : this.appSubsystemRepository.findAll()) {
         this.refreshScope(ScopeType.APP_SUBSYSTEM, sub.getId(), writeDaily);
         n++;
      }

      this.profileStatsCache.invalidateAll();
      log.info("Profile stats refreshed for {} scopes (writeDaily={})", n, writeDaily);
      return n;
   }

   @Transactional
   public VulnProfileSnapshot refreshScope(ScopeType scopeType, Long scopeId, boolean writeDaily) {
      ProfileStatsAggregationService.Metrics m = this.computeMetrics(scopeType, scopeId);
      List<Map<String, Object>> share = this.computeShare(scopeType, scopeId);
      OffsetDateTime now = OffsetDateTime.now();
      VulnProfileSnapshot snap = this.snapshotRepository.findByScopeTypeAndScopeId(scopeType, scopeId).orElseGet(VulnProfileSnapshot::new);
      snap.setScopeType(scopeType);
      snap.setScopeId(scopeId);
      snap.setTotalCount(m.total);
      snap.setPendingCount(m.pending);
      snap.setCriticalCount(m.critical);
      snap.setHighCount(m.high);
      snap.setMediumCount(m.medium);
      snap.setLowCount(m.low);
      snap.setNewCount30d(m.new30d);
      snap.setBaselineCount(m.baseline);
      snap.setWhitelistCount(0L);
      snap.setShareJson(share);
      snap.setComputedAt(now);
      snap = (VulnProfileSnapshot)this.snapshotRepository.save(snap);
      if (writeDaily) {
         this.upsertDaily(scopeType, scopeId, m, now);
      }

      this.profileStatsCache.invalidate(scopeType, scopeId);
      return snap;
   }

   private void upsertDaily(ScopeType scopeType, Long scopeId, ProfileStatsAggregationService.Metrics m, OffsetDateTime now) {
      LocalDate today = LocalDate.now(ZONE);
      VulnStatsDaily row = this.statsDailyRepository.findByScopeTypeAndScopeIdAndStatDate(scopeType, scopeId, today).orElseGet(VulnStatsDaily::new);
      boolean isNew = row.getId() == null;
      row.setScopeType(scopeType);
      row.setScopeId(scopeId);
      row.setStatDate(today);
      row.setNewCount(clampInt(m.newToday));
      row.setTotalCount(clampInt(m.total));
      row.setPendingCount(clampInt(m.pending));
      row.setBaselineCount(clampInt(m.baseline));
      row.setCriticalCount(clampInt(m.critical));
      row.setHighCount(clampInt(m.high));
      row.setMediumCount(clampInt(m.medium));
      row.setLowCount(clampInt(m.low));
      if (isNew) {
         row.setCreatedAt(now);
      }

      row.setUpdatedAt(now);
      this.statsDailyRepository.save(row);
   }

   private ProfileStatsAggregationService.Metrics computeMetrics(ScopeType scopeType, Long scopeId) {
      String scopeCol = scopeColumn(scopeType);
      String sql = "SELECT\n  COUNT(*) AS total,\n  COUNT(*) FILTER (WHERE disposition_status = 'PENDING') AS pending,\n  COUNT(*) FILTER (WHERE UPPER(severity_level) = 'CRITICAL') AS critical,\n  COUNT(*) FILTER (WHERE UPPER(severity_level) = 'HIGH') AS high,\n  COUNT(*) FILTER (WHERE UPPER(severity_level) = 'MEDIUM') AS medium,\n  COUNT(*) FILTER (WHERE UPPER(severity_level) = 'LOW') AS low,\n  COUNT(*) FILTER (WHERE created_at >= (NOW() - INTERVAL '30 days')) AS new_30d,\n  COUNT(*) FILTER (WHERE created_at < (NOW() - INTERVAL '30 days')) AS baseline,\n  COUNT(*) FILTER (WHERE created_at >= date_trunc('day', NOW() AT TIME ZONE 'Asia/Shanghai')\n                         AT TIME ZONE 'Asia/Shanghai') AS new_today\nFROM vulnerability\nWHERE %s = :scopeId\n  AND deleted_at IS NULL\n"
         .formatted(scopeCol);
      Query q = this.entityManager.createNativeQuery(sql);
      q.setParameter("scopeId", scopeId);
      Object[] row = (Object[])q.getSingleResult();
      return new ProfileStatsAggregationService.Metrics(
         toLong(row[0]), toLong(row[1]), toLong(row[2]), toLong(row[3]), toLong(row[4]), toLong(row[5]), toLong(row[6]), toLong(row[7]), toLong(row[8])
      );
   }

   private List<Map<String, Object>> computeShare(ScopeType scopeType, Long scopeId) {
      if (scopeType == ScopeType.PROJECT) {
         return this.computeProjectShare(scopeId);
      } else if (scopeType != ScopeType.APP_SYSTEM) {
         return List.of();
      } else {
         List<AppSubsystem> subs = this.appSubsystemRepository.findByAppSystemId(scopeId);
         if (subs.isEmpty()) {
            return List.of();
         } else {
            String sql = "SELECT app_subsystem_id, COUNT(*) AS cnt\nFROM vulnerability\nWHERE app_system_id = :scopeId AND app_subsystem_id IS NOT NULL\n  AND deleted_at IS NULL\nGROUP BY app_subsystem_id\n";
            Query q = this.entityManager.createNativeQuery(sql);
            q.setParameter("scopeId", scopeId);
            List<Object[]> rows = q.getResultList();
            Map<Long, Long> bySub = new HashMap<>();
            long total = 0L;

            for (Object[] r : rows) {
               Long sid = toLong(r[0]);
               long cnt = toLong(r[1]);
               bySub.put(sid, cnt);
               total += cnt;
            }

            if (total == 0L) {
               return List.of();
            } else {
               List<Map<String, Object>> share = new ArrayList<>();

               for (AppSubsystem sub : subs) {
                  long cnt = bySub.getOrDefault(sub.getId(), 0L);
                  Map<String, Object> item = new LinkedHashMap<>();
                  item.put("id", sub.getId());
                  item.put("type", "APP_SUBSYSTEM");
                  item.put("name", sub.getName());
                  item.put("count", cnt);
                  item.put("percent", Math.round(cnt * 100.0 / total));
                  share.add(item);
               }

               share.sort((a, b) -> Long.compare(((Number)b.get("count")).longValue(), ((Number)a.get("count")).longValue()));
               return share;
            }
         }
      }
   }

   private List<Map<String, Object>> computeProjectShare(Long projectId) {
      String sql = "SELECT app_system_id, COUNT(*) AS cnt\nFROM vulnerability\nWHERE project_asset_id = :projectId\n  AND deleted_at IS NULL\n  AND app_system_id IS NOT NULL\nGROUP BY app_system_id\n";
      Query q = this.entityManager.createNativeQuery(sql);
      q.setParameter("projectId", projectId);
      List<Object[]> rows = q.getResultList();
      if (rows.isEmpty()) {
         return List.of();
      } else {
         long total = 0L;
         Map<Long, Long> bySys = new LinkedHashMap<>();

         for (Object[] r : rows) {
            long cnt = toLong(r[1]);
            bySys.put(toLong(r[0]), cnt);
            total += cnt;
         }

         Map<Long, AppSystem> systems = this.appSystemRepository
            .findAllById(bySys.keySet())
            .stream()
            .collect(Collectors.toMap(AppSystem::getId, s -> (AppSystem)s, (a, b) -> a));
         List<Map<String, Object>> share = new ArrayList<>();

         for (Entry<Long, Long> e : bySys.entrySet()) {
            AppSystem sys = systems.get(e.getKey());
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", e.getKey());
            item.put("type", "APP_SYSTEM");
            item.put("name", sys != null ? sys.getName() : "应用#" + e.getKey());
            item.put("count", e.getValue());
            item.put("percent", Math.round(e.getValue().longValue() * 100.0 / total));
            share.add(item);
         }

         share.sort((a, b) -> Long.compare(((Number)b.get("count")).longValue(), ((Number)a.get("count")).longValue()));
         return share;
      }
   }

   private static String scopeColumn(ScopeType scopeType) {
      return switch (scopeType) {
         case PROJECT -> "project_asset_id";
         case APP_SYSTEM -> "app_system_id";
         case APP_SUBSYSTEM -> "app_subsystem_id";
      };
   }

   private static long toLong(Object v) {
      if (v == null) {
         return 0L;
      } else {
         return v instanceof Number n ? n.longValue() : Long.parseLong(v.toString());
      }
   }

   private static int clampInt(long v) {
      if (v > 2147483647L) {
         return Integer.MAX_VALUE;
      } else {
         return v < 0L ? 0 : (int)v;
      }
   }

   @Generated
   public ProfileStatsAggregationService(
      final EntityManager entityManager,
      final VulnProfileSnapshotRepository snapshotRepository,
      final VulnStatsDailyRepository statsDailyRepository,
      final ProjectAssetRepository projectAssetRepository,
      final AppSystemRepository appSystemRepository,
      final AppSubsystemRepository appSubsystemRepository,
      final ProfileStatsCache profileStatsCache
   ) {
      this.entityManager = entityManager;
      this.snapshotRepository = snapshotRepository;
      this.statsDailyRepository = statsDailyRepository;
      this.projectAssetRepository = projectAssetRepository;
      this.appSystemRepository = appSystemRepository;
      this.appSubsystemRepository = appSubsystemRepository;
      this.profileStatsCache = profileStatsCache;
   }

   private record Metrics(long total, long pending, long critical, long high, long medium, long low, long new30d, long baseline, long newToday) {
   }
}
