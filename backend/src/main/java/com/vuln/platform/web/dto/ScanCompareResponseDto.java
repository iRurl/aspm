package com.vuln.platform.web.dto;

import lombok.Generated;

public class ScanCompareResponseDto {
   private Long baseTaskId;
   private Long targetTaskId;
   private Long baseSyncJobId;
   private Long targetSyncJobId;
   private String view;
   private FindingDiffDto findingDiff;
   private VulnDiffDto vulnDiff;
   private ScanCompareStatsDto stats;

   @Generated
   ScanCompareResponseDto(
      final Long baseTaskId,
      final Long targetTaskId,
      final Long baseSyncJobId,
      final Long targetSyncJobId,
      final String view,
      final FindingDiffDto findingDiff,
      final VulnDiffDto vulnDiff,
      final ScanCompareStatsDto stats
   ) {
      this.baseTaskId = baseTaskId;
      this.targetTaskId = targetTaskId;
      this.baseSyncJobId = baseSyncJobId;
      this.targetSyncJobId = targetSyncJobId;
      this.view = view;
      this.findingDiff = findingDiff;
      this.vulnDiff = vulnDiff;
      this.stats = stats;
   }

   @Generated
   public static ScanCompareResponseDto.ScanCompareResponseDtoBuilder builder() {
      return new ScanCompareResponseDto.ScanCompareResponseDtoBuilder();
   }

   @Generated
   public Long getBaseTaskId() {
      return this.baseTaskId;
   }

   @Generated
   public Long getTargetTaskId() {
      return this.targetTaskId;
   }

   @Generated
   public Long getBaseSyncJobId() {
      return this.baseSyncJobId;
   }

   @Generated
   public Long getTargetSyncJobId() {
      return this.targetSyncJobId;
   }

   @Generated
   public String getView() {
      return this.view;
   }

   @Generated
   public FindingDiffDto getFindingDiff() {
      return this.findingDiff;
   }

   @Generated
   public VulnDiffDto getVulnDiff() {
      return this.vulnDiff;
   }

   @Generated
   public ScanCompareStatsDto getStats() {
      return this.stats;
   }

   @Generated
   public static class ScanCompareResponseDtoBuilder {
      @Generated
      private Long baseTaskId;
      @Generated
      private Long targetTaskId;
      @Generated
      private Long baseSyncJobId;
      @Generated
      private Long targetSyncJobId;
      @Generated
      private String view;
      @Generated
      private FindingDiffDto findingDiff;
      @Generated
      private VulnDiffDto vulnDiff;
      @Generated
      private ScanCompareStatsDto stats;

      @Generated
      ScanCompareResponseDtoBuilder() {
      }

      @Generated
      public ScanCompareResponseDto.ScanCompareResponseDtoBuilder baseTaskId(final Long baseTaskId) {
         this.baseTaskId = baseTaskId;
         return this;
      }

      @Generated
      public ScanCompareResponseDto.ScanCompareResponseDtoBuilder targetTaskId(final Long targetTaskId) {
         this.targetTaskId = targetTaskId;
         return this;
      }

      @Generated
      public ScanCompareResponseDto.ScanCompareResponseDtoBuilder baseSyncJobId(final Long baseSyncJobId) {
         this.baseSyncJobId = baseSyncJobId;
         return this;
      }

      @Generated
      public ScanCompareResponseDto.ScanCompareResponseDtoBuilder targetSyncJobId(final Long targetSyncJobId) {
         this.targetSyncJobId = targetSyncJobId;
         return this;
      }

      @Generated
      public ScanCompareResponseDto.ScanCompareResponseDtoBuilder view(final String view) {
         this.view = view;
         return this;
      }

      @Generated
      public ScanCompareResponseDto.ScanCompareResponseDtoBuilder findingDiff(final FindingDiffDto findingDiff) {
         this.findingDiff = findingDiff;
         return this;
      }

      @Generated
      public ScanCompareResponseDto.ScanCompareResponseDtoBuilder vulnDiff(final VulnDiffDto vulnDiff) {
         this.vulnDiff = vulnDiff;
         return this;
      }

      @Generated
      public ScanCompareResponseDto.ScanCompareResponseDtoBuilder stats(final ScanCompareStatsDto stats) {
         this.stats = stats;
         return this;
      }

      @Generated
      public ScanCompareResponseDto build() {
         return new ScanCompareResponseDto(
            this.baseTaskId, this.targetTaskId, this.baseSyncJobId, this.targetSyncJobId, this.view, this.findingDiff, this.vulnDiff, this.stats
         );
      }

      @Generated
      @Override
      public String toString() {
         return "ScanCompareResponseDto.ScanCompareResponseDtoBuilder(baseTaskId="
            + this.baseTaskId
            + ", targetTaskId="
            + this.targetTaskId
            + ", baseSyncJobId="
            + this.baseSyncJobId
            + ", targetSyncJobId="
            + this.targetSyncJobId
            + ", view="
            + this.view
            + ", findingDiff="
            + this.findingDiff
            + ", vulnDiff="
            + this.vulnDiff
            + ", stats="
            + this.stats
            + ")";
      }
   }
}
