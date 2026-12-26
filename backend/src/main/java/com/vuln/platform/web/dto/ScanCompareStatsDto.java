package com.vuln.platform.web.dto;

import lombok.Generated;

public class ScanCompareStatsDto {
   private int skippedExistingInTarget;
   private int baseFindingCount;
   private int targetFindingCount;

   @Generated
   ScanCompareStatsDto(final int skippedExistingInTarget, final int baseFindingCount, final int targetFindingCount) {
      this.skippedExistingInTarget = skippedExistingInTarget;
      this.baseFindingCount = baseFindingCount;
      this.targetFindingCount = targetFindingCount;
   }

   @Generated
   public static ScanCompareStatsDto.ScanCompareStatsDtoBuilder builder() {
      return new ScanCompareStatsDto.ScanCompareStatsDtoBuilder();
   }

   @Generated
   public int getSkippedExistingInTarget() {
      return this.skippedExistingInTarget;
   }

   @Generated
   public int getBaseFindingCount() {
      return this.baseFindingCount;
   }

   @Generated
   public int getTargetFindingCount() {
      return this.targetFindingCount;
   }

   @Generated
   public static class ScanCompareStatsDtoBuilder {
      @Generated
      private int skippedExistingInTarget;
      @Generated
      private int baseFindingCount;
      @Generated
      private int targetFindingCount;

      @Generated
      ScanCompareStatsDtoBuilder() {
      }

      @Generated
      public ScanCompareStatsDto.ScanCompareStatsDtoBuilder skippedExistingInTarget(final int skippedExistingInTarget) {
         this.skippedExistingInTarget = skippedExistingInTarget;
         return this;
      }

      @Generated
      public ScanCompareStatsDto.ScanCompareStatsDtoBuilder baseFindingCount(final int baseFindingCount) {
         this.baseFindingCount = baseFindingCount;
         return this;
      }

      @Generated
      public ScanCompareStatsDto.ScanCompareStatsDtoBuilder targetFindingCount(final int targetFindingCount) {
         this.targetFindingCount = targetFindingCount;
         return this;
      }

      @Generated
      public ScanCompareStatsDto build() {
         return new ScanCompareStatsDto(this.skippedExistingInTarget, this.baseFindingCount, this.targetFindingCount);
      }

      @Generated
      @Override
      public String toString() {
         return "ScanCompareStatsDto.ScanCompareStatsDtoBuilder(skippedExistingInTarget="
            + this.skippedExistingInTarget
            + ", baseFindingCount="
            + this.baseFindingCount
            + ", targetFindingCount="
            + this.targetFindingCount
            + ")";
      }
   }
}
