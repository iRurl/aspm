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
   name = "workflow"
)
public class Workflow {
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
      columnDefinition = "TEXT"
   )
   private String description;
   @Column(
      nullable = false
   )
   private Boolean enabled = true;
   @Column(
      name = "is_default",
      nullable = false
   )
   private Boolean isDefault = false;
   @Column(
      name = "allow_transition_attachment",
      nullable = false
   )
   private Boolean allowTransitionAttachment = true;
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
   public String getDescription() {
      return this.description;
   }

   @Generated
   public Boolean getEnabled() {
      return this.enabled;
   }

   @Generated
   public Boolean getIsDefault() {
      return this.isDefault;
   }

   @Generated
   public Boolean getAllowTransitionAttachment() {
      return this.allowTransitionAttachment;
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
   public void setDescription(final String description) {
      this.description = description;
   }

   @Generated
   public void setEnabled(final Boolean enabled) {
      this.enabled = enabled;
   }

   @Generated
   public void setIsDefault(final Boolean isDefault) {
      this.isDefault = isDefault;
   }

   @Generated
   public void setAllowTransitionAttachment(final Boolean allowTransitionAttachment) {
      this.allowTransitionAttachment = allowTransitionAttachment;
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
