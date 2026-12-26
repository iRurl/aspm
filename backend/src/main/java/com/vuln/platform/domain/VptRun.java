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
   name = "vpt_run"
)
public class VptRun {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      nullable = false,
      length = 16
   )
   private String scope;
   @Column(
      name = "scope_id"
   )
   private Long scopeId;
   @Column(
      nullable = false,
      length = 16
   )
   private String status;
   @Column(
      columnDefinition = "TEXT"
   )
   private String message;
   @Column(
      name = "processed_count",
      nullable = false
   )
   private int processedCount;
   @Column(
      name = "created_at",
      nullable = false
   )
   private OffsetDateTime createdAt;
   @Column(
      name = "started_at"
   )
   private OffsetDateTime startedAt;
   @Column(
      name = "finished_at"
   )
   private OffsetDateTime finishedAt;

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public String getScope() {
      return this.scope;
   }

   @Generated
   public Long getScopeId() {
      return this.scopeId;
   }

   @Generated
   public String getStatus() {
      return this.status;
   }

   @Generated
   public String getMessage() {
      return this.message;
   }

   @Generated
   public int getProcessedCount() {
      return this.processedCount;
   }

   @Generated
   public OffsetDateTime getCreatedAt() {
      return this.createdAt;
   }

   @Generated
   public OffsetDateTime getStartedAt() {
      return this.startedAt;
   }

   @Generated
   public OffsetDateTime getFinishedAt() {
      return this.finishedAt;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setScope(final String scope) {
      this.scope = scope;
   }

   @Generated
   public void setScopeId(final Long scopeId) {
      this.scopeId = scopeId;
   }

   @Generated
   public void setStatus(final String status) {
      this.status = status;
   }

   @Generated
   public void setMessage(final String message) {
      this.message = message;
   }

   @Generated
   public void setProcessedCount(final int processedCount) {
      this.processedCount = processedCount;
   }

   @Generated
   public void setCreatedAt(final OffsetDateTime createdAt) {
      this.createdAt = createdAt;
   }

   @Generated
   public void setStartedAt(final OffsetDateTime startedAt) {
      this.startedAt = startedAt;
   }

   @Generated
   public void setFinishedAt(final OffsetDateTime finishedAt) {
      this.finishedAt = finishedAt;
   }
}
