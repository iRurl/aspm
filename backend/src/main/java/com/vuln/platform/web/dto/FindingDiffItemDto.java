package com.vuln.platform.web.dto;

import com.vuln.platform.domain.IngestResult;
import lombok.Generated;

public class FindingDiffItemDto {
   private String matchKey;
   private String vendorVulnId;
   private String title;
   private String severityLevel;
   private IngestResult ingestResult;
   private Long vulnerabilityId;
   private String rawFindingId;

   @Generated
   FindingDiffItemDto(
      final String matchKey,
      final String vendorVulnId,
      final String title,
      final String severityLevel,
      final IngestResult ingestResult,
      final Long vulnerabilityId,
      final String rawFindingId
   ) {
      this.matchKey = matchKey;
      this.vendorVulnId = vendorVulnId;
      this.title = title;
      this.severityLevel = severityLevel;
      this.ingestResult = ingestResult;
      this.vulnerabilityId = vulnerabilityId;
      this.rawFindingId = rawFindingId;
   }

   @Generated
   public static FindingDiffItemDto.FindingDiffItemDtoBuilder builder() {
      return new FindingDiffItemDto.FindingDiffItemDtoBuilder();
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
   public String getTitle() {
      return this.title;
   }

   @Generated
   public String getSeverityLevel() {
      return this.severityLevel;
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
   public static class FindingDiffItemDtoBuilder {
      @Generated
      private String matchKey;
      @Generated
      private String vendorVulnId;
      @Generated
      private String title;
      @Generated
      private String severityLevel;
      @Generated
      private IngestResult ingestResult;
      @Generated
      private Long vulnerabilityId;
      @Generated
      private String rawFindingId;

      @Generated
      FindingDiffItemDtoBuilder() {
      }

      @Generated
      public FindingDiffItemDto.FindingDiffItemDtoBuilder matchKey(final String matchKey) {
         this.matchKey = matchKey;
         return this;
      }

      @Generated
      public FindingDiffItemDto.FindingDiffItemDtoBuilder vendorVulnId(final String vendorVulnId) {
         this.vendorVulnId = vendorVulnId;
         return this;
      }

      @Generated
      public FindingDiffItemDto.FindingDiffItemDtoBuilder title(final String title) {
         this.title = title;
         return this;
      }

      @Generated
      public FindingDiffItemDto.FindingDiffItemDtoBuilder severityLevel(final String severityLevel) {
         this.severityLevel = severityLevel;
         return this;
      }

      @Generated
      public FindingDiffItemDto.FindingDiffItemDtoBuilder ingestResult(final IngestResult ingestResult) {
         this.ingestResult = ingestResult;
         return this;
      }

      @Generated
      public FindingDiffItemDto.FindingDiffItemDtoBuilder vulnerabilityId(final Long vulnerabilityId) {
         this.vulnerabilityId = vulnerabilityId;
         return this;
      }

      @Generated
      public FindingDiffItemDto.FindingDiffItemDtoBuilder rawFindingId(final String rawFindingId) {
         this.rawFindingId = rawFindingId;
         return this;
      }

      @Generated
      public FindingDiffItemDto build() {
         return new FindingDiffItemDto(
            this.matchKey, this.vendorVulnId, this.title, this.severityLevel, this.ingestResult, this.vulnerabilityId, this.rawFindingId
         );
      }

      @Generated
      @Override
      public String toString() {
         return "FindingDiffItemDto.FindingDiffItemDtoBuilder(matchKey="
            + this.matchKey
            + ", vendorVulnId="
            + this.vendorVulnId
            + ", title="
            + this.title
            + ", severityLevel="
            + this.severityLevel
            + ", ingestResult="
            + this.ingestResult
            + ", vulnerabilityId="
            + this.vulnerabilityId
            + ", rawFindingId="
            + this.rawFindingId
            + ")";
      }
   }
}
