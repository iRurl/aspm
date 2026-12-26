package com.vuln.platform.web.dto;

import lombok.Generated;

public class SyncPullResponseDto {
   private Long scanTaskId;
   private Long syncJobId;
   private int rawUpserted;
   private int inserted;
   private int updated;
   private int skipped;
   private int rejected;
   private int autoClosed;
   private String gateResult;
   private String gateReason;
   private Boolean asyncAccepted;
   private String status;
   private String message;

   @Generated
   SyncPullResponseDto(
      final Long scanTaskId,
      final Long syncJobId,
      final int rawUpserted,
      final int inserted,
      final int updated,
      final int skipped,
      final int rejected,
      final int autoClosed,
      final String gateResult,
      final String gateReason,
      final Boolean asyncAccepted,
      final String status,
      final String message
   ) {
      this.scanTaskId = scanTaskId;
      this.syncJobId = syncJobId;
      this.rawUpserted = rawUpserted;
      this.inserted = inserted;
      this.updated = updated;
      this.skipped = skipped;
      this.rejected = rejected;
      this.autoClosed = autoClosed;
      this.gateResult = gateResult;
      this.gateReason = gateReason;
      this.asyncAccepted = asyncAccepted;
      this.status = status;
      this.message = message;
   }

   @Generated
   public static SyncPullResponseDto.SyncPullResponseDtoBuilder builder() {
      return new SyncPullResponseDto.SyncPullResponseDtoBuilder();
   }

   @Generated
   public Long getScanTaskId() {
      return this.scanTaskId;
   }

   @Generated
   public Long getSyncJobId() {
      return this.syncJobId;
   }

   @Generated
   public int getRawUpserted() {
      return this.rawUpserted;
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
   public Boolean getAsyncAccepted() {
      return this.asyncAccepted;
   }

   @Generated
   public String getStatus() {
      return this.status;
   }

   @Generated
   public String getMessage() {
      return this.message;
   }

   @Generated
   public static class SyncPullResponseDtoBuilder {
      @Generated
      private Long scanTaskId;
      @Generated
      private Long syncJobId;
      @Generated
      private int rawUpserted;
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
      private Boolean asyncAccepted;
      @Generated
      private String status;
      @Generated
      private String message;

      @Generated
      SyncPullResponseDtoBuilder() {
      }

      @Generated
      public SyncPullResponseDto.SyncPullResponseDtoBuilder scanTaskId(final Long scanTaskId) {
         this.scanTaskId = scanTaskId;
         return this;
      }

      @Generated
      public SyncPullResponseDto.SyncPullResponseDtoBuilder syncJobId(final Long syncJobId) {
         this.syncJobId = syncJobId;
         return this;
      }

      @Generated
      public SyncPullResponseDto.SyncPullResponseDtoBuilder rawUpserted(final int rawUpserted) {
         this.rawUpserted = rawUpserted;
         return this;
      }

      @Generated
      public SyncPullResponseDto.SyncPullResponseDtoBuilder inserted(final int inserted) {
         this.inserted = inserted;
         return this;
      }

      @Generated
      public SyncPullResponseDto.SyncPullResponseDtoBuilder updated(final int updated) {
         this.updated = updated;
         return this;
      }

      @Generated
      public SyncPullResponseDto.SyncPullResponseDtoBuilder skipped(final int skipped) {
         this.skipped = skipped;
         return this;
      }

      @Generated
      public SyncPullResponseDto.SyncPullResponseDtoBuilder rejected(final int rejected) {
         this.rejected = rejected;
         return this;
      }

      @Generated
      public SyncPullResponseDto.SyncPullResponseDtoBuilder autoClosed(final int autoClosed) {
         this.autoClosed = autoClosed;
         return this;
      }

      @Generated
      public SyncPullResponseDto.SyncPullResponseDtoBuilder gateResult(final String gateResult) {
         this.gateResult = gateResult;
         return this;
      }

      @Generated
      public SyncPullResponseDto.SyncPullResponseDtoBuilder gateReason(final String gateReason) {
         this.gateReason = gateReason;
         return this;
      }

      @Generated
      public SyncPullResponseDto.SyncPullResponseDtoBuilder asyncAccepted(final Boolean asyncAccepted) {
         this.asyncAccepted = asyncAccepted;
         return this;
      }

      @Generated
      public SyncPullResponseDto.SyncPullResponseDtoBuilder status(final String status) {
         this.status = status;
         return this;
      }

      @Generated
      public SyncPullResponseDto.SyncPullResponseDtoBuilder message(final String message) {
         this.message = message;
         return this;
      }

      @Generated
      public SyncPullResponseDto build() {
         return new SyncPullResponseDto(
            this.scanTaskId,
            this.syncJobId,
            this.rawUpserted,
            this.inserted,
            this.updated,
            this.skipped,
            this.rejected,
            this.autoClosed,
            this.gateResult,
            this.gateReason,
            this.asyncAccepted,
            this.status,
            this.message
         );
      }

      @Generated
      @Override
      public String toString() {
         return "SyncPullResponseDto.SyncPullResponseDtoBuilder(scanTaskId="
            + this.scanTaskId
            + ", syncJobId="
            + this.syncJobId
            + ", rawUpserted="
            + this.rawUpserted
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
            + ", asyncAccepted="
            + this.asyncAccepted
            + ", status="
            + this.status
            + ", message="
            + this.message
            + ")";
      }
   }
}
