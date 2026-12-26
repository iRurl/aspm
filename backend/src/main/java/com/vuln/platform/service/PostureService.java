package com.vuln.platform.service;

import com.vuln.platform.domain.AppSystem;
import com.vuln.platform.repository.AppSystemRepository;
import com.vuln.platform.web.dto.PostureOverviewDto;
import jakarta.persistence.EntityManager;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.Generated;
import org.hibernate.query.NativeQuery;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PostureService {
   private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
   private static final ZoneOffset OFFSET = ZoneOffset.ofHours(8);
   private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ofPattern("MM-dd");
   private static final String SCOPE_SQL = "AND v.deleted_at IS NULL\nAND (\n      :allAccess = 1\n      OR (\n            (\n              v.project_asset_id IN (:projectIds)\n              OR v.app_system_id IN (:systemIds)\n              OR v.app_subsystem_id IN (:subsystemIds)\n              OR v.org_unit_id IN (:orgUnitIds)\n            )\n            AND (:sourceUnrestricted = 1 OR v.source_type_id IN (:sourceTypeIds))\n      )\n)\nAND (:hasProjectFilter = 0 OR v.project_asset_id = :projectId)\n";
   private static final String EXEMPT_SQL = "AND v.in_baseline = FALSE\nAND (v.is_whitelisted = FALSE\n     OR (v.whitelist_expires_at IS NOT NULL AND v.whitelist_expires_at <= NOW()))\n";
   private static final String PENDING_SQL = "AND UPPER(v.disposition_status) = 'PENDING' AND v.in_baseline = FALSE\nAND (v.is_whitelisted = FALSE\n     OR (v.whitelist_expires_at IS NOT NULL AND v.whitelist_expires_at <= NOW()))\n";
   private static final String OPEN_SQL = "AND UPPER(v.disposition_status) NOT IN ('CLOSED', 'FALSE_POSITIVE', 'ACCEPTED')\nAND v.in_baseline = FALSE\nAND (v.is_whitelisted = FALSE\n     OR (v.whitelist_expires_at IS NOT NULL AND v.whitelist_expires_at <= NOW()))\n";
   private static final String HIGH_SQL = "AND UPPER(v.severity_level) IN ('CRITICAL', 'HIGH', 'BLOCKER', 'MAJOR', '严重', '超危', '高危', '高')";
   private static final String CRITICAL_SQL = "AND UPPER(v.severity_level) IN ('CRITICAL', 'BLOCKER', '严重', '超危')";
   private static final String HIGH_ONLY_SQL = "AND UPPER(v.severity_level) IN ('HIGH', 'MAJOR', '高危', '高')";
   private final EntityManager entityManager;
   private final DataScopeService dataScopeService;
   private final AppSystemRepository appSystemRepository;

   @Transactional(
      readOnly = true
   )
   public PostureOverviewDto overview(Long userId, String rangeRaw, Long projectId) {
      String range = normalizeRange(rangeRaw);
      DataScopeService.EffectiveScope scope = this.dataScopeService.resolveForUser(userId);
      Long projectFilter = this.sanitizeProject(scope, projectId);
      LocalDate today = LocalDate.now(ZONE);

      LocalDate from = switch (range) {
         case "7d" -> today.minusDays(6L);
         case "90d" -> today.minusDays(89L);
         default -> today.minusDays(29L);
      };
      OffsetDateTime fromAt = from.atStartOfDay().atOffset(OFFSET);
      OffsetDateTime toExclusive = today.plusDays(1L).atStartOfDay().atOffset(OFFSET);
      boolean daily = "7d".equals(range);
      String trunc = daily ? "day" : "week";
      List<PostureService.Bucket> buckets = daily ? dailyBuckets(from, today) : weekBuckets(from, today);
      long pending = this.count(
         "SELECT COUNT(*) FROM vulnerability v WHERE 1=1 AND v.deleted_at IS NULL\nAND (\n      :allAccess = 1\n      OR (\n            (\n              v.project_asset_id IN (:projectIds)\n              OR v.app_system_id IN (:systemIds)\n              OR v.app_subsystem_id IN (:subsystemIds)\n              OR v.org_unit_id IN (:orgUnitIds)\n            )\n            AND (:sourceUnrestricted = 1 OR v.source_type_id IN (:sourceTypeIds))\n      )\n)\nAND (:hasProjectFilter = 0 OR v.project_asset_id = :projectId)\nAND UPPER(v.disposition_status) = 'PENDING' AND v.in_baseline = FALSE\nAND (v.is_whitelisted = FALSE\n     OR (v.whitelist_expires_at IS NOT NULL AND v.whitelist_expires_at <= NOW()))\n",
         scope,
         projectFilter,
         null,
         null
      );
      long highOpen = this.count(
         "SELECT COUNT(*) FROM vulnerability v WHERE 1=1 AND v.deleted_at IS NULL\nAND (\n      :allAccess = 1\n      OR (\n            (\n              v.project_asset_id IN (:projectIds)\n              OR v.app_system_id IN (:systemIds)\n              OR v.app_subsystem_id IN (:subsystemIds)\n              OR v.org_unit_id IN (:orgUnitIds)\n            )\n            AND (:sourceUnrestricted = 1 OR v.source_type_id IN (:sourceTypeIds))\n      )\n)\nAND (:hasProjectFilter = 0 OR v.project_asset_id = :projectId)\nAND UPPER(v.disposition_status) NOT IN ('CLOSED', 'FALSE_POSITIVE', 'ACCEPTED')\nAND v.in_baseline = FALSE\nAND (v.is_whitelisted = FALSE\n     OR (v.whitelist_expires_at IS NOT NULL AND v.whitelist_expires_at <= NOW()))\nAND UPPER(v.severity_level) IN ('CRITICAL', 'HIGH', 'BLOCKER', 'MAJOR', '严重', '超危', '高危', '高')",
         scope,
         projectFilter,
         null,
         null
      );
      long criticalOpen = this.count(
         "SELECT COUNT(*) FROM vulnerability v WHERE 1=1 AND v.deleted_at IS NULL\nAND (\n      :allAccess = 1\n      OR (\n            (\n              v.project_asset_id IN (:projectIds)\n              OR v.app_system_id IN (:systemIds)\n              OR v.app_subsystem_id IN (:subsystemIds)\n              OR v.org_unit_id IN (:orgUnitIds)\n            )\n            AND (:sourceUnrestricted = 1 OR v.source_type_id IN (:sourceTypeIds))\n      )\n)\nAND (:hasProjectFilter = 0 OR v.project_asset_id = :projectId)\nAND UPPER(v.disposition_status) NOT IN ('CLOSED', 'FALSE_POSITIVE', 'ACCEPTED')\nAND v.in_baseline = FALSE\nAND (v.is_whitelisted = FALSE\n     OR (v.whitelist_expires_at IS NOT NULL AND v.whitelist_expires_at <= NOW()))\nAND UPPER(v.severity_level) IN ('CRITICAL', 'BLOCKER', '严重', '超危')",
         scope,
         projectFilter,
         null,
         null
      );
      long highOnlyOpen = this.count(
         "SELECT COUNT(*) FROM vulnerability v WHERE 1=1 AND v.deleted_at IS NULL\nAND (\n      :allAccess = 1\n      OR (\n            (\n              v.project_asset_id IN (:projectIds)\n              OR v.app_system_id IN (:systemIds)\n              OR v.app_subsystem_id IN (:subsystemIds)\n              OR v.org_unit_id IN (:orgUnitIds)\n            )\n            AND (:sourceUnrestricted = 1 OR v.source_type_id IN (:sourceTypeIds))\n      )\n)\nAND (:hasProjectFilter = 0 OR v.project_asset_id = :projectId)\nAND UPPER(v.disposition_status) NOT IN ('CLOSED', 'FALSE_POSITIVE', 'ACCEPTED')\nAND v.in_baseline = FALSE\nAND (v.is_whitelisted = FALSE\n     OR (v.whitelist_expires_at IS NOT NULL AND v.whitelist_expires_at <= NOW()))\nAND UPPER(v.severity_level) IN ('HIGH', 'MAJOR', '高危', '高')",
         scope,
         projectFilter,
         null,
         null
      );
      long newCount = this.count(
         "SELECT COUNT(*) FROM vulnerability v WHERE 1=1 AND v.deleted_at IS NULL\nAND (\n      :allAccess = 1\n      OR (\n            (\n              v.project_asset_id IN (:projectIds)\n              OR v.app_system_id IN (:systemIds)\n              OR v.app_subsystem_id IN (:subsystemIds)\n              OR v.org_unit_id IN (:orgUnitIds)\n            )\n            AND (:sourceUnrestricted = 1 OR v.source_type_id IN (:sourceTypeIds))\n      )\n)\nAND (:hasProjectFilter = 0 OR v.project_asset_id = :projectId)\n AND v.created_at >= :fromAt AND v.created_at < :toEx",
         scope,
         projectFilter,
         fromAt,
         toExclusive
      );
      long closedCount = this.count(
         "SELECT COUNT(*) FROM vulnerability v WHERE 1=1 AND v.deleted_at IS NULL\nAND (\n      :allAccess = 1\n      OR (\n            (\n              v.project_asset_id IN (:projectIds)\n              OR v.app_system_id IN (:systemIds)\n              OR v.app_subsystem_id IN (:subsystemIds)\n              OR v.org_unit_id IN (:orgUnitIds)\n            )\n            AND (:sourceUnrestricted = 1 OR v.source_type_id IN (:sourceTypeIds))\n      )\n)\nAND (:hasProjectFilter = 0 OR v.project_asset_id = :projectId)\n AND v.closed_at >= :fromAt AND v.closed_at < :toEx",
         scope,
         projectFilter,
         fromAt,
         toExclusive
      );
      long regulatoryOpen = this.count(
         "SELECT COUNT(*) FROM vulnerability v WHERE 1=1 AND v.deleted_at IS NULL\nAND (\n      :allAccess = 1\n      OR (\n            (\n              v.project_asset_id IN (:projectIds)\n              OR v.app_system_id IN (:systemIds)\n              OR v.app_subsystem_id IN (:subsystemIds)\n              OR v.org_unit_id IN (:orgUnitIds)\n            )\n            AND (:sourceUnrestricted = 1 OR v.source_type_id IN (:sourceTypeIds))\n      )\n)\nAND (:hasProjectFilter = 0 OR v.project_asset_id = :projectId)\nAND UPPER(v.disposition_status) NOT IN ('CLOSED', 'FALSE_POSITIVE', 'ACCEPTED')\nAND v.in_baseline = FALSE\nAND (v.is_whitelisted = FALSE\n     OR (v.whitelist_expires_at IS NOT NULL AND v.whitelist_expires_at <= NOW()))\n AND v.is_regulatory = TRUE",
         scope,
         projectFilter,
         null,
         null
      );
      long regulatoryOverdue = this.count(
         "SELECT COUNT(*) FROM vulnerability v\nWHERE 1=1\nAND v.deleted_at IS NULL\nAND (\n      :allAccess = 1\n      OR (\n            (\n              v.project_asset_id IN (:projectIds)\n              OR v.app_system_id IN (:systemIds)\n              OR v.app_subsystem_id IN (:subsystemIds)\n              OR v.org_unit_id IN (:orgUnitIds)\n            )\n            AND (:sourceUnrestricted = 1 OR v.source_type_id IN (:sourceTypeIds))\n      )\n)\nAND (:hasProjectFilter = 0 OR v.project_asset_id = :projectId)\nAND UPPER(v.disposition_status) NOT IN ('CLOSED', 'FALSE_POSITIVE', 'ACCEPTED')\nAND v.in_baseline = FALSE\nAND (v.is_whitelisted = FALSE\n     OR (v.whitelist_expires_at IS NOT NULL AND v.whitelist_expires_at <= NOW()))\n  AND v.is_regulatory = TRUE\n  AND EXISTS (\n        SELECT 1 FROM regulatory_vuln_hit h\n        JOIN regulatory_vuln r ON r.id = h.regulatory_id\n        WHERE h.vulnerability_id = v.id\n          AND r.status = 'ACTIVE'\n          AND r.fix_deadline IS NOT NULL\n          AND r.fix_deadline < CURRENT_DATE\n  )\n",
         scope,
         projectFilter,
         null,
         null
      );
      OffsetDateTime overdueBefore = today.minusDays(7L).atStartOfDay().atOffset(OFFSET);
      long woOverdue = this.countWorkOrders(scope, projectFilter, overdueBefore, false);
      long woPendingAppr = this.countWorkOrders(scope, projectFilter, null, true);
      OffsetDateTime gateFrom = today.minusDays(6L).atStartOfDay().atOffset(OFFSET);
      long gateFail = this.countGateFail(scope, projectFilter, gateFrom, toExclusive);
      Map<LocalDate, Long> newBy = this.bucketCounts(
         "SELECT CAST(date_trunc('%s', (v.created_at AT TIME ZONE 'Asia/Shanghai')) AS date), COUNT(*)\nFROM vulnerability v WHERE 1=1\n".formatted(trunc)
            + "AND v.deleted_at IS NULL\nAND (\n      :allAccess = 1\n      OR (\n            (\n              v.project_asset_id IN (:projectIds)\n              OR v.app_system_id IN (:systemIds)\n              OR v.app_subsystem_id IN (:subsystemIds)\n              OR v.org_unit_id IN (:orgUnitIds)\n            )\n            AND (:sourceUnrestricted = 1 OR v.source_type_id IN (:sourceTypeIds))\n      )\n)\nAND (:hasProjectFilter = 0 OR v.project_asset_id = :projectId)\n  AND v.created_at >= :fromAt AND v.created_at < :toEx\nGROUP BY 1\n",
         scope,
         projectFilter,
         fromAt,
         toExclusive
      );
      Map<LocalDate, Long> closedBy = this.bucketCounts(
         "SELECT CAST(date_trunc('%s', (v.closed_at AT TIME ZONE 'Asia/Shanghai')) AS date), COUNT(*)\nFROM vulnerability v WHERE 1=1\n".formatted(trunc)
            + "AND v.deleted_at IS NULL\nAND (\n      :allAccess = 1\n      OR (\n            (\n              v.project_asset_id IN (:projectIds)\n              OR v.app_system_id IN (:systemIds)\n              OR v.app_subsystem_id IN (:subsystemIds)\n              OR v.org_unit_id IN (:orgUnitIds)\n            )\n            AND (:sourceUnrestricted = 1 OR v.source_type_id IN (:sourceTypeIds))\n      )\n)\nAND (:hasProjectFilter = 0 OR v.project_asset_id = :projectId)\n  AND v.closed_at >= :fromAt AND v.closed_at < :toEx\nGROUP BY 1\n",
         scope,
         projectFilter,
         fromAt,
         toExclusive
      );
      Map<LocalDate, Long> highNewBy = this.bucketCounts(
         "SELECT CAST(date_trunc('%s', (v.created_at AT TIME ZONE 'Asia/Shanghai')) AS date), COUNT(*)\nFROM vulnerability v WHERE 1=1\n".formatted(trunc)
            + "AND v.deleted_at IS NULL\nAND (\n      :allAccess = 1\n      OR (\n            (\n              v.project_asset_id IN (:projectIds)\n              OR v.app_system_id IN (:systemIds)\n              OR v.app_subsystem_id IN (:subsystemIds)\n              OR v.org_unit_id IN (:orgUnitIds)\n            )\n            AND (:sourceUnrestricted = 1 OR v.source_type_id IN (:sourceTypeIds))\n      )\n)\nAND (:hasProjectFilter = 0 OR v.project_asset_id = :projectId)\nAND UPPER(v.severity_level) IN ('CRITICAL', 'HIGH', 'BLOCKER', 'MAJOR', '严重', '超危', '高危', '高')  AND v.created_at >= :fromAt AND v.created_at < :toEx\nGROUP BY 1\n",
         scope,
         projectFilter,
         fromAt,
         toExclusive
      );
      Map<LocalDate, Long> highClosedBy = this.bucketCounts(
         "SELECT CAST(date_trunc('%s', (v.closed_at AT TIME ZONE 'Asia/Shanghai')) AS date), COUNT(*)\nFROM vulnerability v WHERE 1=1\n".formatted(trunc)
            + "AND v.deleted_at IS NULL\nAND (\n      :allAccess = 1\n      OR (\n            (\n              v.project_asset_id IN (:projectIds)\n              OR v.app_system_id IN (:systemIds)\n              OR v.app_subsystem_id IN (:subsystemIds)\n              OR v.org_unit_id IN (:orgUnitIds)\n            )\n            AND (:sourceUnrestricted = 1 OR v.source_type_id IN (:sourceTypeIds))\n      )\n)\nAND (:hasProjectFilter = 0 OR v.project_asset_id = :projectId)\nAND UPPER(v.severity_level) IN ('CRITICAL', 'HIGH', 'BLOCKER', 'MAJOR', '严重', '超危', '高危', '高')  AND v.closed_at >= :fromAt AND v.closed_at < :toEx\nGROUP BY 1\n",
         scope,
         projectFilter,
         fromAt,
         toExclusive
      );
      Map<LocalDate, Long> critNewBy = this.bucketCounts(
         "SELECT CAST(date_trunc('%s', (v.created_at AT TIME ZONE 'Asia/Shanghai')) AS date), COUNT(*)\nFROM vulnerability v WHERE 1=1\n".formatted(trunc)
            + "AND v.deleted_at IS NULL\nAND (\n      :allAccess = 1\n      OR (\n            (\n              v.project_asset_id IN (:projectIds)\n              OR v.app_system_id IN (:systemIds)\n              OR v.app_subsystem_id IN (:subsystemIds)\n              OR v.org_unit_id IN (:orgUnitIds)\n            )\n            AND (:sourceUnrestricted = 1 OR v.source_type_id IN (:sourceTypeIds))\n      )\n)\nAND (:hasProjectFilter = 0 OR v.project_asset_id = :projectId)\nAND UPPER(v.severity_level) IN ('CRITICAL', 'BLOCKER', '严重', '超危')  AND v.created_at >= :fromAt AND v.created_at < :toEx\nGROUP BY 1\n",
         scope,
         projectFilter,
         fromAt,
         toExclusive
      );
      Map<LocalDate, Long> critClosedBy = this.bucketCounts(
         "SELECT CAST(date_trunc('%s', (v.closed_at AT TIME ZONE 'Asia/Shanghai')) AS date), COUNT(*)\nFROM vulnerability v WHERE 1=1\n".formatted(trunc)
            + "AND v.deleted_at IS NULL\nAND (\n      :allAccess = 1\n      OR (\n            (\n              v.project_asset_id IN (:projectIds)\n              OR v.app_system_id IN (:systemIds)\n              OR v.app_subsystem_id IN (:subsystemIds)\n              OR v.org_unit_id IN (:orgUnitIds)\n            )\n            AND (:sourceUnrestricted = 1 OR v.source_type_id IN (:sourceTypeIds))\n      )\n)\nAND (:hasProjectFilter = 0 OR v.project_asset_id = :projectId)\nAND UPPER(v.severity_level) IN ('CRITICAL', 'BLOCKER', '严重', '超危')  AND v.closed_at >= :fromAt AND v.closed_at < :toEx\nGROUP BY 1\n",
         scope,
         projectFilter,
         fromAt,
         toExclusive
      );
      Map<LocalDate, Long> highOnlyNewBy = this.bucketCounts(
         "SELECT CAST(date_trunc('%s', (v.created_at AT TIME ZONE 'Asia/Shanghai')) AS date), COUNT(*)\nFROM vulnerability v WHERE 1=1\n".formatted(trunc)
            + "AND v.deleted_at IS NULL\nAND (\n      :allAccess = 1\n      OR (\n            (\n              v.project_asset_id IN (:projectIds)\n              OR v.app_system_id IN (:systemIds)\n              OR v.app_subsystem_id IN (:subsystemIds)\n              OR v.org_unit_id IN (:orgUnitIds)\n            )\n            AND (:sourceUnrestricted = 1 OR v.source_type_id IN (:sourceTypeIds))\n      )\n)\nAND (:hasProjectFilter = 0 OR v.project_asset_id = :projectId)\nAND UPPER(v.severity_level) IN ('HIGH', 'MAJOR', '高危', '高')  AND v.created_at >= :fromAt AND v.created_at < :toEx\nGROUP BY 1\n",
         scope,
         projectFilter,
         fromAt,
         toExclusive
      );
      Map<LocalDate, Long> highOnlyClosedBy = this.bucketCounts(
         "SELECT CAST(date_trunc('%s', (v.closed_at AT TIME ZONE 'Asia/Shanghai')) AS date), COUNT(*)\nFROM vulnerability v WHERE 1=1\n".formatted(trunc)
            + "AND v.deleted_at IS NULL\nAND (\n      :allAccess = 1\n      OR (\n            (\n              v.project_asset_id IN (:projectIds)\n              OR v.app_system_id IN (:systemIds)\n              OR v.app_subsystem_id IN (:subsystemIds)\n              OR v.org_unit_id IN (:orgUnitIds)\n            )\n            AND (:sourceUnrestricted = 1 OR v.source_type_id IN (:sourceTypeIds))\n      )\n)\nAND (:hasProjectFilter = 0 OR v.project_asset_id = :projectId)\nAND UPPER(v.severity_level) IN ('HIGH', 'MAJOR', '高危', '高')  AND v.closed_at >= :fromAt AND v.closed_at < :toEx\nGROUP BY 1\n",
         scope,
         projectFilter,
         fromAt,
         toExclusive
      );
      List<String> labels = buckets.stream().map(PostureService.Bucket::label).toList();
      List<Long> opened = values(buckets, newBy);
      List<Long> closed = values(buckets, closedBy);
      List<Long> stock = reconstruct(pending, opened, closed);
      long pendingWoW = 0L;
      if (stock.size() >= 2) {
         pendingWoW = pending - stock.get(stock.size() - 2);
      }

      List<Long> highOpened = values(buckets, highNewBy);
      List<Long> highClosed = values(buckets, highClosedBy);
      List<Long> critOpened = values(buckets, critNewBy);
      List<Long> critClosedSeries = values(buckets, critClosedBy);
      List<Long> highOnlyOpened = values(buckets, highOnlyNewBy);
      List<Long> highOnlyClosed = values(buckets, highOnlyClosedBy);
      return PostureOverviewDto.builder()
         .range(range)
         .from(from)
         .to(today)
         .projectId(projectFilter)
         .kpis(
            PostureOverviewDto.Kpis.builder()
               .pending(pending)
               .pendingWoW(pendingWoW)
               .highOpen(highOpen)
               .criticalOpen(criticalOpen)
               .newCount(newCount)
               .closedCount(closedCount)
               .regulatoryOpen(regulatoryOpen)
               .regulatoryOverdue(regulatoryOverdue)
               .workOrderOverdue(woOverdue)
               .workOrderPendingApproval(woPendingAppr)
               .gateFail(gateFail)
               .build()
         )
         .systemTop(this.systemTop(scope, projectFilter))
         .stockTrend(PostureOverviewDto.Series3.builder().labels(labels).stock(stock).opened(opened).closed(closed).build())
         .highNameRank(this.nameRank(scope, projectFilter))
         .highTrend(
            PostureOverviewDto.SeriesHigh.builder()
               .labels(labels)
               .criticalOpen(reconstruct(criticalOpen, critOpened, critClosedSeries))
               .highOpen(reconstruct(highOnlyOpen, highOnlyOpened, highOnlyClosed))
               .opened(highOpened)
               .closed(highClosed)
               .build()
         )
         .build();
   }

   private Long sanitizeProject(DataScopeService.EffectiveScope scope, Long projectId) {
      if (projectId == null) {
         return null;
      } else if (!this.dataScopeService.assetsInScope(scope, projectId, null, null)) {
         throw new ResponseStatusException(HttpStatus.NOT_FOUND, "project not found");
      } else {
         return projectId;
      }
   }

   private List<PostureOverviewDto.SystemTop> systemTop(DataScopeService.EffectiveScope scope, Long projectId) {
      String sql = "SELECT v.app_system_id,\n       COUNT(*) FILTER (WHERE UPPER(v.disposition_status) = 'PENDING'\n         AND v.in_baseline = FALSE\n         AND (v.is_whitelisted = FALSE\n              OR (v.whitelist_expires_at IS NOT NULL AND v.whitelist_expires_at <= NOW()))) AS pending,\n       COUNT(*) FILTER (WHERE UPPER(v.disposition_status) NOT IN ('CLOSED','FALSE_POSITIVE','ACCEPTED')\n         AND UPPER(v.severity_level) IN ('CRITICAL','HIGH')\n         AND v.in_baseline = FALSE\n         AND (v.is_whitelisted = FALSE\n              OR (v.whitelist_expires_at IS NOT NULL AND v.whitelist_expires_at <= NOW()))) AS high\nFROM vulnerability v\nWHERE 1=1\nAND v.deleted_at IS NULL\nAND (\n      :allAccess = 1\n      OR (\n            (\n              v.project_asset_id IN (:projectIds)\n              OR v.app_system_id IN (:systemIds)\n              OR v.app_subsystem_id IN (:subsystemIds)\n              OR v.org_unit_id IN (:orgUnitIds)\n            )\n            AND (:sourceUnrestricted = 1 OR v.source_type_id IN (:sourceTypeIds))\n      )\n)\nAND (:hasProjectFilter = 0 OR v.project_asset_id = :projectId)\nGROUP BY v.app_system_id\nORDER BY pending DESC, high DESC\nLIMIT 8\n";
      NativeQuery<Object[]> q = this.nativeQuery(sql);
      this.bindScope(q, scope, projectId);
      List<Object[]> rows = q.getResultList();
      List<Long> ids = new ArrayList<>();

      for (Object[] r : rows) {
         if (r[0] != null) {
            ids.add(toLong(r[0]));
         }
      }

      Map<Long, String> names = new HashMap<>();
      if (!ids.isEmpty()) {
         for (AppSystem s : this.appSystemRepository.findAllById(ids)) {
            names.put(s.getId(), s.getName());
         }
      }

      List<PostureOverviewDto.SystemTop> out = new ArrayList<>();

      for (Object[] rx : rows) {
         Long id = rx[0] == null ? null : toLong(rx[0]);
         out.add(
            PostureOverviewDto.SystemTop.builder()
               .id(id)
               .name(id == null ? "未挂应用系统" : names.getOrDefault(id, "应用#" + id))
               .pending(toLong(rx[1]))
               .high(toLong(rx[2]))
               .build()
         );
      }

      return out;
   }

   private List<PostureOverviewDto.NameRank> nameRank(DataScopeService.EffectiveScope scope, Long projectId) {
      String sql = "SELECT COALESCE(NULLIF(TRIM(v.title), ''), '未命名') AS name,\n       COUNT(*) AS open_cnt,\n       COUNT(*) FILTER (WHERE UPPER(v.severity_level) = 'CRITICAL') AS critical_cnt\nFROM vulnerability v\nWHERE 1=1\nAND v.deleted_at IS NULL\nAND (\n      :allAccess = 1\n      OR (\n            (\n              v.project_asset_id IN (:projectIds)\n              OR v.app_system_id IN (:systemIds)\n              OR v.app_subsystem_id IN (:subsystemIds)\n              OR v.org_unit_id IN (:orgUnitIds)\n            )\n            AND (:sourceUnrestricted = 1 OR v.source_type_id IN (:sourceTypeIds))\n      )\n)\nAND (:hasProjectFilter = 0 OR v.project_asset_id = :projectId)\nAND UPPER(v.disposition_status) NOT IN ('CLOSED', 'FALSE_POSITIVE', 'ACCEPTED')\nAND v.in_baseline = FALSE\nAND (v.is_whitelisted = FALSE\n     OR (v.whitelist_expires_at IS NOT NULL AND v.whitelist_expires_at <= NOW()))\nAND UPPER(v.severity_level) IN ('CRITICAL', 'HIGH', 'BLOCKER', 'MAJOR', '严重', '超危', '高危', '高')GROUP BY 1\nORDER BY open_cnt DESC, critical_cnt DESC\nLIMIT 10\n";
      NativeQuery<Object[]> q = this.nativeQuery(sql);
      this.bindScope(q, scope, projectId);
      List<PostureOverviewDto.NameRank> out = new ArrayList<>();

      for (Object[] r : q.getResultList()) {
         long crit = toLong(r[2]);
         out.add(PostureOverviewDto.NameRank.builder().name(String.valueOf(r[0])).severity(crit > 0L ? "CRITICAL" : "HIGH").open(toLong(r[1])).build());
      }

      return out;
   }

   private long countWorkOrders(DataScopeService.EffectiveScope scope, Long projectId, OffsetDateTime createdBefore, boolean pendingApprovalOnly) {
      String sql = "SELECT COUNT(DISTINCT w.id)\nFROM work_order w\nJOIN work_order_item i ON i.work_order_id = w.id AND i.active = TRUE\nJOIN vulnerability v ON v.id = i.vulnerability_id\nWHERE w.status = 'ACTIVE'\nAND v.deleted_at IS NULL\nAND (\n      :allAccess = 1\n      OR (\n            (\n              v.project_asset_id IN (:projectIds)\n              OR v.app_system_id IN (:systemIds)\n              OR v.app_subsystem_id IN (:subsystemIds)\n              OR v.org_unit_id IN (:orgUnitIds)\n            )\n            AND (:sourceUnrestricted = 1 OR v.source_type_id IN (:sourceTypeIds))\n      )\n)\nAND (:hasProjectFilter = 0 OR v.project_asset_id = :projectId)\n  AND (:hasOverdue = 0 OR (w.created_at < :overdueBefore AND w.suspended = FALSE))\n  AND (:pendingApprovalOnly = 0 OR w.pending_approval_id IS NOT NULL)\n";
      NativeQuery<?> q = this.nativeQuery(sql);
      this.bindScope(q, scope, projectId);
      q.setParameter("hasOverdue", createdBefore != null ? 1 : 0);
      q.setParameter("overdueBefore", createdBefore != null ? createdBefore : OffsetDateTime.parse("1970-01-01T00:00:00Z"));
      q.setParameter("pendingApprovalOnly", pendingApprovalOnly ? 1 : 0);
      return toLong(q.getSingleResult());
   }

   private long countGateFail(DataScopeService.EffectiveScope scope, Long projectId, OffsetDateTime fromAt, OffsetDateTime toExclusive) {
      String sql = "SELECT COUNT(*)\nFROM scan_task t\nWHERE t.gate_result = 'FAIL'\n  AND COALESCE(t.gate_evaluated_at, t.finished_at, t.created_at) >= :fromAt\n  AND COALESCE(t.gate_evaluated_at, t.finished_at, t.created_at) < :toEx\n  AND (\n        :allAccess = 1\n        OR t.project_asset_id IN (:projectIds)\n        OR t.app_system_id IN (:systemIds)\n        OR t.app_subsystem_id IN (:subsystemIds)\n  )\n  AND (:hasProjectFilter = 0 OR t.project_asset_id = :projectId)\n";
      NativeQuery<?> q = this.nativeQuery(sql);
      q.setParameter("allAccess", scope.all() ? 1 : 0);
      q.setParameterList("projectIds", nonempty(scope.projectIds()));
      q.setParameterList("systemIds", nonempty(scope.appSystemIds()));
      q.setParameterList("subsystemIds", nonempty(scope.appSubsystemIds()));
      q.setParameter("hasProjectFilter", projectId != null ? 1 : 0);
      q.setParameter("projectId", projectId != null ? projectId : -1L);
      q.setParameter("fromAt", fromAt);
      q.setParameter("toEx", toExclusive);
      return toLong(q.getSingleResult());
   }

   private long count(String sql, DataScopeService.EffectiveScope scope, Long projectId, OffsetDateTime fromAt, OffsetDateTime toExclusive) {
      NativeQuery<?> q = this.nativeQuery(sql);
      this.bindScope(q, scope, projectId);
      if (fromAt != null) {
         q.setParameter("fromAt", fromAt);
         q.setParameter("toEx", toExclusive);
      }

      return toLong(q.getSingleResult());
   }

   private Map<LocalDate, Long> bucketCounts(
      String sql, DataScopeService.EffectiveScope scope, Long projectId, OffsetDateTime fromAt, OffsetDateTime toExclusive
   ) {
      NativeQuery<Object[]> q = this.nativeQuery(sql);
      this.bindScope(q, scope, projectId);
      q.setParameter("fromAt", fromAt);
      q.setParameter("toEx", toExclusive);
      Map<LocalDate, Long> map = new LinkedHashMap<>();

      for (Object[] r : q.getResultList()) {
         if (r[0] != null) {
            LocalDate d = r[0] instanceof LocalDate ld ? ld : LocalDate.parse(String.valueOf(r[0]).substring(0, 10));
            map.put(d, toLong(r[1]));
         }
      }

      return map;
   }

   private NativeQuery<Object[]> nativeQuery(String sql) {
      return (NativeQuery<Object[]>)this.entityManager.createNativeQuery(sql).unwrap(NativeQuery.class);
   }

   private void bindScope(NativeQuery<?> q, DataScopeService.EffectiveScope scope, Long projectId) {
      q.setParameter("allAccess", scope.all() ? 1 : 0);
      q.setParameterList("projectIds", nonempty(scope.projectIds()));
      q.setParameterList("systemIds", nonempty(scope.appSystemIds()));
      q.setParameterList("subsystemIds", nonempty(scope.appSubsystemIds()));
      q.setParameterList("orgUnitIds", nonempty(scope.orgUnitIds()));
      boolean srcFree = scope.sourceTypeIds() == null || scope.sourceTypeIds().isEmpty();
      q.setParameter("sourceUnrestricted", srcFree ? 1 : 0);
      q.setParameterList("sourceTypeIds", nonempty(scope.sourceTypeIds()));
      q.setParameter("hasProjectFilter", projectId != null ? 1 : 0);
      q.setParameter("projectId", projectId != null ? projectId : -1L);
   }

   private static Collection<Long> nonempty(Set<Long> ids) {
      return (Collection<Long>)(ids != null && !ids.isEmpty() ? ids : List.of(-1L));
   }

   private static String normalizeRange(String raw) {
      return !"7d".equals(raw) && !"90d".equals(raw) ? "30d" : raw;
   }

   private static List<PostureService.Bucket> dailyBuckets(LocalDate from, LocalDate to) {
      List<PostureService.Bucket> list = new ArrayList<>();

      for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1L)) {
         list.add(new PostureService.Bucket(d.format(DAY_FMT), d));
      }

      return list;
   }

   private static List<PostureService.Bucket> weekBuckets(LocalDate from, LocalDate to) {
      LocalDate start = from.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
      List<PostureService.Bucket> list = new ArrayList<>();

      for (LocalDate d = start; !d.isAfter(to); d = d.plusWeeks(1L)) {
         list.add(new PostureService.Bucket(d.format(DAY_FMT), d));
      }

      return list;
   }

   private static List<Long> values(List<PostureService.Bucket> buckets, Map<LocalDate, Long> byDate) {
      List<Long> out = new ArrayList<>(buckets.size());

      for (PostureService.Bucket b : buckets) {
         out.add(byDate.getOrDefault(b.start(), 0L));
      }

      return out;
   }

   private static List<Long> reconstruct(long current, List<Long> opened, List<Long> closed) {
      int n = opened.size();
      List<Long> stock = new ArrayList<>(n);

      for (int i = 0; i < n; i++) {
         stock.add(0L);
      }

      if (n == 0) {
         return stock;
      } else {
         stock.set(n - 1, Math.max(current, 0L));

         for (int i = n - 2; i >= 0; i--) {
            long next = stock.get(i + 1) - opened.get(i + 1) + closed.get(i + 1);
            stock.set(i, Math.max(next, 0L));
         }

         return stock;
      }
   }

   private static long toLong(Object v) {
      if (v == null) {
         return 0L;
      } else {
         return v instanceof Number n ? n.longValue() : Long.parseLong(v.toString());
      }
   }

   @Generated
   public PostureService(final EntityManager entityManager, final DataScopeService dataScopeService, final AppSystemRepository appSystemRepository) {
      this.entityManager = entityManager;
      this.dataScopeService = dataScopeService;
      this.appSystemRepository = appSystemRepository;
   }

   private record Bucket(String label, LocalDate start) {
   }
}
