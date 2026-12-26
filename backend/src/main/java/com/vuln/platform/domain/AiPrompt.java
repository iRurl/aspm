package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.Generated;

@Entity
@Table(
   name = "ai_prompt"
)
public class AiPrompt {
   @Id
   @Column(
      length = 32
   )
   private String code;
   @Column(
      nullable = false,
      length = 128
   )
   private String name;
   @Column(
      nullable = false,
      columnDefinition = "TEXT"
   )
   private String description = "";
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
   public String getCode() {
      return this.code;
   }

   @Generated
   public String getName() {
      return this.name;
   }

   @Generated
   public String getDescription() {
      return this.description;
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
   public void setCode(final String code) {
      this.code = code;
   }

   @Generated
   public void setName(final String name) {
      this.name = name;
   }

   @Generated
   public void setDescription(final String description) {
      this.description = description;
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
