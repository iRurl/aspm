package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.Generated;

@Entity
@Table(
   name = "task_gate_trigger_log"
)
public class TaskGateTriggerLog {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "policy_id",
      nullable = false
   )
   private Long policyId;
   @Column(
      name = "scan_task_id"
   )
   private Long scanTaskId;
   @Column(
      name = "sync_job_id"
   )
   private Long syncJobId;
   @Column(
      name = "task_name",
      length = 256
   )
   private String taskName;
   @Column(
      name = "triggered_at",
      nullable = false
   )
   private OffsetDateTime triggeredAt;
   @Column(
      nullable = false,
      length = 16
   )
   private String result = "FAIL";
   @Column(
      length = 2048
   )
   private String reason;
   @Column(
      name = "hit_count",
      nullable = false
   )
   private int hitCount;
   @Column(
      name = "count_scope",
      length = 32
   )
   private String countScope;

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public Long getPolicyId() {
      return this.policyId;
   }

   @Generated
   public Long getScanTaskId() {
      return this.scanTaskId;
   }

   @Generated
   public Long getSyncJobId() {
      return this.syncJobId;
   }

   @Generated
   public String getTaskName() {
      return this.taskName;
   }

   @Generated
   public OffsetDateTime getTriggeredAt() {
      return this.triggeredAt;
   }

   @Generated
   public String getResult() {
      return this.result;
   }

   @Generated
   public String getReason() {
      return this.reason;
   }

   @Generated
   public int getHitCount() {
      return this.hitCount;
   }

   @Generated
   public String getCountScope() {
      return this.countScope;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setPolicyId(final Long policyId) {
      this.policyId = policyId;
   }

   @Generated
   public void setScanTaskId(final Long scanTaskId) {
      this.scanTaskId = scanTaskId;
   }

   @Generated
   public void setSyncJobId(final Long syncJobId) {
      this.syncJobId = syncJobId;
   }

   @Generated
   public void setTaskName(final String taskName) {
      this.taskName = taskName;
   }

   @Generated
   public void setTriggeredAt(final OffsetDateTime triggeredAt) {
      this.triggeredAt = triggeredAt;
   }

   @Generated
   public void setResult(final String result) {
      this.result = result;
   }

   @Generated
   public void setReason(final String reason) {
      this.reason = reason;
   }

   @Generated
   public void setHitCount(final int hitCount) {
      this.hitCount = hitCount;
   }

   @Generated
   public void setCountScope(final String countScope) {
      this.countScope = countScope;
   }
}
