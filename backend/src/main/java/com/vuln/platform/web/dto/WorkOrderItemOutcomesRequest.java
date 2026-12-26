package com.vuln.platform.web.dto;

import java.util.List;
import lombok.Generated;

public class WorkOrderItemOutcomesRequest {
   private List<WorkOrderItemOutcomesRequest.ItemOutcome> items;
   private String remark;

   @Generated
   public List<WorkOrderItemOutcomesRequest.ItemOutcome> getItems() {
      return this.items;
   }

   @Generated
   public String getRemark() {
      return this.remark;
   }

   @Generated
   public void setItems(final List<WorkOrderItemOutcomesRequest.ItemOutcome> items) {
      this.items = items;
   }

   @Generated
   public void setRemark(final String remark) {
      this.remark = remark;
   }

   public static class ItemOutcome {
      private Long itemId;
      private String outcome;

      @Generated
      public Long getItemId() {
         return this.itemId;
      }

      @Generated
      public String getOutcome() {
         return this.outcome;
      }

      @Generated
      public void setItemId(final Long itemId) {
         this.itemId = itemId;
      }

      @Generated
      public void setOutcome(final String outcome) {
         this.outcome = outcome;
      }
   }
}
