package com.vuln.platform.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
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
   name = "sys_user"
)
public class SysUser {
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
   private String username;
   @Column(
      name = "display_name",
      nullable = false
   )
   private String displayName;
   private String email;
   @Column(
      name = "org_unit_id"
   )
   private Long orgUnitId;
   @Column(
      name = "external_id",
      length = 128
   )
   private String externalId;
   @Column(
      nullable = false,
      length = 16
   )
   private String status = "ACTIVE";
   @Column(
      nullable = false,
      length = 16
   )
   private String source = "MANUAL";
   @JsonIgnore
   @Column(
      name = "password_hash",
      length = 100
   )
   private String passwordHash;
   @Column(
      name = "password_changed_at"
   )
   private OffsetDateTime passwordChangedAt;
   @Column(
      name = "must_change_password",
      nullable = false
   )
   private boolean mustChangePassword = false;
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
   public String getUsername() {
      return this.username;
   }

   @Generated
   public String getDisplayName() {
      return this.displayName;
   }

   @Generated
   public String getEmail() {
      return this.email;
   }

   @Generated
   public Long getOrgUnitId() {
      return this.orgUnitId;
   }

   @Generated
   public String getExternalId() {
      return this.externalId;
   }

   @Generated
   public String getStatus() {
      return this.status;
   }

   @Generated
   public String getSource() {
      return this.source;
   }

   @Generated
   public String getPasswordHash() {
      return this.passwordHash;
   }

   @Generated
   public OffsetDateTime getPasswordChangedAt() {
      return this.passwordChangedAt;
   }

   @Generated
   public boolean isMustChangePassword() {
      return this.mustChangePassword;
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
   public void setUsername(final String username) {
      this.username = username;
   }

   @Generated
   public void setDisplayName(final String displayName) {
      this.displayName = displayName;
   }

   @Generated
   public void setEmail(final String email) {
      this.email = email;
   }

   @Generated
   public void setOrgUnitId(final Long orgUnitId) {
      this.orgUnitId = orgUnitId;
   }

   @Generated
   public void setExternalId(final String externalId) {
      this.externalId = externalId;
   }

   @Generated
   public void setStatus(final String status) {
      this.status = status;
   }

   @Generated
   public void setSource(final String source) {
      this.source = source;
   }

   @JsonIgnore
   @Generated
   public void setPasswordHash(final String passwordHash) {
      this.passwordHash = passwordHash;
   }

   @Generated
   public void setPasswordChangedAt(final OffsetDateTime passwordChangedAt) {
      this.passwordChangedAt = passwordChangedAt;
   }

   @Generated
   public void setMustChangePassword(final boolean mustChangePassword) {
      this.mustChangePassword = mustChangePassword;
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
