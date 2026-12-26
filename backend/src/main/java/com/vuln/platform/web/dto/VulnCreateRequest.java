package com.vuln.platform.web.dto;

import jakarta.validation.constraints.NotBlank;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Map;
import lombok.Generated;

public class VulnCreateRequest {
   @NotBlank
   private String title;
   @NotBlank
   private String severityLevel;
   private String vendorVulnId;
   private String cveId;
   private String vulnType;
   private String location;
   private Long projectAssetId;
   private Long appSystemId;
   private Long appSubsystemId;
   private Long sourceTypeId;
   private String description;
   private String impact;
   private String remediation;
   private String evidence;
   private String referencesText;
   private String cweId;
   private BigDecimal cvssScore;
   private String cvssVector;
   private String affectedComponent;
   private String protocol;
   private String requestMethod;
   private Integer port;
   private String ghsaId;
   private String osvId;
   private OffsetDateTime publishedAt;
   private String vulnIntelStatus;
   private String componentName;
   private String affectedVersionRange;
   private String fixedVersion;
   private String cpe;
   private String dependencyScope;
   private String attackVector;
   private Map<String, Object> customFields;

   @Generated
   public String getTitle() {
      return this.title;
   }

   @Generated
   public String getSeverityLevel() {
      return this.severityLevel;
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
   public String getVulnType() {
      return this.vulnType;
   }

   @Generated
   public String getLocation() {
      return this.location;
   }

   @Generated
   public Long getProjectAssetId() {
      return this.projectAssetId;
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
   public Long getSourceTypeId() {
      return this.sourceTypeId;
   }

   @Generated
   public String getDescription() {
      return this.description;
   }

   @Generated
   public String getImpact() {
      return this.impact;
   }

   @Generated
   public String getRemediation() {
      return this.remediation;
   }

   @Generated
   public String getEvidence() {
      return this.evidence;
   }

   @Generated
   public String getReferencesText() {
      return this.referencesText;
   }

   @Generated
   public String getCweId() {
      return this.cweId;
   }

   @Generated
   public BigDecimal getCvssScore() {
      return this.cvssScore;
   }

   @Generated
   public String getCvssVector() {
      return this.cvssVector;
   }

   @Generated
   public String getAffectedComponent() {
      return this.affectedComponent;
   }

   @Generated
   public String getProtocol() {
      return this.protocol;
   }

   @Generated
   public String getRequestMethod() {
      return this.requestMethod;
   }

   @Generated
   public Integer getPort() {
      return this.port;
   }

   @Generated
   public String getGhsaId() {
      return this.ghsaId;
   }

   @Generated
   public String getOsvId() {
      return this.osvId;
   }

   @Generated
   public OffsetDateTime getPublishedAt() {
      return this.publishedAt;
   }

   @Generated
   public String getVulnIntelStatus() {
      return this.vulnIntelStatus;
   }

   @Generated
   public String getComponentName() {
      return this.componentName;
   }

   @Generated
   public String getAffectedVersionRange() {
      return this.affectedVersionRange;
   }

   @Generated
   public String getFixedVersion() {
      return this.fixedVersion;
   }

   @Generated
   public String getCpe() {
      return this.cpe;
   }

   @Generated
   public String getDependencyScope() {
      return this.dependencyScope;
   }

   @Generated
   public String getAttackVector() {
      return this.attackVector;
   }

   @Generated
   public Map<String, Object> getCustomFields() {
      return this.customFields;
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
   public void setVendorVulnId(final String vendorVulnId) {
      this.vendorVulnId = vendorVulnId;
   }

   @Generated
   public void setCveId(final String cveId) {
      this.cveId = cveId;
   }

   @Generated
   public void setVulnType(final String vulnType) {
      this.vulnType = vulnType;
   }

   @Generated
   public void setLocation(final String location) {
      this.location = location;
   }

   @Generated
   public void setProjectAssetId(final Long projectAssetId) {
      this.projectAssetId = projectAssetId;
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
   public void setSourceTypeId(final Long sourceTypeId) {
      this.sourceTypeId = sourceTypeId;
   }

   @Generated
   public void setDescription(final String description) {
      this.description = description;
   }

   @Generated
   public void setImpact(final String impact) {
      this.impact = impact;
   }

   @Generated
   public void setRemediation(final String remediation) {
      this.remediation = remediation;
   }

   @Generated
   public void setEvidence(final String evidence) {
      this.evidence = evidence;
   }

   @Generated
   public void setReferencesText(final String referencesText) {
      this.referencesText = referencesText;
   }

   @Generated
   public void setCweId(final String cweId) {
      this.cweId = cweId;
   }

   @Generated
   public void setCvssScore(final BigDecimal cvssScore) {
      this.cvssScore = cvssScore;
   }

   @Generated
   public void setCvssVector(final String cvssVector) {
      this.cvssVector = cvssVector;
   }

   @Generated
   public void setAffectedComponent(final String affectedComponent) {
      this.affectedComponent = affectedComponent;
   }

   @Generated
   public void setProtocol(final String protocol) {
      this.protocol = protocol;
   }

   @Generated
   public void setRequestMethod(final String requestMethod) {
      this.requestMethod = requestMethod;
   }

   @Generated
   public void setPort(final Integer port) {
      this.port = port;
   }

   @Generated
   public void setGhsaId(final String ghsaId) {
      this.ghsaId = ghsaId;
   }

   @Generated
   public void setOsvId(final String osvId) {
      this.osvId = osvId;
   }

   @Generated
   public void setPublishedAt(final OffsetDateTime publishedAt) {
      this.publishedAt = publishedAt;
   }

   @Generated
   public void setVulnIntelStatus(final String vulnIntelStatus) {
      this.vulnIntelStatus = vulnIntelStatus;
   }

   @Generated
   public void setComponentName(final String componentName) {
      this.componentName = componentName;
   }

   @Generated
   public void setAffectedVersionRange(final String affectedVersionRange) {
      this.affectedVersionRange = affectedVersionRange;
   }

   @Generated
   public void setFixedVersion(final String fixedVersion) {
      this.fixedVersion = fixedVersion;
   }

   @Generated
   public void setCpe(final String cpe) {
      this.cpe = cpe;
   }

   @Generated
   public void setDependencyScope(final String dependencyScope) {
      this.dependencyScope = dependencyScope;
   }

   @Generated
   public void setAttackVector(final String attackVector) {
      this.attackVector = attackVector;
   }

   @Generated
   public void setCustomFields(final Map<String, Object> customFields) {
      this.customFields = customFields;
   }
}
