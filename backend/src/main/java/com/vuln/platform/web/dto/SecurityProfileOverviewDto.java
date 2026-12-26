package com.vuln.platform.web.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.Generated;

public class SecurityProfileOverviewDto {
   private String scopeType;
   private Long scopeId;
   private String title;
   private LocalDate from;
   private LocalDate to;
   private Map<String, Object> vulnStats;
   private Map<String, Object> scanStats;
   private List<Map<String, Object>> share;
   private Map<String, Object> assetSummary;
   private Map<String, Object> assetTree;
   private String baselineScanAt;

   @Generated
   SecurityProfileOverviewDto(
      final String scopeType,
      final Long scopeId,
      final String title,
      final LocalDate from,
      final LocalDate to,
      final Map<String, Object> vulnStats,
      final Map<String, Object> scanStats,
      final List<Map<String, Object>> share,
      final Map<String, Object> assetSummary,
      final Map<String, Object> assetTree,
      final String baselineScanAt
   ) {
      this.scopeType = scopeType;
      this.scopeId = scopeId;
      this.title = title;
      this.from = from;
      this.to = to;
      this.vulnStats = vulnStats;
      this.scanStats = scanStats;
      this.share = share;
      this.assetSummary = assetSummary;
      this.assetTree = assetTree;
      this.baselineScanAt = baselineScanAt;
   }

   @Generated
   public static SecurityProfileOverviewDto.SecurityProfileOverviewDtoBuilder builder() {
      return new SecurityProfileOverviewDto.SecurityProfileOverviewDtoBuilder();
   }

   @Generated
   public String getScopeType() {
      return this.scopeType;
   }

   @Generated
   public Long getScopeId() {
      return this.scopeId;
   }

   @Generated
   public String getTitle() {
      return this.title;
   }

   @Generated
   public LocalDate getFrom() {
      return this.from;
   }

   @Generated
   public LocalDate getTo() {
      return this.to;
   }

   @Generated
   public Map<String, Object> getVulnStats() {
      return this.vulnStats;
   }

   @Generated
   public Map<String, Object> getScanStats() {
      return this.scanStats;
   }

   @Generated
   public List<Map<String, Object>> getShare() {
      return this.share;
   }

   @Generated
   public Map<String, Object> getAssetSummary() {
      return this.assetSummary;
   }

   @Generated
   public Map<String, Object> getAssetTree() {
      return this.assetTree;
   }

   @Generated
   public String getBaselineScanAt() {
      return this.baselineScanAt;
   }

   @Generated
   public static class SecurityProfileOverviewDtoBuilder {
      @Generated
      private String scopeType;
      @Generated
      private Long scopeId;
      @Generated
      private String title;
      @Generated
      private LocalDate from;
      @Generated
      private LocalDate to;
      @Generated
      private Map<String, Object> vulnStats;
      @Generated
      private Map<String, Object> scanStats;
      @Generated
      private List<Map<String, Object>> share;
      @Generated
      private Map<String, Object> assetSummary;
      @Generated
      private Map<String, Object> assetTree;
      @Generated
      private String baselineScanAt;

      @Generated
      SecurityProfileOverviewDtoBuilder() {
      }

      @Generated
      public SecurityProfileOverviewDto.SecurityProfileOverviewDtoBuilder scopeType(final String scopeType) {
         this.scopeType = scopeType;
         return this;
      }

      @Generated
      public SecurityProfileOverviewDto.SecurityProfileOverviewDtoBuilder scopeId(final Long scopeId) {
         this.scopeId = scopeId;
         return this;
      }

      @Generated
      public SecurityProfileOverviewDto.SecurityProfileOverviewDtoBuilder title(final String title) {
         this.title = title;
         return this;
      }

      @Generated
      public SecurityProfileOverviewDto.SecurityProfileOverviewDtoBuilder from(final LocalDate from) {
         this.from = from;
         return this;
      }

      @Generated
      public SecurityProfileOverviewDto.SecurityProfileOverviewDtoBuilder to(final LocalDate to) {
         this.to = to;
         return this;
      }

      @Generated
      public SecurityProfileOverviewDto.SecurityProfileOverviewDtoBuilder vulnStats(final Map<String, Object> vulnStats) {
         this.vulnStats = vulnStats;
         return this;
      }

      @Generated
      public SecurityProfileOverviewDto.SecurityProfileOverviewDtoBuilder scanStats(final Map<String, Object> scanStats) {
         this.scanStats = scanStats;
         return this;
      }

      @Generated
      public SecurityProfileOverviewDto.SecurityProfileOverviewDtoBuilder share(final List<Map<String, Object>> share) {
         this.share = share;
         return this;
      }

      @Generated
      public SecurityProfileOverviewDto.SecurityProfileOverviewDtoBuilder assetSummary(final Map<String, Object> assetSummary) {
         this.assetSummary = assetSummary;
         return this;
      }

      @Generated
      public SecurityProfileOverviewDto.SecurityProfileOverviewDtoBuilder assetTree(final Map<String, Object> assetTree) {
         this.assetTree = assetTree;
         return this;
      }

      @Generated
      public SecurityProfileOverviewDto.SecurityProfileOverviewDtoBuilder baselineScanAt(final String baselineScanAt) {
         this.baselineScanAt = baselineScanAt;
         return this;
      }

      @Generated
      public SecurityProfileOverviewDto build() {
         return new SecurityProfileOverviewDto(
            this.scopeType,
            this.scopeId,
            this.title,
            this.from,
            this.to,
            this.vulnStats,
            this.scanStats,
            this.share,
            this.assetSummary,
            this.assetTree,
            this.baselineScanAt
         );
      }

      @Generated
      @Override
      public String toString() {
         return "SecurityProfileOverviewDto.SecurityProfileOverviewDtoBuilder(scopeType="
            + this.scopeType
            + ", scopeId="
            + this.scopeId
            + ", title="
            + this.title
            + ", from="
            + this.from
            + ", to="
            + this.to
            + ", vulnStats="
            + this.vulnStats
            + ", scanStats="
            + this.scanStats
            + ", share="
            + this.share
            + ", assetSummary="
            + this.assetSummary
            + ", assetTree="
            + this.assetTree
            + ", baselineScanAt="
            + this.baselineScanAt
            + ")";
      }
   }
}
