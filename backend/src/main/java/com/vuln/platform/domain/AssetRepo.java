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
   name = "asset_repo"
)
public class AssetRepo {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "scope_type",
      nullable = false,
      length = 32
   )
   private String scopeType;
   @Column(
      name = "scope_id",
      nullable = false
   )
   private Long scopeId;
   @Column(
      name = "repo_type",
      nullable = false,
      length = 16
   )
   private String repoType;
   @Column(
      name = "repo_url",
      nullable = false,
      length = 1024
   )
   private String repoUrl;
   @Column(
      length = 256
   )
   private String branch;
   @Column(
      length = 256
   )
   private String username;
   @Column(
      length = 512
   )
   private String password;
   @Column(
      length = 512
   )
   private String remark;
   @Column(
      name = "created_by"
   )
   private Long createdBy;
   @Column(
      name = "updated_by"
   )
   private Long updatedBy;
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
   public String getScopeType() {
      return this.scopeType;
   }

   @Generated
   public Long getScopeId() {
      return this.scopeId;
   }

   @Generated
   public String getRepoType() {
      return this.repoType;
   }

   @Generated
   public String getRepoUrl() {
      return this.repoUrl;
   }

   @Generated
   public String getBranch() {
      return this.branch;
   }

   @Generated
   public String getUsername() {
      return this.username;
   }

   @Generated
   public String getPassword() {
      return this.password;
   }

   @Generated
   public String getRemark() {
      return this.remark;
   }

   @Generated
   public Long getCreatedBy() {
      return this.createdBy;
   }

   @Generated
   public Long getUpdatedBy() {
      return this.updatedBy;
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
   public void setScopeType(final String scopeType) {
      this.scopeType = scopeType;
   }

   @Generated
   public void setScopeId(final Long scopeId) {
      this.scopeId = scopeId;
   }

   @Generated
   public void setRepoType(final String repoType) {
      this.repoType = repoType;
   }

   @Generated
   public void setRepoUrl(final String repoUrl) {
      this.repoUrl = repoUrl;
   }

   @Generated
   public void setBranch(final String branch) {
      this.branch = branch;
   }

   @Generated
   public void setUsername(final String username) {
      this.username = username;
   }

   @Generated
   public void setPassword(final String password) {
      this.password = password;
   }

   @Generated
   public void setRemark(final String remark) {
      this.remark = remark;
   }

   @Generated
   public void setCreatedBy(final Long createdBy) {
      this.createdBy = createdBy;
   }

   @Generated
   public void setUpdatedBy(final Long updatedBy) {
      this.updatedBy = updatedBy;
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
