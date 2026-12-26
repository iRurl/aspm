package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.Generated;

@Entity
@Table(
   name = "ai_provider_config"
)
public class AiProviderConfig {
   @Id
   private Long id;
   @Column(
      nullable = false
   )
   private boolean enabled;
   @Column(
      name = "base_url",
      nullable = false,
      length = 512
   )
   private String baseUrl = "";
   @Column(
      name = "api_key",
      nullable = false,
      columnDefinition = "TEXT"
   )
   private String apiKey = "";
   @Column(
      nullable = false,
      length = 128
   )
   private String model = "gpt-4o-mini";
   @Column(
      name = "auth_type",
      nullable = false,
      length = 32
   )
   private String authType = "BEARER";
   @Column(
      name = "extra_headers",
      nullable = false,
      columnDefinition = "TEXT"
   )
   private String extraHeaders = "";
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
   public boolean isEnabled() {
      return this.enabled;
   }

   @Generated
   public String getBaseUrl() {
      return this.baseUrl;
   }

   @Generated
   public String getApiKey() {
      return this.apiKey;
   }

   @Generated
   public String getModel() {
      return this.model;
   }

   @Generated
   public String getAuthType() {
      return this.authType;
   }

   @Generated
   public String getExtraHeaders() {
      return this.extraHeaders;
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
   public void setEnabled(final boolean enabled) {
      this.enabled = enabled;
   }

   @Generated
   public void setBaseUrl(final String baseUrl) {
      this.baseUrl = baseUrl;
   }

   @Generated
   public void setApiKey(final String apiKey) {
      this.apiKey = apiKey;
   }

   @Generated
   public void setModel(final String model) {
      this.model = model;
   }

   @Generated
   public void setAuthType(final String authType) {
      this.authType = authType;
   }

   @Generated
   public void setExtraHeaders(final String extraHeaders) {
      this.extraHeaders = extraHeaders;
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
