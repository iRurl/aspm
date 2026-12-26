package com.vuln.platform.web.dto;

import java.util.List;
import lombok.Generated;

public class IngestBatchResultDto {
   private Long syncJobId;
   private int inserted;
   private int updated;
   private int skipped;
   private int rejected;
   private int autoClosed;
   private String gateResult;
   private String gateReason;
   private List<IngestItemResultDto> items;

   @Generated
   IngestBatchResultDto(
      final Long syncJobId,
      final int inserted,
      final int updated,
      final int skipped,
      final int rejected,
      final int autoClosed,
      final String gateResult,
      final String gateReason,
      final List<IngestItemResultDto> items
   ) {
      this.syncJobId = syncJobId;
      this.inserted = inserted;
      this.updated = updated;
      this.skipped = skipped;
      this.rejected = rejected;
      this.autoClosed = autoClosed;
      this.gateResult = gateResult;
      this.gateReason = gateReason;
      this.items = items;
   }

   @Generated
   public static IngestBatchResultDto.IngestBatchResultDtoBuilder builder() {
      return new IngestBatchResultDto.IngestBatchResultDtoBuilder();
   }

   @Generated
   public Long getSyncJobId() {
      return this.syncJobId;
   }

   @Generated
   public int getInserted() {
      return this.inserted;
   }

   @Generated
   public int getUpdated() {
      return this.updated;
   }

   @Generated
   public int getSkipped() {
      return this.skipped;
   }

   @Generated
   public int getRejected() {
      return this.rejected;
   }

   @Generated
   public int getAutoClosed() {
      return this.autoClosed;
   }

   @Generated
   public String getGateResult() {
      return this.gateResult;
   }

   @Generated
   public String getGateReason() {
      return this.gateReason;
   }

   @Generated
   public List<IngestItemResultDto> getItems() {
      return this.items;
   }

   @Generated
   public static class IngestBatchResultDtoBuilder {
      @Generated
      private Long syncJobId;
      @Generated
      private int inserted;
      @Generated
      private int updated;
      @Generated
      private int skipped;
      @Generated
      private int rejected;
      @Generated
      private int autoClosed;
      @Generated
      private String gateResult;
      @Generated
      private String gateReason;
      @Generated
      private List<IngestItemResultDto> items;

      @Generated
      IngestBatchResultDtoBuilder() {
      }

      @Generated
      public IngestBatchResultDto.IngestBatchResultDtoBuilder syncJobId(final Long syncJobId) {
         this.syncJobId = syncJobId;
         return this;
      }

      @Generated
      public IngestBatchResultDto.IngestBatchResultDtoBuilder inserted(final int inserted) {
         this.inserted = inserted;
         return this;
      }

      @Generated
      public IngestBatchResultDto.IngestBatchResultDtoBuilder updated(final int updated) {
         this.updated = updated;
         return this;
      }

      @Generated
      public IngestBatchResultDto.IngestBatchResultDtoBuilder skipped(final int skipped) {
         this.skipped = skipped;
         return this;
      }

      @Generated
      public IngestBatchResultDto.IngestBatchResultDtoBuilder rejected(final int rejected) {
         this.rejected = rejected;
         return this;
      }

      @Generated
      public IngestBatchResultDto.IngestBatchResultDtoBuilder autoClosed(final int autoClosed) {
         this.autoClosed = autoClosed;
         return this;
      }

      @Generated
      public IngestBatchResultDto.IngestBatchResultDtoBuilder gateResult(final String gateResult) {
         this.gateResult = gateResult;
         return this;
      }

      @Generated
      public IngestBatchResultDto.IngestBatchResultDtoBuilder gateReason(final String gateReason) {
         this.gateReason = gateReason;
         return this;
      }

      @Generated
      public IngestBatchResultDto.IngestBatchResultDtoBuilder items(final List<IngestItemResultDto> items) {
         this.items = items;
         return this;
      }

      @Generated
      public IngestBatchResultDto build() {
         return new IngestBatchResultDto(
            this.syncJobId, this.inserted, this.updated, this.skipped, this.rejected, this.autoClosed, this.gateResult, this.gateReason, this.items
         );
      }

      @Generated
      @Override
      public String toString() {
         return "IngestBatchResultDto.IngestBatchResultDtoBuilder(syncJobId="
            + this.syncJobId
            + ", inserted="
            + this.inserted
            + ", updated="
            + this.updated
            + ", skipped="
            + this.skipped
            + ", rejected="
            + this.rejected
            + ", autoClosed="
            + this.autoClosed
            + ", gateResult="
            + this.gateResult
            + ", gateReason="
            + this.gateReason
            + ", items="
            + this.items
            + ")";
      }
   }
}
