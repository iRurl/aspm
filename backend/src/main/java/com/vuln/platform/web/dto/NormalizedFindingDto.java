package com.vuln.platform.web.dto;

import jakarta.validation.constraints.NotBlank;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Map;
import lombok.Generated;

public class NormalizedFindingDto {
   private String rawFindingId;
   @NotBlank
   private String title;
   @NotBlank
   private String severityLevel;
   private String vendorVulnId;
   private String cveId;
   private String fingerprint;
   private String vulnType;
   private String location;
   private String sourceTypeCode;
   private String sourceRepoUrl;
   private String sourceRepoBranch;
   @NotBlank
   private String toolInstanceId;
   @NotBlank
   private String externalId;
   private Long projectAssetId;
   private Long appSystemId;
   private Long appSubsystemId;
   private Long appSubsystemVersionId;
   private String appSubsystemVersion;
   private String description;
   private String impact;
   private String remediation;
   private String cweId;
   private BigDecimal cvssScore;
   private String cvssVector;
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
   private String affectedComponent;
   private Map<String, Object> customFields;

   @Generated
   public static NormalizedFindingDto.NormalizedFindingDtoBuilder builder() {
      return new NormalizedFindingDto.NormalizedFindingDtoBuilder();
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
   public String getVulnType() {
      return this.vulnType;
   }

   @Generated
   public String getLocation() {
      return this.location;
   }

   @Generated
   public String getSourceTypeCode() {
      return this.sourceTypeCode;
   }

   @Generated
   public String getSourceRepoUrl() {
      return this.sourceRepoUrl;
   }

   @Generated
   public String getSourceRepoBranch() {
      return this.sourceRepoBranch;
   }

   @Generated
   public String getToolInstanceId() {
      return this.toolInstanceId;
   }

   @Generated
   public String getExternalId() {
      return this.externalId;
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
   public Long getAppSubsystemVersionId() {
      return this.appSubsystemVersionId;
   }

   @Generated
   public String getAppSubsystemVersion() {
      return this.appSubsystemVersion;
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
   public String getAffectedComponent() {
      return this.affectedComponent;
   }

   @Generated
   public Map<String, Object> getCustomFields() {
      return this.customFields;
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
   public void setVulnType(final String vulnType) {
      this.vulnType = vulnType;
   }

   @Generated
   public void setLocation(final String location) {
      this.location = location;
   }

   @Generated
   public void setSourceTypeCode(final String sourceTypeCode) {
      this.sourceTypeCode = sourceTypeCode;
   }

   @Generated
   public void setSourceRepoUrl(final String sourceRepoUrl) {
      this.sourceRepoUrl = sourceRepoUrl;
   }

   @Generated
   public void setSourceRepoBranch(final String sourceRepoBranch) {
      this.sourceRepoBranch = sourceRepoBranch;
   }

   @Generated
   public void setToolInstanceId(final String toolInstanceId) {
      this.toolInstanceId = toolInstanceId;
   }

   @Generated
   public void setExternalId(final String externalId) {
      this.externalId = externalId;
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
   public void setAppSubsystemVersionId(final Long appSubsystemVersionId) {
      this.appSubsystemVersionId = appSubsystemVersionId;
   }

   @Generated
   public void setAppSubsystemVersion(final String appSubsystemVersion) {
      this.appSubsystemVersion = appSubsystemVersion;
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
   public void setAffectedComponent(final String affectedComponent) {
      this.affectedComponent = affectedComponent;
   }

   @Generated
   public void setCustomFields(final Map<String, Object> customFields) {
      this.customFields = customFields;
   }

   @Generated
   public NormalizedFindingDto() {
   }

   @Generated
   public NormalizedFindingDto(
      final String rawFindingId,
      final String title,
      final String severityLevel,
      final String vendorVulnId,
      final String cveId,
      final String fingerprint,
      final String vulnType,
      final String location,
      final String sourceTypeCode,
      final String sourceRepoUrl,
      final String sourceRepoBranch,
      final String toolInstanceId,
      final String externalId,
      final Long projectAssetId,
      final Long appSystemId,
      final Long appSubsystemId,
      final Long appSubsystemVersionId,
      final String appSubsystemVersion,
      final String description,
      final String impact,
      final String remediation,
      final String cweId,
      final BigDecimal cvssScore,
      final String cvssVector,
      final String ghsaId,
      final String osvId,
      final OffsetDateTime publishedAt,
      final String vulnIntelStatus,
      final String componentName,
      final String affectedVersionRange,
      final String fixedVersion,
      final String cpe,
      final String dependencyScope,
      final String attackVector,
      final String affectedComponent,
      final Map<String, Object> customFields
   ) {
      this.rawFindingId = rawFindingId;
      this.title = title;
      this.severityLevel = severityLevel;
      this.vendorVulnId = vendorVulnId;
      this.cveId = cveId;
      this.fingerprint = fingerprint;
      this.vulnType = vulnType;
      this.location = location;
      this.sourceTypeCode = sourceTypeCode;
      this.sourceRepoUrl = sourceRepoUrl;
      this.sourceRepoBranch = sourceRepoBranch;
      this.toolInstanceId = toolInstanceId;
      this.externalId = externalId;
      this.projectAssetId = projectAssetId;
      this.appSystemId = appSystemId;
      this.appSubsystemId = appSubsystemId;
      this.appSubsystemVersionId = appSubsystemVersionId;
      this.appSubsystemVersion = appSubsystemVersion;
      this.description = description;
      this.impact = impact;
      this.remediation = remediation;
      this.cweId = cweId;
      this.cvssScore = cvssScore;
      this.cvssVector = cvssVector;
      this.ghsaId = ghsaId;
      this.osvId = osvId;
      this.publishedAt = publishedAt;
      this.vulnIntelStatus = vulnIntelStatus;
      this.componentName = componentName;
      this.affectedVersionRange = affectedVersionRange;
      this.fixedVersion = fixedVersion;
      this.cpe = cpe;
      this.dependencyScope = dependencyScope;
      this.attackVector = attackVector;
      this.affectedComponent = affectedComponent;
      this.customFields = customFields;
   }

   @Generated
   public static class NormalizedFindingDtoBuilder {
      @Generated
      private String rawFindingId;
      @Generated
      private String title;
      @Generated
      private String severityLevel;
      @Generated
      private String vendorVulnId;
      @Generated
      private String cveId;
      @Generated
      private String fingerprint;
      @Generated
      private String vulnType;
      @Generated
      private String location;
      @Generated
      private String sourceTypeCode;
      @Generated
      private String sourceRepoUrl;
      @Generated
      private String sourceRepoBranch;
      @Generated
      private String toolInstanceId;
      @Generated
      private String externalId;
      @Generated
      private Long projectAssetId;
      @Generated
      private Long appSystemId;
      @Generated
      private Long appSubsystemId;
      @Generated
      private Long appSubsystemVersionId;
      @Generated
      private String appSubsystemVersion;
      @Generated
      private String description;
      @Generated
      private String impact;
      @Generated
      private String remediation;
      @Generated
      private String cweId;
      @Generated
      private BigDecimal cvssScore;
      @Generated
      private String cvssVector;
      @Generated
      private String ghsaId;
      @Generated
      private String osvId;
      @Generated
      private OffsetDateTime publishedAt;
      @Generated
      private String vulnIntelStatus;
      @Generated
      private String componentName;
      @Generated
      private String affectedVersionRange;
      @Generated
      private String fixedVersion;
      @Generated
      private String cpe;
      @Generated
      private String dependencyScope;
      @Generated
      private String attackVector;
      @Generated
      private String affectedComponent;
      @Generated
      private Map<String, Object> customFields;

      @Generated
      NormalizedFindingDtoBuilder() {
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder rawFindingId(final String rawFindingId) {
         this.rawFindingId = rawFindingId;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder title(final String title) {
         this.title = title;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder severityLevel(final String severityLevel) {
         this.severityLevel = severityLevel;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder vendorVulnId(final String vendorVulnId) {
         this.vendorVulnId = vendorVulnId;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder cveId(final String cveId) {
         this.cveId = cveId;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder fingerprint(final String fingerprint) {
         this.fingerprint = fingerprint;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder vulnType(final String vulnType) {
         this.vulnType = vulnType;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder location(final String location) {
         this.location = location;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder sourceTypeCode(final String sourceTypeCode) {
         this.sourceTypeCode = sourceTypeCode;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder sourceRepoUrl(final String sourceRepoUrl) {
         this.sourceRepoUrl = sourceRepoUrl;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder sourceRepoBranch(final String sourceRepoBranch) {
         this.sourceRepoBranch = sourceRepoBranch;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder toolInstanceId(final String toolInstanceId) {
         this.toolInstanceId = toolInstanceId;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder externalId(final String externalId) {
         this.externalId = externalId;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder projectAssetId(final Long projectAssetId) {
         this.projectAssetId = projectAssetId;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder appSystemId(final Long appSystemId) {
         this.appSystemId = appSystemId;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder appSubsystemId(final Long appSubsystemId) {
         this.appSubsystemId = appSubsystemId;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder appSubsystemVersionId(final Long appSubsystemVersionId) {
         this.appSubsystemVersionId = appSubsystemVersionId;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder appSubsystemVersion(final String appSubsystemVersion) {
         this.appSubsystemVersion = appSubsystemVersion;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder description(final String description) {
         this.description = description;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder impact(final String impact) {
         this.impact = impact;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder remediation(final String remediation) {
         this.remediation = remediation;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder cweId(final String cweId) {
         this.cweId = cweId;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder cvssScore(final BigDecimal cvssScore) {
         this.cvssScore = cvssScore;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder cvssVector(final String cvssVector) {
         this.cvssVector = cvssVector;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder ghsaId(final String ghsaId) {
         this.ghsaId = ghsaId;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder osvId(final String osvId) {
         this.osvId = osvId;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder publishedAt(final OffsetDateTime publishedAt) {
         this.publishedAt = publishedAt;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder vulnIntelStatus(final String vulnIntelStatus) {
         this.vulnIntelStatus = vulnIntelStatus;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder componentName(final String componentName) {
         this.componentName = componentName;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder affectedVersionRange(final String affectedVersionRange) {
         this.affectedVersionRange = affectedVersionRange;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder fixedVersion(final String fixedVersion) {
         this.fixedVersion = fixedVersion;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder cpe(final String cpe) {
         this.cpe = cpe;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder dependencyScope(final String dependencyScope) {
         this.dependencyScope = dependencyScope;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder attackVector(final String attackVector) {
         this.attackVector = attackVector;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder affectedComponent(final String affectedComponent) {
         this.affectedComponent = affectedComponent;
         return this;
      }

      @Generated
      public NormalizedFindingDto.NormalizedFindingDtoBuilder customFields(final Map<String, Object> customFields) {
         this.customFields = customFields;
         return this;
      }

      @Generated
      public NormalizedFindingDto build() {
         return new NormalizedFindingDto(
            this.rawFindingId,
            this.title,
            this.severityLevel,
            this.vendorVulnId,
            this.cveId,
            this.fingerprint,
            this.vulnType,
            this.location,
            this.sourceTypeCode,
            this.sourceRepoUrl,
            this.sourceRepoBranch,
            this.toolInstanceId,
            this.externalId,
            this.projectAssetId,
            this.appSystemId,
            this.appSubsystemId,
            this.appSubsystemVersionId,
            this.appSubsystemVersion,
            this.description,
            this.impact,
            this.remediation,
            this.cweId,
            this.cvssScore,
            this.cvssVector,
            this.ghsaId,
            this.osvId,
            this.publishedAt,
            this.vulnIntelStatus,
            this.componentName,
            this.affectedVersionRange,
            this.fixedVersion,
            this.cpe,
            this.dependencyScope,
            this.attackVector,
            this.affectedComponent,
            this.customFields
         );
      }

      @Generated
      @Override
      public String toString() {
         return "NormalizedFindingDto.NormalizedFindingDtoBuilder(rawFindingId="
            + this.rawFindingId
            + ", title="
            + this.title
            + ", severityLevel="
            + this.severityLevel
            + ", vendorVulnId="
            + this.vendorVulnId
            + ", cveId="
            + this.cveId
            + ", fingerprint="
            + this.fingerprint
            + ", vulnType="
            + this.vulnType
            + ", location="
            + this.location
            + ", sourceTypeCode="
            + this.sourceTypeCode
            + ", sourceRepoUrl="
            + this.sourceRepoUrl
            + ", sourceRepoBranch="
            + this.sourceRepoBranch
            + ", toolInstanceId="
            + this.toolInstanceId
            + ", externalId="
            + this.externalId
            + ", projectAssetId="
            + this.projectAssetId
            + ", appSystemId="
            + this.appSystemId
            + ", appSubsystemId="
            + this.appSubsystemId
            + ", appSubsystemVersionId="
            + this.appSubsystemVersionId
            + ", appSubsystemVersion="
            + this.appSubsystemVersion
            + ", description="
            + this.description
            + ", impact="
            + this.impact
            + ", remediation="
            + this.remediation
            + ", cweId="
            + this.cweId
            + ", cvssScore="
            + this.cvssScore
            + ", cvssVector="
            + this.cvssVector
            + ", ghsaId="
            + this.ghsaId
            + ", osvId="
            + this.osvId
            + ", publishedAt="
            + this.publishedAt
            + ", vulnIntelStatus="
            + this.vulnIntelStatus
            + ", componentName="
            + this.componentName
            + ", affectedVersionRange="
            + this.affectedVersionRange
            + ", fixedVersion="
            + this.fixedVersion
            + ", cpe="
            + this.cpe
            + ", dependencyScope="
            + this.dependencyScope
            + ", attackVector="
            + this.attackVector
            + ", affectedComponent="
            + this.affectedComponent
            + ", customFields="
            + this.customFields
            + ")";
      }
   }
}
