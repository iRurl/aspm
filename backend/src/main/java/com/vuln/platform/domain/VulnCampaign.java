package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import lombok.Generated;

@Entity
@Table(
   name = "vuln_campaign"
)
public class VulnCampaign {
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
   @Column(
      name = "group_type",
      nullable = false,
      length = 32
   )
   private String groupType;
   @Column(
      name = "group_key",
      nullable = false,
      length = 512
   )
   private String groupKey;
   @Column(
      name = "component_name",
      length = 256
   )
   private String componentName;
   @Column(
      name = "fixed_version",
      length = 128
   )
   private String fixedVersion;
   @Column(
      nullable = false
   )
   private LocalDate deadline;
   @Column(
      columnDefinition = "TEXT"
   )
   private String description;
   @Column(
      name = "include_whitelisted",
      nullable = false
   )
   private boolean includeWhitelisted;
   @Column(
      nullable = false,
      length = 32
   )
   private String status = "OPEN";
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
   @Column(
      name = "closed_at"
   )
   private OffsetDateTime closedAt;

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public String getName() {
      return this.name;
   }

   @Generated
   public String getGroupType() {
      return this.groupType;
   }

   @Generated
   public String getGroupKey() {
      return this.groupKey;
   }

   @Generated
   public String getComponentName() {
      return this.componentName;
   }

   @Generated
   public String getFixedVersion() {
      return this.fixedVersion;
   }

   @Generated
   public LocalDate getDeadline() {
      return this.deadline;
   }

   @Generated
   public String getDescription() {
      return this.description;
   }

   @Generated
   public boolean isIncludeWhitelisted() {
      return this.includeWhitelisted;
   }

   @Generated
   public String getStatus() {
      return this.status;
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
   public OffsetDateTime getClosedAt() {
      return this.closedAt;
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
   public void setGroupType(final String groupType) {
      this.groupType = groupType;
   }

   @Generated
   public void setGroupKey(final String groupKey) {
      this.groupKey = groupKey;
   }

   @Generated
   public void setComponentName(final String componentName) {
      this.componentName = componentName;
   }

   @Generated
   public void setFixedVersion(final String fixedVersion) {
      this.fixedVersion = fixedVersion;
   }

   @Generated
   public void setDeadline(final LocalDate deadline) {
      this.deadline = deadline;
   }

   @Generated
   public void setDescription(final String description) {
      this.description = description;
   }

   @Generated
   public void setIncludeWhitelisted(final boolean includeWhitelisted) {
      this.includeWhitelisted = includeWhitelisted;
   }

   @Generated
   public void setStatus(final String status) {
      this.status = status;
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

   @Generated
   public void setClosedAt(final OffsetDateTime closedAt) {
      this.closedAt = closedAt;
   }
}
