package com.vuln.platform.web.dto;

import java.util.List;
import lombok.Generated;

public class VulnDiffDto {
   private List<VulnDiffItemDto> added;
   private List<VulnDiffItemDto> fixed;
   private List<VulnDiffItemDto> open;
   private List<VulnDiffItemDto> regressed;

   @Generated
   VulnDiffDto(final List<VulnDiffItemDto> added, final List<VulnDiffItemDto> fixed, final List<VulnDiffItemDto> open, final List<VulnDiffItemDto> regressed) {
      this.added = added;
      this.fixed = fixed;
      this.open = open;
      this.regressed = regressed;
   }

   @Generated
   public static VulnDiffDto.VulnDiffDtoBuilder builder() {
      return new VulnDiffDto.VulnDiffDtoBuilder();
   }

   @Generated
   public List<VulnDiffItemDto> getAdded() {
      return this.added;
   }

   @Generated
   public List<VulnDiffItemDto> getFixed() {
      return this.fixed;
   }

   @Generated
   public List<VulnDiffItemDto> getOpen() {
      return this.open;
   }

   @Generated
   public List<VulnDiffItemDto> getRegressed() {
      return this.regressed;
   }

   @Generated
   public static class VulnDiffDtoBuilder {
      @Generated
      private List<VulnDiffItemDto> added;
      @Generated
      private List<VulnDiffItemDto> fixed;
      @Generated
      private List<VulnDiffItemDto> open;
      @Generated
      private List<VulnDiffItemDto> regressed;

      @Generated
      VulnDiffDtoBuilder() {
      }

      @Generated
      public VulnDiffDto.VulnDiffDtoBuilder added(final List<VulnDiffItemDto> added) {
         this.added = added;
         return this;
      }

      @Generated
      public VulnDiffDto.VulnDiffDtoBuilder fixed(final List<VulnDiffItemDto> fixed) {
         this.fixed = fixed;
         return this;
      }

      @Generated
      public VulnDiffDto.VulnDiffDtoBuilder open(final List<VulnDiffItemDto> open) {
         this.open = open;
         return this;
      }

      @Generated
      public VulnDiffDto.VulnDiffDtoBuilder regressed(final List<VulnDiffItemDto> regressed) {
         this.regressed = regressed;
         return this;
      }

      @Generated
      public VulnDiffDto build() {
         return new VulnDiffDto(this.added, this.fixed, this.open, this.regressed);
      }

      @Generated
      @Override
      public String toString() {
         return "VulnDiffDto.VulnDiffDtoBuilder(added=" + this.added + ", fixed=" + this.fixed + ", open=" + this.open + ", regressed=" + this.regressed + ")";
      }
   }
}
