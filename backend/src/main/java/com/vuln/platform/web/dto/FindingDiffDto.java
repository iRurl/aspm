package com.vuln.platform.web.dto;

import java.util.List;
import lombok.Generated;

public class FindingDiffDto {
   private List<FindingDiffItemDto> newlyReported;
   private List<FindingDiffItemDto> reReported;
   private List<FindingDiffItemDto> notReportedAgain;
   private List<FindingDiffItemDto> updatedIngest;

   @Generated
   FindingDiffDto(
      final List<FindingDiffItemDto> newlyReported,
      final List<FindingDiffItemDto> reReported,
      final List<FindingDiffItemDto> notReportedAgain,
      final List<FindingDiffItemDto> updatedIngest
   ) {
      this.newlyReported = newlyReported;
      this.reReported = reReported;
      this.notReportedAgain = notReportedAgain;
      this.updatedIngest = updatedIngest;
   }

   @Generated
   public static FindingDiffDto.FindingDiffDtoBuilder builder() {
      return new FindingDiffDto.FindingDiffDtoBuilder();
   }

   @Generated
   public List<FindingDiffItemDto> getNewlyReported() {
      return this.newlyReported;
   }

   @Generated
   public List<FindingDiffItemDto> getReReported() {
      return this.reReported;
   }

   @Generated
   public List<FindingDiffItemDto> getNotReportedAgain() {
      return this.notReportedAgain;
   }

   @Generated
   public List<FindingDiffItemDto> getUpdatedIngest() {
      return this.updatedIngest;
   }

   @Generated
   public static class FindingDiffDtoBuilder {
      @Generated
      private List<FindingDiffItemDto> newlyReported;
      @Generated
      private List<FindingDiffItemDto> reReported;
      @Generated
      private List<FindingDiffItemDto> notReportedAgain;
      @Generated
      private List<FindingDiffItemDto> updatedIngest;

      @Generated
      FindingDiffDtoBuilder() {
      }

      @Generated
      public FindingDiffDto.FindingDiffDtoBuilder newlyReported(final List<FindingDiffItemDto> newlyReported) {
         this.newlyReported = newlyReported;
         return this;
      }

      @Generated
      public FindingDiffDto.FindingDiffDtoBuilder reReported(final List<FindingDiffItemDto> reReported) {
         this.reReported = reReported;
         return this;
      }

      @Generated
      public FindingDiffDto.FindingDiffDtoBuilder notReportedAgain(final List<FindingDiffItemDto> notReportedAgain) {
         this.notReportedAgain = notReportedAgain;
         return this;
      }

      @Generated
      public FindingDiffDto.FindingDiffDtoBuilder updatedIngest(final List<FindingDiffItemDto> updatedIngest) {
         this.updatedIngest = updatedIngest;
         return this;
      }

      @Generated
      public FindingDiffDto build() {
         return new FindingDiffDto(this.newlyReported, this.reReported, this.notReportedAgain, this.updatedIngest);
      }

      @Generated
      @Override
      public String toString() {
         return "FindingDiffDto.FindingDiffDtoBuilder(newlyReported="
            + this.newlyReported
            + ", reReported="
            + this.reReported
            + ", notReportedAgain="
            + this.notReportedAgain
            + ", updatedIngest="
            + this.updatedIngest
            + ")";
      }
   }
}
