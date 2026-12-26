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
import lombok.Generated;

@Entity
@Table(
   name = "vuln_baseline"
)
public class VulnBaseline {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      nullable = false,
      length = 256
   )
   private String name;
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
      nullable = false,
      length = 32
   )
   private String status = "ACTIVE";
   @Column(
      columnDefinition = "TEXT"
   )
   private String description;
   @Column(
      name = "source_scan_task_id"
   )
   private Long sourceScanTaskId;
   @Column(
      name = "created_by"
   )
   private Long createdBy;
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
   public String getName() {
      return this.name;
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
   public String getStatus() {
      return this.status;
   }

   @Generated
   public String getDescription() {
      return this.description;
   }

   @Generated
   public Long getSourceScanTaskId() {
      return this.sourceScanTaskId;
   }

   @Generated
   public Long getCreatedBy() {
      return this.createdBy;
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
   public void setName(final String name) {
      this.name = name;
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
   public void setStatus(final String status) {
      this.status = status;
   }

   @Generated
   public void setDescription(final String description) {
      this.description = description;
   }

   @Generated
   public void setSourceScanTaskId(final Long sourceScanTaskId) {
      this.sourceScanTaskId = sourceScanTaskId;
   }

   @Generated
   public void setCreatedBy(final Long createdBy) {
      this.createdBy = createdBy;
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
