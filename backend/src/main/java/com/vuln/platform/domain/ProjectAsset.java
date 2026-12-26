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
   name = "project_asset"
)
public class ProjectAsset {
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
   private String category;
   private String status;
   private String phase;
   @Column(
      name = "build_method"
   )
   private String buildMethod;
   @Column(
      name = "start_date"
   )
   private LocalDate startDate;
   @Column(
      name = "end_date"
   )
   private LocalDate endDate;
   @Column(
      columnDefinition = "TEXT"
   )
   private String description;
   @Column(
      name = "owner_dept_id"
   )
   private Long ownerDeptId;
   @Column(
      name = "pm_user_id"
   )
   private Long pmUserId;
   @Column(
      name = "tech_manager_user_id"
   )
   private Long techManagerUserId;
   @Column(
      name = "biz_manager_user_id"
   )
   private Long bizManagerUserId;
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
   public String getCategory() {
      return this.category;
   }

   @Generated
   public String getStatus() {
      return this.status;
   }

   @Generated
   public String getPhase() {
      return this.phase;
   }

   @Generated
   public String getBuildMethod() {
      return this.buildMethod;
   }

   @Generated
   public LocalDate getStartDate() {
      return this.startDate;
   }

   @Generated
   public LocalDate getEndDate() {
      return this.endDate;
   }

   @Generated
   public String getDescription() {
      return this.description;
   }

   @Generated
   public Long getOwnerDeptId() {
      return this.ownerDeptId;
   }

   @Generated
   public Long getPmUserId() {
      return this.pmUserId;
   }

   @Generated
   public Long getTechManagerUserId() {
      return this.techManagerUserId;
   }

   @Generated
   public Long getBizManagerUserId() {
      return this.bizManagerUserId;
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
   public void setCategory(final String category) {
      this.category = category;
   }

   @Generated
   public void setStatus(final String status) {
      this.status = status;
   }

   @Generated
   public void setPhase(final String phase) {
      this.phase = phase;
   }

   @Generated
   public void setBuildMethod(final String buildMethod) {
      this.buildMethod = buildMethod;
   }

   @Generated
   public void setStartDate(final LocalDate startDate) {
      this.startDate = startDate;
   }

   @Generated
   public void setEndDate(final LocalDate endDate) {
      this.endDate = endDate;
   }

   @Generated
   public void setDescription(final String description) {
      this.description = description;
   }

   @Generated
   public void setOwnerDeptId(final Long ownerDeptId) {
      this.ownerDeptId = ownerDeptId;
   }

   @Generated
   public void setPmUserId(final Long pmUserId) {
      this.pmUserId = pmUserId;
   }

   @Generated
   public void setTechManagerUserId(final Long techManagerUserId) {
      this.techManagerUserId = techManagerUserId;
   }

   @Generated
   public void setBizManagerUserId(final Long bizManagerUserId) {
      this.bizManagerUserId = bizManagerUserId;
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
