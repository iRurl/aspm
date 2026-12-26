package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import lombok.Generated;

@Entity
@Table(
   name = "system_config"
)
public class SystemConfig {
   @Id
   private Long id = 1L;
   @Column(
      name = "product_name",
      nullable = false,
      length = 128
   )
   private String productName;
   @Column(
      name = "product_version",
      nullable = false,
      length = 64
   )
   private String productVersion;
   @Column(
      name = "product_intro",
      columnDefinition = "text"
   )
   private String productIntro;
   @Column(
      name = "logo_file_name",
      length = 255
   )
   private String logoFileName;
   @Column(
      name = "license_key",
      columnDefinition = "text"
   )
   private String licenseKey;
   @Column(
      name = "license_org",
      length = 256
   )
   private String licenseOrg;
   @Column(
      name = "license_expire_at"
   )
   private LocalDate licenseExpireAt;
   @Column(
      name = "license_status",
      nullable = false,
      length = 32
   )
   private String licenseStatus = "NONE";
   @Column(
      name = "license_updated_at"
   )
   private OffsetDateTime licenseUpdatedAt;
   @Column(
      name = "updated_at",
      nullable = false
   )
   private OffsetDateTime updatedAt;
   @Column(
      name = "smtp_enabled",
      nullable = false
   )
   private boolean smtpEnabled;
   @Column(
      name = "smtp_host",
      length = 256
   )
   private String smtpHost;
   @Column(
      name = "smtp_port",
      nullable = false
   )
   private int smtpPort = 587;
   @Column(
      name = "smtp_username",
      length = 256
   )
   private String smtpUsername;
   @Column(
      name = "smtp_password",
      columnDefinition = "text"
   )
   private String smtpPassword;
   @Column(
      name = "smtp_from",
      length = 256
   )
   private String smtpFrom;
   @Column(
      name = "smtp_starttls",
      nullable = false
   )
   private boolean smtpStarttls = true;

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public String getProductName() {
      return this.productName;
   }

   @Generated
   public String getProductVersion() {
      return this.productVersion;
   }

   @Generated
   public String getProductIntro() {
      return this.productIntro;
   }

   @Generated
   public String getLogoFileName() {
      return this.logoFileName;
   }

   @Generated
   public String getLicenseKey() {
      return this.licenseKey;
   }

   @Generated
   public String getLicenseOrg() {
      return this.licenseOrg;
   }

   @Generated
   public LocalDate getLicenseExpireAt() {
      return this.licenseExpireAt;
   }

   @Generated
   public String getLicenseStatus() {
      return this.licenseStatus;
   }

   @Generated
   public OffsetDateTime getLicenseUpdatedAt() {
      return this.licenseUpdatedAt;
   }

   @Generated
   public OffsetDateTime getUpdatedAt() {
      return this.updatedAt;
   }

   @Generated
   public boolean isSmtpEnabled() {
      return this.smtpEnabled;
   }

   @Generated
   public String getSmtpHost() {
      return this.smtpHost;
   }

   @Generated
   public int getSmtpPort() {
      return this.smtpPort;
   }

   @Generated
   public String getSmtpUsername() {
      return this.smtpUsername;
   }

   @Generated
   public String getSmtpPassword() {
      return this.smtpPassword;
   }

   @Generated
   public String getSmtpFrom() {
      return this.smtpFrom;
   }

   @Generated
   public boolean isSmtpStarttls() {
      return this.smtpStarttls;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setProductName(final String productName) {
      this.productName = productName;
   }

   @Generated
   public void setProductVersion(final String productVersion) {
      this.productVersion = productVersion;
   }

   @Generated
   public void setProductIntro(final String productIntro) {
      this.productIntro = productIntro;
   }

   @Generated
   public void setLogoFileName(final String logoFileName) {
      this.logoFileName = logoFileName;
   }

   @Generated
   public void setLicenseKey(final String licenseKey) {
      this.licenseKey = licenseKey;
   }

   @Generated
   public void setLicenseOrg(final String licenseOrg) {
      this.licenseOrg = licenseOrg;
   }

   @Generated
   public void setLicenseExpireAt(final LocalDate licenseExpireAt) {
      this.licenseExpireAt = licenseExpireAt;
   }

   @Generated
   public void setLicenseStatus(final String licenseStatus) {
      this.licenseStatus = licenseStatus;
   }

   @Generated
   public void setLicenseUpdatedAt(final OffsetDateTime licenseUpdatedAt) {
      this.licenseUpdatedAt = licenseUpdatedAt;
   }

   @Generated
   public void setUpdatedAt(final OffsetDateTime updatedAt) {
      this.updatedAt = updatedAt;
   }

   @Generated
   public void setSmtpEnabled(final boolean smtpEnabled) {
      this.smtpEnabled = smtpEnabled;
   }

   @Generated
   public void setSmtpHost(final String smtpHost) {
      this.smtpHost = smtpHost;
   }

   @Generated
   public void setSmtpPort(final int smtpPort) {
      this.smtpPort = smtpPort;
   }

   @Generated
   public void setSmtpUsername(final String smtpUsername) {
      this.smtpUsername = smtpUsername;
   }

   @Generated
   public void setSmtpPassword(final String smtpPassword) {
      this.smtpPassword = smtpPassword;
   }

   @Generated
   public void setSmtpFrom(final String smtpFrom) {
      this.smtpFrom = smtpFrom;
   }

   @Generated
   public void setSmtpStarttls(final boolean smtpStarttls) {
      this.smtpStarttls = smtpStarttls;
   }
}
