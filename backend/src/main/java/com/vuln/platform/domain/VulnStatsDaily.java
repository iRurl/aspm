package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import lombok.Generated;

@Entity
@Table(
   name = "vuln_stats_daily"
)
public class VulnStatsDaily {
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
      name = "stat_date",
      nullable = false
   )
   private LocalDate statDate;
   @Column(
      name = "new_count",
      nullable = false
   )
   private int newCount;
   @Column(
      name = "total_count",
      nullable = false
   )
   private int totalCount;
   @Column(
      name = "pending_count",
      nullable = false
   )
   private int pendingCount;
   @Column(
      name = "baseline_count",
      nullable = false
   )
   private int baselineCount;
   @Column(
      name = "critical_count",
      nullable = false
   )
   private int criticalCount;
   @Column(
      name = "high_count",
      nullable = false
   )
   private int highCount;
   @Column(
      name = "medium_count",
      nullable = false
   )
   private int mediumCount;
   @Column(
      name = "low_count",
      nullable = false
   )
   private int lowCount;
   @Column(
      name = "created_at",
      nullable = false
   )
   private OffsetDateTime createdAt;
   @Column(
      name = "updated_at",
      nullable = false
   )
   private OffsetDateTime updatedAt;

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
   public LocalDate getStatDate() {
      return this.statDate;
   }

   @Generated
   public int getNewCount() {
      return this.newCount;
   }

   @Generated
   public int getTotalCount() {
      return this.totalCount;
   }

   @Generated
   public int getPendingCount() {
      return this.pendingCount;
   }

   @Generated
   public int getBaselineCount() {
      return this.baselineCount;
   }

   @Generated
   public int getCriticalCount() {
      return this.criticalCount;
   }

   @Generated
   public int getHighCount() {
      return this.highCount;
   }

   @Generated
   public int getMediumCount() {
      return this.mediumCount;
   }

   @Generated
   public int getLowCount() {
      return this.lowCount;
   }

   @Generated
   public OffsetDateTime getCreatedAt() {
      return this.createdAt;
   }

   @Generated
   public OffsetDateTime getUpdatedAt() {
      return this.updatedAt;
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
   public void setStatDate(final LocalDate statDate) {
      this.statDate = statDate;
   }

   @Generated
   public void setNewCount(final int newCount) {
      this.newCount = newCount;
   }

   @Generated
   public void setTotalCount(final int totalCount) {
      this.totalCount = totalCount;
   }

   @Generated
   public void setPendingCount(final int pendingCount) {
      this.pendingCount = pendingCount;
   }

   @Generated
   public void setBaselineCount(final int baselineCount) {
      this.baselineCount = baselineCount;
   }

   @Generated
   public void setCriticalCount(final int criticalCount) {
      this.criticalCount = criticalCount;
   }

   @Generated
   public void setHighCount(final int highCount) {
      this.highCount = highCount;
   }

   @Generated
   public void setMediumCount(final int mediumCount) {
      this.mediumCount = mediumCount;
   }

   @Generated
   public void setLowCount(final int lowCount) {
      this.lowCount = lowCount;
   }

   @Generated
   public void setCreatedAt(final OffsetDateTime createdAt) {
      this.createdAt = createdAt;
   }

   @Generated
   public void setUpdatedAt(final OffsetDateTime updatedAt) {
      this.updatedAt = updatedAt;
   }
}
