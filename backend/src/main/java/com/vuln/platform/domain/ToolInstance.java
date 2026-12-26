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
   name = "tool_instance"
)
public class ToolInstance {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      nullable = false,
      unique = true,
      length = 64
   )
   private String code;
   @Column(
      nullable = false
   )
   private String name;
   @Column(
      name = "tool_type_id",
      nullable = false
   )
   private Long toolTypeId;
   @Column(
      name = "base_url"
   )
   private String baseUrl;
   @JdbcTypeCode(3001)
   @Column(
      name = "auth_config",
      columnDefinition = "jsonb"
   )
   private Map<String, Object> authConfig;
   @Column(
      name = "cleansing_profile_id"
   )
   private Long cleansingProfileId;
   @Column(
      nullable = false,
      length = 16
   )
   private String status = "ACTIVE";
   @Column(
      name = "integration_method",
      length = 32
   )
   private String integrationMethod = "API_PULL";
   @Column(
      name = "sync_cursor",
      length = 128
   )
   private String syncCursor;
   @Column(
      name = "last_synced_at"
   )
   private OffsetDateTime lastSyncedAt;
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
   public String getCode() {
      return this.code;
   }

   @Generated
   public String getName() {
      return this.name;
   }

   @Generated
   public Long getToolTypeId() {
      return this.toolTypeId;
   }

   @Generated
   public String getBaseUrl() {
      return this.baseUrl;
   }

   @Generated
   public Map<String, Object> getAuthConfig() {
      return this.authConfig;
   }

   @Generated
   public Long getCleansingProfileId() {
      return this.cleansingProfileId;
   }

   @Generated
   public String getStatus() {
      return this.status;
   }

   @Generated
   public String getIntegrationMethod() {
      return this.integrationMethod;
   }

   @Generated
   public String getSyncCursor() {
      return this.syncCursor;
   }

   @Generated
   public OffsetDateTime getLastSyncedAt() {
      return this.lastSyncedAt;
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
   public void setCode(final String code) {
      this.code = code;
   }

   @Generated
   public void setName(final String name) {
      this.name = name;
   }

   @Generated
   public void setToolTypeId(final Long toolTypeId) {
      this.toolTypeId = toolTypeId;
   }

   @Generated
   public void setBaseUrl(final String baseUrl) {
      this.baseUrl = baseUrl;
   }

   @Generated
   public void setAuthConfig(final Map<String, Object> authConfig) {
      this.authConfig = authConfig;
   }

   @Generated
   public void setCleansingProfileId(final Long cleansingProfileId) {
      this.cleansingProfileId = cleansingProfileId;
   }

   @Generated
   public void setStatus(final String status) {
      this.status = status;
   }

   @Generated
   public void setIntegrationMethod(final String integrationMethod) {
      this.integrationMethod = integrationMethod;
   }

   @Generated
   public void setSyncCursor(final String syncCursor) {
      this.syncCursor = syncCursor;
   }

   @Generated
   public void setLastSyncedAt(final OffsetDateTime lastSyncedAt) {
      this.lastSyncedAt = lastSyncedAt;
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
