package com.vuln.platform.web.dto;

import java.util.List;
import lombok.Generated;

public class SecurityProfileTrendsDto {
   private String granularity;
   private List<String> labels;
   private List<Integer> newVuln;
   private List<Integer> total;
   private List<Integer> pending;
   private List<Integer> baseline;
   private String rangeHint;

   @Generated
   SecurityProfileTrendsDto(
      final String granularity,
      final List<String> labels,
      final List<Integer> newVuln,
      final List<Integer> total,
      final List<Integer> pending,
      final List<Integer> baseline,
      final String rangeHint
   ) {
      this.granularity = granularity;
      this.labels = labels;
      this.newVuln = newVuln;
      this.total = total;
      this.pending = pending;
      this.baseline = baseline;
      this.rangeHint = rangeHint;
   }

   @Generated
   public static SecurityProfileTrendsDto.SecurityProfileTrendsDtoBuilder builder() {
      return new SecurityProfileTrendsDto.SecurityProfileTrendsDtoBuilder();
   }

   @Generated
   public String getGranularity() {
      return this.granularity;
   }

   @Generated
   public List<String> getLabels() {
      return this.labels;
   }

   @Generated
   public List<Integer> getNewVuln() {
      return this.newVuln;
   }

   @Generated
   public List<Integer> getTotal() {
      return this.total;
   }

   @Generated
   public List<Integer> getPending() {
      return this.pending;
   }

   @Generated
   public List<Integer> getBaseline() {
      return this.baseline;
   }

   @Generated
   public String getRangeHint() {
      return this.rangeHint;
   }

   @Generated
   public static class SecurityProfileTrendsDtoBuilder {
      @Generated
      private String granularity;
      @Generated
      private List<String> labels;
      @Generated
      private List<Integer> newVuln;
      @Generated
      private List<Integer> total;
      @Generated
      private List<Integer> pending;
      @Generated
      private List<Integer> baseline;
      @Generated
      private String rangeHint;

      @Generated
      SecurityProfileTrendsDtoBuilder() {
      }

      @Generated
      public SecurityProfileTrendsDto.SecurityProfileTrendsDtoBuilder granularity(final String granularity) {
         this.granularity = granularity;
         return this;
      }

      @Generated
      public SecurityProfileTrendsDto.SecurityProfileTrendsDtoBuilder labels(final List<String> labels) {
         this.labels = labels;
         return this;
      }

      @Generated
      public SecurityProfileTrendsDto.SecurityProfileTrendsDtoBuilder newVuln(final List<Integer> newVuln) {
         this.newVuln = newVuln;
         return this;
      }

      @Generated
      public SecurityProfileTrendsDto.SecurityProfileTrendsDtoBuilder total(final List<Integer> total) {
         this.total = total;
         return this;
      }

      @Generated
      public SecurityProfileTrendsDto.SecurityProfileTrendsDtoBuilder pending(final List<Integer> pending) {
         this.pending = pending;
         return this;
      }

      @Generated
      public SecurityProfileTrendsDto.SecurityProfileTrendsDtoBuilder baseline(final List<Integer> baseline) {
         this.baseline = baseline;
         return this;
      }

      @Generated
      public SecurityProfileTrendsDto.SecurityProfileTrendsDtoBuilder rangeHint(final String rangeHint) {
         this.rangeHint = rangeHint;
         return this;
      }

      @Generated
      public SecurityProfileTrendsDto build() {
         return new SecurityProfileTrendsDto(this.granularity, this.labels, this.newVuln, this.total, this.pending, this.baseline, this.rangeHint);
      }

      @Generated
      @Override
      public String toString() {
         return "SecurityProfileTrendsDto.SecurityProfileTrendsDtoBuilder(granularity="
            + this.granularity
            + ", labels="
            + this.labels
            + ", newVuln="
            + this.newVuln
            + ", total="
            + this.total
            + ", pending="
            + this.pending
            + ", baseline="
            + this.baseline
            + ", rangeHint="
            + this.rangeHint
            + ")";
      }
   }
}
