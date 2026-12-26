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
   name = "vuln_whitelist_rule"
)
public class VulnWhitelistRule {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "rule_no",
      nullable = false,
      length = 64
   )
   private String ruleNo;
   @Column(
      length = 256
   )
   private String title;
   @Enumerated(EnumType.STRING)
   @Column(
      name = "scope_type",
      nullable = false,
      length = 32
   )
   private ScopeType scopeType;
   @Column(
      name = "scope_project_id"
   )
   private Long scopeProjectId;
   @Column(
      name = "scope_app_system_id"
   )
   private Long scopeAppSystemId;
   @Column(
      name = "scope_app_subsystem_id"
   )
   private Long scopeAppSubsystemId;
   @Column(
      name = "match_type",
      nullable = false,
      length = 32
   )
   private String matchType;
   @Column(
      name = "match_cve",
      length = 64
   )
   private String matchCve;
   @Column(
      name = "match_vuln_type",
      length = 128
   )
   private String matchVulnType;
   @Column(
      name = "match_fingerprint",
      length = 256
   )
   private String matchFingerprint;
   @Column(
      name = "match_vendor_vuln_id",
      length = 128
   )
   private String matchVendorVulnId;
   @Column(
      name = "match_tool_instance_id",
      length = 64
   )
   private String matchToolInstanceId;
   @Column(
      name = "match_vulnerability_id"
   )
   private Long matchVulnerabilityId;
   @Column(
      name = "expires_at"
   )
   private OffsetDateTime expiresAt;
   @Column(
      nullable = false,
      columnDefinition = "TEXT"
   )
   private String reason;
   @Column(
      name = "attachment_count",
      nullable = false
   )
   private int attachmentCount;
   @Column(
      nullable = false,
      length = 32
   )
   private String status = "ACTIVE";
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
      name = "revoked_by"
   )
   private Long revokedBy;
   @Column(
      name = "revoked_at"
   )
   private OffsetDateTime revokedAt;

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public String getRuleNo() {
      return this.ruleNo;
   }

   @Generated
   public String getTitle() {
      return this.title;
   }

   @Generated
   public ScopeType getScopeType() {
      return this.scopeType;
   }

   @Generated
   public Long getScopeProjectId() {
      return this.scopeProjectId;
   }

   @Generated
   public Long getScopeAppSystemId() {
      return this.scopeAppSystemId;
   }

   @Generated
   public Long getScopeAppSubsystemId() {
      return this.scopeAppSubsystemId;
   }

   @Generated
   public String getMatchType() {
      return this.matchType;
   }

   @Generated
   public String getMatchCve() {
      return this.matchCve;
   }

   @Generated
   public String getMatchVulnType() {
      return this.matchVulnType;
   }

   @Generated
   public String getMatchFingerprint() {
      return this.matchFingerprint;
   }

   @Generated
   public String getMatchVendorVulnId() {
      return this.matchVendorVulnId;
   }

   @Generated
   public String getMatchToolInstanceId() {
      return this.matchToolInstanceId;
   }

   @Generated
   public Long getMatchVulnerabilityId() {
      return this.matchVulnerabilityId;
   }

   @Generated
   public OffsetDateTime getExpiresAt() {
      return this.expiresAt;
   }

   @Generated
   public String getReason() {
      return this.reason;
   }

   @Generated
   public int getAttachmentCount() {
      return this.attachmentCount;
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
   public Long getRevokedBy() {
      return this.revokedBy;
   }

   @Generated
   public OffsetDateTime getRevokedAt() {
      return this.revokedAt;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setRuleNo(final String ruleNo) {
      this.ruleNo = ruleNo;
   }

   @Generated
   public void setTitle(final String title) {
      this.title = title;
   }

   @Generated
   public void setScopeType(final ScopeType scopeType) {
      this.scopeType = scopeType;
   }

   @Generated
   public void setScopeProjectId(final Long scopeProjectId) {
      this.scopeProjectId = scopeProjectId;
   }

   @Generated
   public void setScopeAppSystemId(final Long scopeAppSystemId) {
      this.scopeAppSystemId = scopeAppSystemId;
   }

   @Generated
   public void setScopeAppSubsystemId(final Long scopeAppSubsystemId) {
      this.scopeAppSubsystemId = scopeAppSubsystemId;
   }

   @Generated
   public void setMatchType(final String matchType) {
      this.matchType = matchType;
   }

   @Generated
   public void setMatchCve(final String matchCve) {
      this.matchCve = matchCve;
   }

   @Generated
   public void setMatchVulnType(final String matchVulnType) {
      this.matchVulnType = matchVulnType;
   }

   @Generated
   public void setMatchFingerprint(final String matchFingerprint) {
      this.matchFingerprint = matchFingerprint;
   }

   @Generated
   public void setMatchVendorVulnId(final String matchVendorVulnId) {
      this.matchVendorVulnId = matchVendorVulnId;
   }

   @Generated
   public void setMatchToolInstanceId(final String matchToolInstanceId) {
      this.matchToolInstanceId = matchToolInstanceId;
   }

   @Generated
   public void setMatchVulnerabilityId(final Long matchVulnerabilityId) {
      this.matchVulnerabilityId = matchVulnerabilityId;
   }

   @Generated
   public void setExpiresAt(final OffsetDateTime expiresAt) {
      this.expiresAt = expiresAt;
   }

   @Generated
   public void setReason(final String reason) {
      this.reason = reason;
   }

   @Generated
   public void setAttachmentCount(final int attachmentCount) {
      this.attachmentCount = attachmentCount;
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
   public void setRevokedBy(final Long revokedBy) {
      this.revokedBy = revokedBy;
   }

   @Generated
   public void setRevokedAt(final OffsetDateTime revokedAt) {
      this.revokedAt = revokedAt;
   }
}
