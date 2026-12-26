package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.List;
import lombok.Generated;
import org.hibernate.annotations.JdbcTypeCode;

@Entity
@Table(
   name = "sync_job"
)
public class SyncJob {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "scan_task_id",
      nullable = false
   )
   private Long scanTaskId;
   @Column(
      nullable = false,
      length = 32
   )
   private String status;
   @Column(
      name = "inserted_count",
      nullable = false
   )
   private int insertedCount;
   @Column(
      name = "updated_count",
      nullable = false
   )
   private int updatedCount;
   @Column(
      name = "skipped_count",
      nullable = false
   )
   private int skippedCount;
   @Column(
      name = "rejected_count",
      nullable = false
   )
   private int rejectedCount;
   @Column(
      name = "auto_closed_count",
      nullable = false
   )
   private int autoClosedCount;
   @Column(
      name = "created_at",
      nullable = false
   )
   private OffsetDateTime createdAt;
   @Column(
      name = "finished_at"
   )
   private OffsetDateTime finishedAt;
   @Column(
      name = "gate_result",
      length = 16
   )
   private String gateResult;
   @Column(
      name = "gate_policy_id"
   )
   private Long gatePolicyId;
   @JdbcTypeCode(3001)
   @Column(
      name = "gate_policy_ids",
      columnDefinition = "jsonb"
   )
   private List<Long> gatePolicyIds;
   @Column(
      name = "gate_reason",
      length = 2048
   )
   private String gateReason;
   @Column(
      name = "gate_hit_count"
   )
   private Integer gateHitCount;
   @Column(
      name = "gate_evaluated_at"
   )
   private OffsetDateTime gateEvaluatedAt;

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public Long getScanTaskId() {
      return this.scanTaskId;
   }

   @Generated
   public String getStatus() {
      return this.status;
   }

   @Generated
   public int getInsertedCount() {
      return this.insertedCount;
   }

   @Generated
   public int getUpdatedCount() {
      return this.updatedCount;
   }

   @Generated
   public int getSkippedCount() {
      return this.skippedCount;
   }

   @Generated
   public int getRejectedCount() {
      return this.rejectedCount;
   }

   @Generated
   public int getAutoClosedCount() {
      return this.autoClosedCount;
   }

   @Generated
   public OffsetDateTime getCreatedAt() {
      return this.createdAt;
   }

   @Generated
   public OffsetDateTime getFinishedAt() {
      return this.finishedAt;
   }

   @Generated
   public String getGateResult() {
      return this.gateResult;
   }

   @Generated
   public Long getGatePolicyId() {
      return this.gatePolicyId;
   }

   @Generated
   public List<Long> getGatePolicyIds() {
      return this.gatePolicyIds;
   }

   @Generated
   public String getGateReason() {
      return this.gateReason;
   }

   @Generated
   public Integer getGateHitCount() {
      return this.gateHitCount;
   }

   @Generated
   public OffsetDateTime getGateEvaluatedAt() {
      return this.gateEvaluatedAt;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setScanTaskId(final Long scanTaskId) {
      this.scanTaskId = scanTaskId;
   }

   @Generated
   public void setStatus(final String status) {
      this.status = status;
   }

   @Generated
   public void setInsertedCount(final int insertedCount) {
      this.insertedCount = insertedCount;
   }

   @Generated
   public void setUpdatedCount(final int updatedCount) {
      this.updatedCount = updatedCount;
   }

   @Generated
   public void setSkippedCount(final int skippedCount) {
      this.skippedCount = skippedCount;
   }

   @Generated
   public void setRejectedCount(final int rejectedCount) {
      this.rejectedCount = rejectedCount;
   }

   @Generated
   public void setAutoClosedCount(final int autoClosedCount) {
      this.autoClosedCount = autoClosedCount;
   }

   @Generated
   public void setCreatedAt(final OffsetDateTime createdAt) {
      this.createdAt = createdAt;
   }

   @Generated
   public void setFinishedAt(final OffsetDateTime finishedAt) {
      this.finishedAt = finishedAt;
   }

   @Generated
   public void setGateResult(final String gateResult) {
      this.gateResult = gateResult;
   }

   @Generated
   public void setGatePolicyId(final Long gatePolicyId) {
      this.gatePolicyId = gatePolicyId;
   }

   @Generated
   public void setGatePolicyIds(final List<Long> gatePolicyIds) {
      this.gatePolicyIds = gatePolicyIds;
   }

   @Generated
   public void setGateReason(final String gateReason) {
      this.gateReason = gateReason;
   }

   @Generated
   public void setGateHitCount(final Integer gateHitCount) {
      this.gateHitCount = gateHitCount;
   }

   @Generated
   public void setGateEvaluatedAt(final OffsetDateTime gateEvaluatedAt) {
      this.gateEvaluatedAt = gateEvaluatedAt;
   }
}
