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
   name = "app_subsystem_version"
)
public class AppSubsystemVersion {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "app_subsystem_id",
      nullable = false
   )
   private Long appSubsystemId;
   @Column(
      nullable = false,
      length = 64
   )
   private String version;
   @Column(
      length = 512
   )
   private String remark;
   @Column(
      name = "is_latest",
      nullable = false
   )
   private boolean latest;
   @Column(
      name = "released_at"
   )
   private OffsetDateTime releasedAt;
   @Column(
      name = "created_by"
   )
   private Long createdBy;
   @Column(
      name = "created_at",
      nullable = false
   )
   private OffsetDateTime createdAt;

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public Long getAppSubsystemId() {
      return this.appSubsystemId;
   }

   @Generated
   public String getVersion() {
      return this.version;
   }

   @Generated
   public String getRemark() {
      return this.remark;
   }

   @Generated
   public boolean isLatest() {
      return this.latest;
   }

   @Generated
   public OffsetDateTime getReleasedAt() {
      return this.releasedAt;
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
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setAppSubsystemId(final Long appSubsystemId) {
      this.appSubsystemId = appSubsystemId;
   }

   @Generated
   public void setVersion(final String version) {
      this.version = version;
   }

   @Generated
   public void setRemark(final String remark) {
      this.remark = remark;
   }

   @Generated
   public void setLatest(final boolean latest) {
      this.latest = latest;
   }

   @Generated
   public void setReleasedAt(final OffsetDateTime releasedAt) {
      this.releasedAt = releasedAt;
   }

   @Generated
   public void setCreatedBy(final Long createdBy) {
      this.createdBy = createdBy;
   }

   @Generated
   public void setCreatedAt(final OffsetDateTime createdAt) {
      this.createdAt = createdAt;
   }
}
