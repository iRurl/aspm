package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.hibernate.annotations.JdbcTypeCode;

@Entity
@Table(
   name = "vuln_profile_snapshot"
)
public class VulnProfileSnapshot {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Enumerated(EnumType.STRING)
   @Column(
      name = "scope_type",
      nullable = false,
      length = 32
   )
   private ScopeType scopeType;
   @Column(
      name = "scope_id",
      nullable = false
   )
   private Long scopeId;
   @Column(
      name = "total_count",
      nullable = false
   )
   private long totalCount;
   @Column(
      name = "pending_count",
      nullable = false
   )
   private long pendingCount;
   @Column(
      name = "critical_count",
      nullable = false
   )
   private long criticalCount;
   @Column(
      name = "high_count",
      nullable = false
   )
   private long highCount;
   @Column(
      name = "medium_count",
      nullable = false
   )
   private long mediumCount;
   @Column(
      name = "low_count",
      nullable = false
   )
   private long lowCount;
   @Column(
      name = "new_count_30d",
      nullable = false
   )
   private long newCount30d;
   @Column(
      name = "baseline_count",
      nullable = false
   )
   private long baselineCount;
   @Column(
      name = "whitelist_count",
      nullable = false
   )
   private long whitelistCount;
   @JdbcTypeCode(3001)
   @Column(
      name = "share_json",
      columnDefinition = "jsonb",
      nullable = false
   )
   private List<Map<String, Object>> shareJson;
   @Column(
      name = "computed_at",
      nullable = false
   )
   private OffsetDateTime computedAt;

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public ScopeType getScopeType() {
      return this.scopeType;
   }

   @Generated
   public Long getScopeId() {
      return this.scopeId;
   }

   @Generated
   public long getTotalCount() {
      return this.totalCount;
   }

   @Generated
   public long getPendingCount() {
      return this.pendingCount;
   }

   @Generated
   public long getCriticalCount() {
      return this.criticalCount;
   }

   @Generated
   public long getHighCount() {
      return this.highCount;
   }

   @Generated
   public long getMediumCount() {
      return this.mediumCount;
   }

   @Generated
   public long getLowCount() {
      return this.lowCount;
   }

   @Generated
   public long getNewCount30d() {
      return this.newCount30d;
   }

   @Generated
   public long getBaselineCount() {
      return this.baselineCount;
   }

   @Generated
   public long getWhitelistCount() {
      return this.whitelistCount;
   }

   @Generated
   public List<Map<String, Object>> getShareJson() {
      return this.shareJson;
   }

   @Generated
   public OffsetDateTime getComputedAt() {
      return this.computedAt;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setScopeType(final ScopeType scopeType) {
      this.scopeType = scopeType;
   }

   @Generated
   public void setScopeId(final Long scopeId) {
      this.scopeId = scopeId;
   }

   @Generated
   public void setTotalCount(final long totalCount) {
      this.totalCount = totalCount;
   }

   @Generated
   public void setPendingCount(final long pendingCount) {
      this.pendingCount = pendingCount;
   }

   @Generated
   public void setCriticalCount(final long criticalCount) {
      this.criticalCount = criticalCount;
   }

   @Generated
   public void setHighCount(final long highCount) {
      this.highCount = highCount;
   }

   @Generated
   public void setMediumCount(final long mediumCount) {
      this.mediumCount = mediumCount;
   }

   @Generated
   public void setLowCount(final long lowCount) {
      this.lowCount = lowCount;
   }

   @Generated
   public void setNewCount30d(final long newCount30d) {
      this.newCount30d = newCount30d;
   }

   @Generated
   public void setBaselineCount(final long baselineCount) {
      this.baselineCount = baselineCount;
   }

   @Generated
   public void setWhitelistCount(final long whitelistCount) {
      this.whitelistCount = whitelistCount;
   }

   @Generated
   public void setShareJson(final List<Map<String, Object>> shareJson) {
      this.shareJson = shareJson;
   }

   @Generated
   public void setComputedAt(final OffsetDateTime computedAt) {
      this.computedAt = computedAt;
   }
}
