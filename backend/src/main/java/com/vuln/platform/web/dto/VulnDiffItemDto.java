package com.vuln.platform.web.dto;

import lombok.Generated;

public class VulnDiffItemDto {
   private Long vulnerabilityId;
   private String title;
   private String severityLevel;
   private String dispositionStatus;
   private String vendorVulnId;

   @Generated
   VulnDiffItemDto(final Long vulnerabilityId, final String title, final String severityLevel, final String dispositionStatus, final String vendorVulnId) {
      this.vulnerabilityId = vulnerabilityId;
      this.title = title;
      this.severityLevel = severityLevel;
      this.dispositionStatus = dispositionStatus;
      this.vendorVulnId = vendorVulnId;
   }

   @Generated
   public static VulnDiffItemDto.VulnDiffItemDtoBuilder builder() {
      return new VulnDiffItemDto.VulnDiffItemDtoBuilder();
   }

   @Generated
   public Long getVulnerabilityId() {
      return this.vulnerabilityId;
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
   public String getDispositionStatus() {
      return this.dispositionStatus;
   }

   @Generated
   public String getVendorVulnId() {
      return this.vendorVulnId;
   }

   @Generated
   public static class VulnDiffItemDtoBuilder {
      @Generated
      private Long vulnerabilityId;
      @Generated
      private String title;
      @Generated
      private String severityLevel;
      @Generated
      private String dispositionStatus;
      @Generated
      private String vendorVulnId;

      @Generated
      VulnDiffItemDtoBuilder() {
      }

      @Generated
      public VulnDiffItemDto.VulnDiffItemDtoBuilder vulnerabilityId(final Long vulnerabilityId) {
         this.vulnerabilityId = vulnerabilityId;
         return this;
      }

      @Generated
      public VulnDiffItemDto.VulnDiffItemDtoBuilder title(final String title) {
         this.title = title;
         return this;
      }

      @Generated
      public VulnDiffItemDto.VulnDiffItemDtoBuilder severityLevel(final String severityLevel) {
         this.severityLevel = severityLevel;
         return this;
      }

      @Generated
      public VulnDiffItemDto.VulnDiffItemDtoBuilder dispositionStatus(final String dispositionStatus) {
         this.dispositionStatus = dispositionStatus;
         return this;
      }

      @Generated
      public VulnDiffItemDto.VulnDiffItemDtoBuilder vendorVulnId(final String vendorVulnId) {
         this.vendorVulnId = vendorVulnId;
         return this;
      }

      @Generated
      public VulnDiffItemDto build() {
         return new VulnDiffItemDto(this.vulnerabilityId, this.title, this.severityLevel, this.dispositionStatus, this.vendorVulnId);
      }

      @Generated
      @Override
      public String toString() {
         return "VulnDiffItemDto.VulnDiffItemDtoBuilder(vulnerabilityId="
            + this.vulnerabilityId
            + ", title="
            + this.title
            + ", severityLevel="
            + this.severityLevel
            + ", dispositionStatus="
            + this.dispositionStatus
            + ", vendorVulnId="
            + this.vendorVulnId
            + ")";
      }
   }
}
