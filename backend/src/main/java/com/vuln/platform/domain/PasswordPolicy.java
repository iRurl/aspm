package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.Generated;

@Entity
@Table(
   name = "password_policy"
)
public class PasswordPolicy {
   @Id
   private Long id;
   @Column(
      name = "min_length",
      nullable = false
   )
   private int minLength = 8;
   @Column(
      name = "require_upper",
      nullable = false
   )
   private boolean requireUpper = true;
   @Column(
      name = "require_lower",
      nullable = false
   )
   private boolean requireLower = true;
   @Column(
      name = "require_digit",
      nullable = false
   )
   private boolean requireDigit = true;
   @Column(
      name = "require_special",
      nullable = false
   )
   private boolean requireSpecial = true;
   @Column(
      name = "idle_timeout_minutes",
      nullable = false
   )
   private int idleTimeoutMinutes = 30;
   @Column(
      name = "max_lifetime_minutes",
      nullable = false
   )
   private int maxLifetimeMinutes = 480;
   @Column(
      name = "password_expire_days",
      nullable = false
   )
   private int passwordExpireDays = 0;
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
   public int getMinLength() {
      return this.minLength;
   }

   @Generated
   public boolean isRequireUpper() {
      return this.requireUpper;
   }

   @Generated
   public boolean isRequireLower() {
      return this.requireLower;
   }

   @Generated
   public boolean isRequireDigit() {
      return this.requireDigit;
   }

   @Generated
   public boolean isRequireSpecial() {
      return this.requireSpecial;
   }

   @Generated
   public int getIdleTimeoutMinutes() {
      return this.idleTimeoutMinutes;
   }

   @Generated
   public int getMaxLifetimeMinutes() {
      return this.maxLifetimeMinutes;
   }

   @Generated
   public int getPasswordExpireDays() {
      return this.passwordExpireDays;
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
   public void setMinLength(final int minLength) {
      this.minLength = minLength;
   }

   @Generated
   public void setRequireUpper(final boolean requireUpper) {
      this.requireUpper = requireUpper;
   }

   @Generated
   public void setRequireLower(final boolean requireLower) {
      this.requireLower = requireLower;
   }

   @Generated
   public void setRequireDigit(final boolean requireDigit) {
      this.requireDigit = requireDigit;
   }

   @Generated
   public void setRequireSpecial(final boolean requireSpecial) {
      this.requireSpecial = requireSpecial;
   }

   @Generated
   public void setIdleTimeoutMinutes(final int idleTimeoutMinutes) {
      this.idleTimeoutMinutes = idleTimeoutMinutes;
   }

   @Generated
   public void setMaxLifetimeMinutes(final int maxLifetimeMinutes) {
      this.maxLifetimeMinutes = maxLifetimeMinutes;
   }

   @Generated
   public void setPasswordExpireDays(final int passwordExpireDays) {
      this.passwordExpireDays = passwordExpireDays;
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
