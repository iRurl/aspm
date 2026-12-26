package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.Generated;

@Entity
@Table(
   name = "scan_finding"
)
public class ScanFinding {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "scan_task_id",
      nullable = false
   )
   private Long scanTaskId;
   @Column(
      name = "sync_job_id"
   )
   private Long syncJobId;
   @Column(
      name = "match_key",
      nullable = false,
      length = 1024
   )
   private String matchKey;
   @Column(
      name = "vendor_vuln_id",
      length = 128
   )
   private String vendorVulnId;
   @Column(
      name = "cve_id",
      length = 64
   )
   private String cveId;
   @Column(
      length = 1024
   )
   private String fingerprint;
   @Column(
      name = "app_system_id"
   )
   private Long appSystemId;
   @Column(
      name = "app_subsystem_id"
   )
   private Long appSubsystemId;
   @Enumerated(EnumType.STRING)
   @Column(
      name = "ingest_result",
      nullable = false,
      length = 32
   )
   private IngestResult ingestResult;
   @Column(
      name = "vulnerability_id"
   )
   private Long vulnerabilityId;
   @Column(
      name = "raw_finding_id",
      length = 128
   )
   private String rawFindingId;
   private String title;
   @Column(
      name = "severity_level",
      length = 16
   )
   private String severityLevel;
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
   public Long getScanTaskId() {
      return this.scanTaskId;
   }

   @Generated
   public Long getSyncJobId() {
      return this.syncJobId;
   }

   @Generated
   public String getMatchKey() {
      return this.matchKey;
   }

   @Generated
   public String getVendorVulnId() {
      return this.vendorVulnId;
   }

   @Generated
   public String getCveId() {
      return this.cveId;
   }

   @Generated
   public String getFingerprint() {
      return this.fingerprint;
   }

   @Generated
   public Long getAppSystemId() {
      return this.appSystemId;
   }

   @Generated
   public Long getAppSubsystemId() {
      return this.appSubsystemId;
   }

   @Generated
   public IngestResult getIngestResult() {
      return this.ingestResult;
   }

   @Generated
   public Long getVulnerabilityId() {
      return this.vulnerabilityId;
   }

   @Generated
   public String getRawFindingId() {
      return this.rawFindingId;
   }

   @Generated
   public String getTitle() {
      return this.title;
   }

   @Generated
   public String getSeverityLevel() {
      return this.severityLevel;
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
   public void setScanTaskId(final Long scanTaskId) {
      this.scanTaskId = scanTaskId;
   }

   @Generated
   public void setSyncJobId(final Long syncJobId) {
      this.syncJobId = syncJobId;
   }

   @Generated
   public void setMatchKey(final String matchKey) {
      this.matchKey = matchKey;
   }

   @Generated
   public void setVendorVulnId(final String vendorVulnId) {
      this.vendorVulnId = vendorVulnId;
   }

   @Generated
   public void setCveId(final String cveId) {
      this.cveId = cveId;
   }

   @Generated
   public void setFingerprint(final String fingerprint) {
      this.fingerprint = fingerprint;
   }

   @Generated
   public void setAppSystemId(final Long appSystemId) {
      this.appSystemId = appSystemId;
   }

   @Generated
   public void setAppSubsystemId(final Long appSubsystemId) {
      this.appSubsystemId = appSubsystemId;
   }

   @Generated
   public void setIngestResult(final IngestResult ingestResult) {
      this.ingestResult = ingestResult;
   }

   @Generated
   public void setVulnerabilityId(final Long vulnerabilityId) {
      this.vulnerabilityId = vulnerabilityId;
   }

   @Generated
   public void setRawFindingId(final String rawFindingId) {
      this.rawFindingId = rawFindingId;
   }

   @Generated
   public void setTitle(final String title) {
      this.title = title;
   }

   @Generated
   public void setSeverityLevel(final String severityLevel) {
      this.severityLevel = severityLevel;
   }

   @Generated
   public void setCreatedAt(final OffsetDateTime createdAt) {
      this.createdAt = createdAt;
   }
}
