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
   name = "workflow_version"
)
public class WorkflowVersion {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "workflow_id",
      nullable = false
   )
   private Long workflowId;
   @Column(
      name = "version_no",
      nullable = false
   )
   private Integer versionNo;
   @Column(
      nullable = false,
      length = 32
   )
   private String status;
   @Column(
      name = "snapshot_json",
      nullable = false,
      columnDefinition = "TEXT"
   )
   private String snapshotJson;
   @Column(
      name = "published_at"
   )
   private OffsetDateTime publishedAt;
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
   public Long getWorkflowId() {
      return this.workflowId;
   }

   @Generated
   public Integer getVersionNo() {
      return this.versionNo;
   }

   @Generated
   public String getStatus() {
      return this.status;
   }

   @Generated
   public String getSnapshotJson() {
      return this.snapshotJson;
   }

   @Generated
   public OffsetDateTime getPublishedAt() {
      return this.publishedAt;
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
   public void setWorkflowId(final Long workflowId) {
      this.workflowId = workflowId;
   }

   @Generated
   public void setVersionNo(final Integer versionNo) {
      this.versionNo = versionNo;
   }

   @Generated
   public void setStatus(final String status) {
      this.status = status;
   }

   @Generated
   public void setSnapshotJson(final String snapshotJson) {
      this.snapshotJson = snapshotJson;
   }

   @Generated
   public void setPublishedAt(final OffsetDateTime publishedAt) {
      this.publishedAt = publishedAt;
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
