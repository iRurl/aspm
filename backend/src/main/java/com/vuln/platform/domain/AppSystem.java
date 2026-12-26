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
   name = "app_system"
)
public class AppSystem {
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
   private String status;
   @Column(
      name = "system_type"
   )
   private String systemType;
   @Column(
      columnDefinition = "TEXT"
   )
   private String description;
   @Column(
      name = "dept_id"
   )
   private Long deptId;
   @Column(
      name = "biz_dept_id"
   )
   private Long bizDeptId;
   @Column(
      name = "dev_dept_id"
   )
   private Long devDeptId;
   @Column(
      name = "owner_user_id"
   )
   private Long ownerUserId;
   @Column(
      name = "cert_level"
   )
   private String certLevel;
   @Column(
      name = "internet_facing"
   )
   private Boolean internetFacing;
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
   public String getStatus() {
      return this.status;
   }

   @Generated
   public String getSystemType() {
      return this.systemType;
   }

   @Generated
   public String getDescription() {
      return this.description;
   }

   @Generated
   public Long getDeptId() {
      return this.deptId;
   }

   @Generated
   public Long getBizDeptId() {
      return this.bizDeptId;
   }

   @Generated
   public Long getDevDeptId() {
      return this.devDeptId;
   }

   @Generated
   public Long getOwnerUserId() {
      return this.ownerUserId;
   }

   @Generated
   public String getCertLevel() {
      return this.certLevel;
   }

   @Generated
   public Boolean getInternetFacing() {
      return this.internetFacing;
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
   public void setStatus(final String status) {
      this.status = status;
   }

   @Generated
   public void setSystemType(final String systemType) {
      this.systemType = systemType;
   }

   @Generated
   public void setDescription(final String description) {
      this.description = description;
   }

   @Generated
   public void setDeptId(final Long deptId) {
      this.deptId = deptId;
   }

   @Generated
   public void setBizDeptId(final Long bizDeptId) {
      this.bizDeptId = bizDeptId;
   }

   @Generated
   public void setDevDeptId(final Long devDeptId) {
      this.devDeptId = devDeptId;
   }

   @Generated
   public void setOwnerUserId(final Long ownerUserId) {
      this.ownerUserId = ownerUserId;
   }

   @Generated
   public void setCertLevel(final String certLevel) {
      this.certLevel = certLevel;
   }

   @Generated
   public void setInternetFacing(final Boolean internetFacing) {
      this.internetFacing = internetFacing;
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
