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
   name = "ai_prompt_override"
)
public class AiPromptOverride {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "purpose_code",
      nullable = false,
      length = 32
   )
   private String purposeCode;
   @Column(
      name = "source_type_id",
      nullable = false
   )
   private Long sourceTypeId;
   @Column(
      name = "system_prompt",
      nullable = false,
      columnDefinition = "TEXT"
   )
   private String systemPrompt = "";
   @Column(
      name = "user_template",
      nullable = false,
      columnDefinition = "TEXT"
   )
   private String userTemplate = "";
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
   public String getPurposeCode() {
      return this.purposeCode;
   }

   @Generated
   public Long getSourceTypeId() {
      return this.sourceTypeId;
   }

   @Generated
   public String getSystemPrompt() {
      return this.systemPrompt;
   }

   @Generated
   public String getUserTemplate() {
      return this.userTemplate;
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
   public void setPurposeCode(final String purposeCode) {
      this.purposeCode = purposeCode;
   }

   @Generated
   public void setSourceTypeId(final Long sourceTypeId) {
      this.sourceTypeId = sourceTypeId;
   }

   @Generated
   public void setSystemPrompt(final String systemPrompt) {
      this.systemPrompt = systemPrompt;
   }

   @Generated
   public void setUserTemplate(final String userTemplate) {
      this.userTemplate = userTemplate;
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
