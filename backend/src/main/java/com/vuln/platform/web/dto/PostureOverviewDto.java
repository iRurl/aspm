package com.vuln.platform.web.dto;

import java.time.LocalDate;
import java.util.List;
import lombok.Generated;

public class PostureOverviewDto {
   private String range;
   private LocalDate from;
   private LocalDate to;
   private Long projectId;
   private PostureOverviewDto.Kpis kpis;
   private List<PostureOverviewDto.SystemTop> systemTop;
   private PostureOverviewDto.Series3 stockTrend;
   private List<PostureOverviewDto.NameRank> highNameRank;
   private PostureOverviewDto.SeriesHigh highTrend;

   @Generated
   PostureOverviewDto(
      final String range,
      final LocalDate from,
      final LocalDate to,
      final Long projectId,
      final PostureOverviewDto.Kpis kpis,
      final List<PostureOverviewDto.SystemTop> systemTop,
      final PostureOverviewDto.Series3 stockTrend,
      final List<PostureOverviewDto.NameRank> highNameRank,
      final PostureOverviewDto.SeriesHigh highTrend
   ) {
      this.range = range;
      this.from = from;
      this.to = to;
      this.projectId = projectId;
      this.kpis = kpis;
      this.systemTop = systemTop;
      this.stockTrend = stockTrend;
      this.highNameRank = highNameRank;
      this.highTrend = highTrend;
   }

   @Generated
   public static PostureOverviewDto.PostureOverviewDtoBuilder builder() {
      return new PostureOverviewDto.PostureOverviewDtoBuilder();
   }

   @Generated
   public String getRange() {
      return this.range;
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
   public Long getProjectId() {
      return this.projectId;
   }

   @Generated
   public PostureOverviewDto.Kpis getKpis() {
      return this.kpis;
   }

   @Generated
   public List<PostureOverviewDto.SystemTop> getSystemTop() {
      return this.systemTop;
   }

   @Generated
   public PostureOverviewDto.Series3 getStockTrend() {
      return this.stockTrend;
   }

   @Generated
   public List<PostureOverviewDto.NameRank> getHighNameRank() {
      return this.highNameRank;
   }

   @Generated
   public PostureOverviewDto.SeriesHigh getHighTrend() {
      return this.highTrend;
   }

   public static class Kpis {
      private long pending;
      private long pendingWoW;
      private long highOpen;
      private long criticalOpen;
      private long newCount;
      private long closedCount;
      private long regulatoryOpen;
      private long regulatoryOverdue;
      private long workOrderOverdue;
      private long workOrderPendingApproval;
      private long gateFail;

      @Generated
      Kpis(
         final long pending,
         final long pendingWoW,
         final long highOpen,
         final long criticalOpen,
         final long newCount,
         final long closedCount,
         final long regulatoryOpen,
         final long regulatoryOverdue,
         final long workOrderOverdue,
         final long workOrderPendingApproval,
         final long gateFail
      ) {
         this.pending = pending;
         this.pendingWoW = pendingWoW;
         this.highOpen = highOpen;
         this.criticalOpen = criticalOpen;
         this.newCount = newCount;
         this.closedCount = closedCount;
         this.regulatoryOpen = regulatoryOpen;
         this.regulatoryOverdue = regulatoryOverdue;
         this.workOrderOverdue = workOrderOverdue;
         this.workOrderPendingApproval = workOrderPendingApproval;
         this.gateFail = gateFail;
      }

      @Generated
      public static PostureOverviewDto.Kpis.KpisBuilder builder() {
         return new PostureOverviewDto.Kpis.KpisBuilder();
      }

      @Generated
      public long getPending() {
         return this.pending;
      }

      @Generated
      public long getPendingWoW() {
         return this.pendingWoW;
      }

      @Generated
      public long getHighOpen() {
         return this.highOpen;
      }

      @Generated
      public long getCriticalOpen() {
         return this.criticalOpen;
      }

      @Generated
      public long getNewCount() {
         return this.newCount;
      }

      @Generated
      public long getClosedCount() {
         return this.closedCount;
      }

      @Generated
      public long getRegulatoryOpen() {
         return this.regulatoryOpen;
      }

      @Generated
      public long getRegulatoryOverdue() {
         return this.regulatoryOverdue;
      }

      @Generated
      public long getWorkOrderOverdue() {
         return this.workOrderOverdue;
      }

      @Generated
      public long getWorkOrderPendingApproval() {
         return this.workOrderPendingApproval;
      }

      @Generated
      public long getGateFail() {
         return this.gateFail;
      }

      @Generated
      public static class KpisBuilder {
         @Generated
         private long pending;
         @Generated
         private long pendingWoW;
         @Generated
         private long highOpen;
         @Generated
         private long criticalOpen;
         @Generated
         private long newCount;
         @Generated
         private long closedCount;
         @Generated
         private long regulatoryOpen;
         @Generated
         private long regulatoryOverdue;
         @Generated
         private long workOrderOverdue;
         @Generated
         private long workOrderPendingApproval;
         @Generated
         private long gateFail;

         @Generated
         KpisBuilder() {
         }

         @Generated
         public PostureOverviewDto.Kpis.KpisBuilder pending(final long pending) {
            this.pending = pending;
            return this;
         }

         @Generated
         public PostureOverviewDto.Kpis.KpisBuilder pendingWoW(final long pendingWoW) {
            this.pendingWoW = pendingWoW;
            return this;
         }

         @Generated
         public PostureOverviewDto.Kpis.KpisBuilder highOpen(final long highOpen) {
            this.highOpen = highOpen;
            return this;
         }

         @Generated
         public PostureOverviewDto.Kpis.KpisBuilder criticalOpen(final long criticalOpen) {
            this.criticalOpen = criticalOpen;
            return this;
         }

         @Generated
         public PostureOverviewDto.Kpis.KpisBuilder newCount(final long newCount) {
            this.newCount = newCount;
            return this;
         }

         @Generated
         public PostureOverviewDto.Kpis.KpisBuilder closedCount(final long closedCount) {
            this.closedCount = closedCount;
            return this;
         }

         @Generated
         public PostureOverviewDto.Kpis.KpisBuilder regulatoryOpen(final long regulatoryOpen) {
            this.regulatoryOpen = regulatoryOpen;
            return this;
         }

         @Generated
         public PostureOverviewDto.Kpis.KpisBuilder regulatoryOverdue(final long regulatoryOverdue) {
            this.regulatoryOverdue = regulatoryOverdue;
            return this;
         }

         @Generated
         public PostureOverviewDto.Kpis.KpisBuilder workOrderOverdue(final long workOrderOverdue) {
            this.workOrderOverdue = workOrderOverdue;
            return this;
         }

         @Generated
         public PostureOverviewDto.Kpis.KpisBuilder workOrderPendingApproval(final long workOrderPendingApproval) {
            this.workOrderPendingApproval = workOrderPendingApproval;
            return this;
         }

         @Generated
         public PostureOverviewDto.Kpis.KpisBuilder gateFail(final long gateFail) {
            this.gateFail = gateFail;
            return this;
         }

         @Generated
         public PostureOverviewDto.Kpis build() {
            return new PostureOverviewDto.Kpis(
               this.pending,
               this.pendingWoW,
               this.highOpen,
               this.criticalOpen,
               this.newCount,
               this.closedCount,
               this.regulatoryOpen,
               this.regulatoryOverdue,
               this.workOrderOverdue,
               this.workOrderPendingApproval,
               this.gateFail
            );
         }

         @Generated
         @Override
         public String toString() {
            return "PostureOverviewDto.Kpis.KpisBuilder(pending="
               + this.pending
               + ", pendingWoW="
               + this.pendingWoW
               + ", highOpen="
               + this.highOpen
               + ", criticalOpen="
               + this.criticalOpen
               + ", newCount="
               + this.newCount
               + ", closedCount="
               + this.closedCount
               + ", regulatoryOpen="
               + this.regulatoryOpen
               + ", regulatoryOverdue="
               + this.regulatoryOverdue
               + ", workOrderOverdue="
               + this.workOrderOverdue
               + ", workOrderPendingApproval="
               + this.workOrderPendingApproval
               + ", gateFail="
               + this.gateFail
               + ")";
         }
      }
   }

   public static class NameRank {
      private String name;
      private String severity;
      private long open;

      @Generated
      NameRank(final String name, final String severity, final long open) {
         this.name = name;
         this.severity = severity;
         this.open = open;
      }

      @Generated
      public static PostureOverviewDto.NameRank.NameRankBuilder builder() {
         return new PostureOverviewDto.NameRank.NameRankBuilder();
      }

      @Generated
      public String getName() {
         return this.name;
      }

      @Generated
      public String getSeverity() {
         return this.severity;
      }

      @Generated
      public long getOpen() {
         return this.open;
      }

      @Generated
      public static class NameRankBuilder {
         @Generated
         private String name;
         @Generated
         private String severity;
         @Generated
         private long open;

         @Generated
         NameRankBuilder() {
         }

         @Generated
         public PostureOverviewDto.NameRank.NameRankBuilder name(final String name) {
            this.name = name;
            return this;
         }

         @Generated
         public PostureOverviewDto.NameRank.NameRankBuilder severity(final String severity) {
            this.severity = severity;
            return this;
         }

         @Generated
         public PostureOverviewDto.NameRank.NameRankBuilder open(final long open) {
            this.open = open;
            return this;
         }

         @Generated
         public PostureOverviewDto.NameRank build() {
            return new PostureOverviewDto.NameRank(this.name, this.severity, this.open);
         }

         @Generated
         @Override
         public String toString() {
            return "PostureOverviewDto.NameRank.NameRankBuilder(name=" + this.name + ", severity=" + this.severity + ", open=" + this.open + ")";
         }
      }
   }

   @Generated
   public static class PostureOverviewDtoBuilder {
      @Generated
      private String range;
      @Generated
      private LocalDate from;
      @Generated
      private LocalDate to;
      @Generated
      private Long projectId;
      @Generated
      private PostureOverviewDto.Kpis kpis;
      @Generated
      private List<PostureOverviewDto.SystemTop> systemTop;
      @Generated
      private PostureOverviewDto.Series3 stockTrend;
      @Generated
      private List<PostureOverviewDto.NameRank> highNameRank;
      @Generated
      private PostureOverviewDto.SeriesHigh highTrend;

      @Generated
      PostureOverviewDtoBuilder() {
      }

      @Generated
      public PostureOverviewDto.PostureOverviewDtoBuilder range(final String range) {
         this.range = range;
         return this;
      }

      @Generated
      public PostureOverviewDto.PostureOverviewDtoBuilder from(final LocalDate from) {
         this.from = from;
         return this;
      }

      @Generated
      public PostureOverviewDto.PostureOverviewDtoBuilder to(final LocalDate to) {
         this.to = to;
         return this;
      }

      @Generated
      public PostureOverviewDto.PostureOverviewDtoBuilder projectId(final Long projectId) {
         this.projectId = projectId;
         return this;
      }

      @Generated
      public PostureOverviewDto.PostureOverviewDtoBuilder kpis(final PostureOverviewDto.Kpis kpis) {
         this.kpis = kpis;
         return this;
      }

      @Generated
      public PostureOverviewDto.PostureOverviewDtoBuilder systemTop(final List<PostureOverviewDto.SystemTop> systemTop) {
         this.systemTop = systemTop;
         return this;
      }

      @Generated
      public PostureOverviewDto.PostureOverviewDtoBuilder stockTrend(final PostureOverviewDto.Series3 stockTrend) {
         this.stockTrend = stockTrend;
         return this;
      }

      @Generated
      public PostureOverviewDto.PostureOverviewDtoBuilder highNameRank(final List<PostureOverviewDto.NameRank> highNameRank) {
         this.highNameRank = highNameRank;
         return this;
      }

      @Generated
      public PostureOverviewDto.PostureOverviewDtoBuilder highTrend(final PostureOverviewDto.SeriesHigh highTrend) {
         this.highTrend = highTrend;
         return this;
      }

      @Generated
      public PostureOverviewDto build() {
         return new PostureOverviewDto(
            this.range, this.from, this.to, this.projectId, this.kpis, this.systemTop, this.stockTrend, this.highNameRank, this.highTrend
         );
      }

      @Generated
      @Override
      public String toString() {
         return "PostureOverviewDto.PostureOverviewDtoBuilder(range="
            + this.range
            + ", from="
            + this.from
            + ", to="
            + this.to
            + ", projectId="
            + this.projectId
            + ", kpis="
            + this.kpis
            + ", systemTop="
            + this.systemTop
            + ", stockTrend="
            + this.stockTrend
            + ", highNameRank="
            + this.highNameRank
            + ", highTrend="
            + this.highTrend
            + ")";
      }
   }

   public static class Series3 {
      private List<String> labels;
      private List<Long> stock;
      private List<Long> opened;
      private List<Long> closed;

      @Generated
      Series3(final List<String> labels, final List<Long> stock, final List<Long> opened, final List<Long> closed) {
         this.labels = labels;
         this.stock = stock;
         this.opened = opened;
         this.closed = closed;
      }

      @Generated
      public static PostureOverviewDto.Series3.Series3Builder builder() {
         return new PostureOverviewDto.Series3.Series3Builder();
      }

      @Generated
      public List<String> getLabels() {
         return this.labels;
      }

      @Generated
      public List<Long> getStock() {
         return this.stock;
      }

      @Generated
      public List<Long> getOpened() {
         return this.opened;
      }

      @Generated
      public List<Long> getClosed() {
         return this.closed;
      }

      @Generated
      public static class Series3Builder {
         @Generated
         private List<String> labels;
         @Generated
         private List<Long> stock;
         @Generated
         private List<Long> opened;
         @Generated
         private List<Long> closed;

         @Generated
         Series3Builder() {
         }

         @Generated
         public PostureOverviewDto.Series3.Series3Builder labels(final List<String> labels) {
            this.labels = labels;
            return this;
         }

         @Generated
         public PostureOverviewDto.Series3.Series3Builder stock(final List<Long> stock) {
            this.stock = stock;
            return this;
         }

         @Generated
         public PostureOverviewDto.Series3.Series3Builder opened(final List<Long> opened) {
            this.opened = opened;
            return this;
         }

         @Generated
         public PostureOverviewDto.Series3.Series3Builder closed(final List<Long> closed) {
            this.closed = closed;
            return this;
         }

         @Generated
         public PostureOverviewDto.Series3 build() {
            return new PostureOverviewDto.Series3(this.labels, this.stock, this.opened, this.closed);
         }

         @Generated
         @Override
         public String toString() {
            return "PostureOverviewDto.Series3.Series3Builder(labels="
               + this.labels
               + ", stock="
               + this.stock
               + ", opened="
               + this.opened
               + ", closed="
               + this.closed
               + ")";
         }
      }
   }

   public static class SeriesHigh {
      private List<String> labels;
      private List<Long> criticalOpen;
      private List<Long> highOpen;
      private List<Long> opened;
      private List<Long> closed;

      @Generated
      SeriesHigh(final List<String> labels, final List<Long> criticalOpen, final List<Long> highOpen, final List<Long> opened, final List<Long> closed) {
         this.labels = labels;
         this.criticalOpen = criticalOpen;
         this.highOpen = highOpen;
         this.opened = opened;
         this.closed = closed;
      }

      @Generated
      public static PostureOverviewDto.SeriesHigh.SeriesHighBuilder builder() {
         return new PostureOverviewDto.SeriesHigh.SeriesHighBuilder();
      }

      @Generated
      public List<String> getLabels() {
         return this.labels;
      }

      @Generated
      public List<Long> getCriticalOpen() {
         return this.criticalOpen;
      }

      @Generated
      public List<Long> getHighOpen() {
         return this.highOpen;
      }

      @Generated
      public List<Long> getOpened() {
         return this.opened;
      }

      @Generated
      public List<Long> getClosed() {
         return this.closed;
      }

      @Generated
      public static class SeriesHighBuilder {
         @Generated
         private List<String> labels;
         @Generated
         private List<Long> criticalOpen;
         @Generated
         private List<Long> highOpen;
         @Generated
         private List<Long> opened;
         @Generated
         private List<Long> closed;

         @Generated
         SeriesHighBuilder() {
         }

         @Generated
         public PostureOverviewDto.SeriesHigh.SeriesHighBuilder labels(final List<String> labels) {
            this.labels = labels;
            return this;
         }

         @Generated
         public PostureOverviewDto.SeriesHigh.SeriesHighBuilder criticalOpen(final List<Long> criticalOpen) {
            this.criticalOpen = criticalOpen;
            return this;
         }

         @Generated
         public PostureOverviewDto.SeriesHigh.SeriesHighBuilder highOpen(final List<Long> highOpen) {
            this.highOpen = highOpen;
            return this;
         }

         @Generated
         public PostureOverviewDto.SeriesHigh.SeriesHighBuilder opened(final List<Long> opened) {
            this.opened = opened;
            return this;
         }

         @Generated
         public PostureOverviewDto.SeriesHigh.SeriesHighBuilder closed(final List<Long> closed) {
            this.closed = closed;
            return this;
         }

         @Generated
         public PostureOverviewDto.SeriesHigh build() {
            return new PostureOverviewDto.SeriesHigh(this.labels, this.criticalOpen, this.highOpen, this.opened, this.closed);
         }

         @Generated
         @Override
         public String toString() {
            return "PostureOverviewDto.SeriesHigh.SeriesHighBuilder(labels="
               + this.labels
               + ", criticalOpen="
               + this.criticalOpen
               + ", highOpen="
               + this.highOpen
               + ", opened="
               + this.opened
               + ", closed="
               + this.closed
               + ")";
         }
      }
   }

   public static class SystemTop {
      private Long id;
      private String name;
      private long pending;
      private long high;

      @Generated
      SystemTop(final Long id, final String name, final long pending, final long high) {
         this.id = id;
         this.name = name;
         this.pending = pending;
         this.high = high;
      }

      @Generated
      public static PostureOverviewDto.SystemTop.SystemTopBuilder builder() {
         return new PostureOverviewDto.SystemTop.SystemTopBuilder();
      }

      @Generated
      public Long getId() {
         return this.id;
      }

      @Generated
      public String getName() {
         return this.name;
      }

      @Generated
      public long getPending() {
         return this.pending;
      }

      @Generated
      public long getHigh() {
         return this.high;
      }

      @Generated
      public static class SystemTopBuilder {
         @Generated
         private Long id;
         @Generated
         private String name;
         @Generated
         private long pending;
         @Generated
         private long high;

         @Generated
         SystemTopBuilder() {
         }

         @Generated
         public PostureOverviewDto.SystemTop.SystemTopBuilder id(final Long id) {
            this.id = id;
            return this;
         }

         @Generated
         public PostureOverviewDto.SystemTop.SystemTopBuilder name(final String name) {
            this.name = name;
            return this;
         }

         @Generated
         public PostureOverviewDto.SystemTop.SystemTopBuilder pending(final long pending) {
            this.pending = pending;
            return this;
         }

         @Generated
         public PostureOverviewDto.SystemTop.SystemTopBuilder high(final long high) {
            this.high = high;
            return this;
         }

         @Generated
         public PostureOverviewDto.SystemTop build() {
            return new PostureOverviewDto.SystemTop(this.id, this.name, this.pending, this.high);
         }

         @Generated
         @Override
         public String toString() {
            return "PostureOverviewDto.SystemTop.SystemTopBuilder(id="
               + this.id
               + ", name="
               + this.name
               + ", pending="
               + this.pending
               + ", high="
               + this.high
               + ")";
         }
      }
   }
}
