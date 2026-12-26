package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.Map;
import lombok.Generated;
import org.hibernate.annotations.JdbcTypeCode;

@Entity
@Table(
   name = "platform_update_pack"
)
public class PlatformUpdatePack {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      nullable = false,
      length = 16
   )
   private String kind = "APP";
   @Column(
      name = "original_filename",
      nullable = false,
      length = 255
   )
   private String originalFilename;
   @Column(
      name = "to_version",
      nullable = false,
      length = 64
   )
   private String toVersion;
   @Column(
      name = "from_version_min",
      length = 64
   )
   private String fromVersionMin;
   @Column(
      nullable = false,
      length = 32
   )
   private String status;
   @Column(
      length = 64
   )
   private String sha256;
   @Column(
      name = "size_bytes"
   )
   private Long sizeBytes;
   @Column(
      name = "staging_relpath",
      length = 512
   )
   private String stagingRelpath;
   @Column(
      name = "jar_relpath",
      length = 512
   )
   private String jarRelpath;
   @Column(
      name = "frontend_relpath",
      length = 512
   )
   private String frontendRelpath;
   @JdbcTypeCode(3001)
   @Column(
      columnDefinition = "jsonb"
   )
   private Map<String, Object> manifest;
   @Column(
      name = "verify_message",
      columnDefinition = "TEXT"
   )
   private String verifyMessage;
   @Column(
      name = "apply_command",
      columnDefinition = "TEXT"
   )
   private String applyCommand;
   @Column(
      name = "error_message",
      columnDefinition = "TEXT"
   )
   private String errorMessage;
   @Column(
      name = "uploaded_by"
   )
   private Long uploadedBy;
   @Column(
      name = "applied_at"
   )
   private OffsetDateTime appliedAt;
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
   public String getKind() {
      return this.kind;
   }

   @Generated
   public String getOriginalFilename() {
      return this.originalFilename;
   }

   @Generated
   public String getToVersion() {
      return this.toVersion;
   }

   @Generated
   public String getFromVersionMin() {
      return this.fromVersionMin;
   }

   @Generated
   public String getStatus() {
      return this.status;
   }

   @Generated
   public String getSha256() {
      return this.sha256;
   }

   @Generated
   public Long getSizeBytes() {
      return this.sizeBytes;
   }

   @Generated
   public String getStagingRelpath() {
      return this.stagingRelpath;
   }

   @Generated
   public String getJarRelpath() {
      return this.jarRelpath;
   }

   @Generated
   public String getFrontendRelpath() {
      return this.frontendRelpath;
   }

   @Generated
   public Map<String, Object> getManifest() {
      return this.manifest;
   }

   @Generated
   public String getVerifyMessage() {
      return this.verifyMessage;
   }

   @Generated
   public String getApplyCommand() {
      return this.applyCommand;
   }

   @Generated
   public String getErrorMessage() {
      return this.errorMessage;
   }

   @Generated
   public Long getUploadedBy() {
      return this.uploadedBy;
   }

   @Generated
   public OffsetDateTime getAppliedAt() {
      return this.appliedAt;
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
   public void setKind(final String kind) {
      this.kind = kind;
   }

   @Generated
   public void setOriginalFilename(final String originalFilename) {
      this.originalFilename = originalFilename;
   }

   @Generated
   public void setToVersion(final String toVersion) {
      this.toVersion = toVersion;
   }

   @Generated
   public void setFromVersionMin(final String fromVersionMin) {
      this.fromVersionMin = fromVersionMin;
   }

   @Generated
   public void setStatus(final String status) {
      this.status = status;
   }

   @Generated
   public void setSha256(final String sha256) {
      this.sha256 = sha256;
   }

   @Generated
   public void setSizeBytes(final Long sizeBytes) {
      this.sizeBytes = sizeBytes;
   }

   @Generated
   public void setStagingRelpath(final String stagingRelpath) {
      this.stagingRelpath = stagingRelpath;
   }

   @Generated
   public void setJarRelpath(final String jarRelpath) {
      this.jarRelpath = jarRelpath;
   }

   @Generated
   public void setFrontendRelpath(final String frontendRelpath) {
      this.frontendRelpath = frontendRelpath;
   }

   @Generated
   public void setManifest(final Map<String, Object> manifest) {
      this.manifest = manifest;
   }

   @Generated
   public void setVerifyMessage(final String verifyMessage) {
      this.verifyMessage = verifyMessage;
   }

   @Generated
   public void setApplyCommand(final String applyCommand) {
      this.applyCommand = applyCommand;
   }

   @Generated
   public void setErrorMessage(final String errorMessage) {
      this.errorMessage = errorMessage;
   }

   @Generated
   public void setUploadedBy(final Long uploadedBy) {
      this.uploadedBy = uploadedBy;
   }

   @Generated
   public void setAppliedAt(final OffsetDateTime appliedAt) {
      this.appliedAt = appliedAt;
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
