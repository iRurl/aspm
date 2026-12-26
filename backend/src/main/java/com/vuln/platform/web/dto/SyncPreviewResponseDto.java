package com.vuln.platform.web.dto;

import java.util.List;
import java.util.Map;
import lombok.Generated;

public class SyncPreviewResponseDto {
   private int totalPulled;
   private int previewCount;
   private List<Map<String, Object>> samples;

   @Generated
   SyncPreviewResponseDto(final int totalPulled, final int previewCount, final List<Map<String, Object>> samples) {
      this.totalPulled = totalPulled;
      this.previewCount = previewCount;
      this.samples = samples;
   }

   @Generated
   public static SyncPreviewResponseDto.SyncPreviewResponseDtoBuilder builder() {
      return new SyncPreviewResponseDto.SyncPreviewResponseDtoBuilder();
   }

   @Generated
   public int getTotalPulled() {
      return this.totalPulled;
   }

   @Generated
   public int getPreviewCount() {
      return this.previewCount;
   }

   @Generated
   public List<Map<String, Object>> getSamples() {
      return this.samples;
   }

   @Generated
   public static class SyncPreviewResponseDtoBuilder {
      @Generated
      private int totalPulled;
      @Generated
      private int previewCount;
      @Generated
      private List<Map<String, Object>> samples;

      @Generated
      SyncPreviewResponseDtoBuilder() {
      }

      @Generated
      public SyncPreviewResponseDto.SyncPreviewResponseDtoBuilder totalPulled(final int totalPulled) {
         this.totalPulled = totalPulled;
         return this;
      }

      @Generated
      public SyncPreviewResponseDto.SyncPreviewResponseDtoBuilder previewCount(final int previewCount) {
         this.previewCount = previewCount;
         return this;
      }

      @Generated
      public SyncPreviewResponseDto.SyncPreviewResponseDtoBuilder samples(final List<Map<String, Object>> samples) {
         this.samples = samples;
         return this;
      }

      @Generated
      public SyncPreviewResponseDto build() {
         return new SyncPreviewResponseDto(this.totalPulled, this.previewCount, this.samples);
      }

      @Generated
      @Override
      public String toString() {
         return "SyncPreviewResponseDto.SyncPreviewResponseDtoBuilder(totalPulled="
            + this.totalPulled
            + ", previewCount="
            + this.previewCount
            + ", samples="
            + this.samples
            + ")";
      }
   }
}
