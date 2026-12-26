package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.Map;
import lombok.Generated;
import org.hibernate.annotations.JdbcTypeCode;

@Entity
@Table(
   name = "raw_finding"
)
public class RawFinding {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "tool_instance_id",
      nullable = false,
      length = 64
   )
   private String toolInstanceId;
   @Column(
      name = "external_id",
      nullable = false,
      length = 1024
   )
   private String externalId;
   @JdbcTypeCode(3001)
   @Column(
      nullable = false,
      columnDefinition = "jsonb"
   )
   private Map<String, Object> payload;
   @Column(
      name = "sync_job_id"
   )
   private Long syncJobId;
   @Column(
      name = "scan_task_id"
   )
   private Long scanTaskId;
   @Column(
      name = "created_at",
      nullable = false
   )
   private OffsetDateTime createdAt;

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public String getToolInstanceId() {
      return this.toolInstanceId;
   }

   @Generated
   public String getExternalId() {
      return this.externalId;
   }

   @Generated
   public Map<String, Object> getPayload() {
      return this.payload;
   }

   @Generated
   public Long getSyncJobId() {
      return this.syncJobId;
   }

   @Generated
   public Long getScanTaskId() {
      return this.scanTaskId;
   }

   @Generated
   public OffsetDateTime getCreatedAt() {
      return this.createdAt;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setToolInstanceId(final String toolInstanceId) {
      this.toolInstanceId = toolInstanceId;
   }

   @Generated
   public void setExternalId(final String externalId) {
      this.externalId = externalId;
   }

   @Generated
   public void setPayload(final Map<String, Object> payload) {
      this.payload = payload;
   }

   @Generated
   public void setSyncJobId(final Long syncJobId) {
      this.syncJobId = syncJobId;
   }

   @Generated
   public void setScanTaskId(final Long scanTaskId) {
      this.scanTaskId = scanTaskId;
   }

   @Generated
   public void setCreatedAt(final OffsetDateTime createdAt) {
      this.createdAt = createdAt;
   }
}
