package com.vuln.platform.web.dto;

import com.vuln.platform.domain.IngestResult;
import lombok.Generated;

public class IngestItemResultDto {
   private String rawFindingId;
   private IngestResult ingestResult;
   private Long vulnerabilityId;
   private String matchKey;
   private Long skipRuleId;
   private String reason;

   @Generated
   IngestItemResultDto(
      final String rawFindingId, final IngestResult ingestResult, final Long vulnerabilityId, final String matchKey, final Long skipRuleId, final String reason
   ) {
      this.rawFindingId = rawFindingId;
      this.ingestResult = ingestResult;
      this.vulnerabilityId = vulnerabilityId;
      this.matchKey = matchKey;
      this.skipRuleId = skipRuleId;
      this.reason = reason;
   }

   @Generated
   public static IngestItemResultDto.IngestItemResultDtoBuilder builder() {
      return new IngestItemResultDto.IngestItemResultDtoBuilder();
   }

   @Generated
   public String getRawFindingId() {
      return this.rawFindingId;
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
   public String getMatchKey() {
      return this.matchKey;
   }

   @Generated
   public Long getSkipRuleId() {
      return this.skipRuleId;
   }

   @Generated
   public String getReason() {
      return this.reason;
   }

   @Generated
   public static class IngestItemResultDtoBuilder {
      @Generated
      private String rawFindingId;
      @Generated
      private IngestResult ingestResult;
      @Generated
      private Long vulnerabilityId;
      @Generated
      private String matchKey;
      @Generated
      private Long skipRuleId;
      @Generated
      private String reason;

      @Generated
      IngestItemResultDtoBuilder() {
      }

      @Generated
      public IngestItemResultDto.IngestItemResultDtoBuilder rawFindingId(final String rawFindingId) {
         this.rawFindingId = rawFindingId;
         return this;
      }

      @Generated
      public IngestItemResultDto.IngestItemResultDtoBuilder ingestResult(final IngestResult ingestResult) {
         this.ingestResult = ingestResult;
         return this;
      }

      @Generated
      public IngestItemResultDto.IngestItemResultDtoBuilder vulnerabilityId(final Long vulnerabilityId) {
         this.vulnerabilityId = vulnerabilityId;
         return this;
      }

      @Generated
      public IngestItemResultDto.IngestItemResultDtoBuilder matchKey(final String matchKey) {
         this.matchKey = matchKey;
         return this;
      }

      @Generated
      public IngestItemResultDto.IngestItemResultDtoBuilder skipRuleId(final Long skipRuleId) {
         this.skipRuleId = skipRuleId;
         return this;
      }

      @Generated
      public IngestItemResultDto.IngestItemResultDtoBuilder reason(final String reason) {
         this.reason = reason;
         return this;
      }

      @Generated
      public IngestItemResultDto build() {
         return new IngestItemResultDto(this.rawFindingId, this.ingestResult, this.vulnerabilityId, this.matchKey, this.skipRuleId, this.reason);
      }

      @Generated
      @Override
      public String toString() {
         return "IngestItemResultDto.IngestItemResultDtoBuilder(rawFindingId="
            + this.rawFindingId
            + ", ingestResult="
            + this.ingestResult
            + ", vulnerabilityId="
            + this.vulnerabilityId
            + ", matchKey="
            + this.matchKey
            + ", skipRuleId="
            + this.skipRuleId
            + ", reason="
            + this.reason
            + ")";
      }
   }
}
