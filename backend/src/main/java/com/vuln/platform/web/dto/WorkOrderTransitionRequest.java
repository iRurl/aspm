package com.vuln.platform.web.dto;

import java.util.List;
import lombok.Generated;

public class WorkOrderTransitionRequest {
   private String toStage;
   private String remark;
   private List<WorkOrderItemOutcomesRequest.ItemOutcome> itemOutcomes;

   @Generated
   public String getToStage() {
      return this.toStage;
   }

   @Generated
   public String getRemark() {
      return this.remark;
   }

   @Generated
   public List<WorkOrderItemOutcomesRequest.ItemOutcome> getItemOutcomes() {
      return this.itemOutcomes;
   }

   @Generated
   public void setToStage(final String toStage) {
      this.toStage = toStage;
   }

   @Generated
   public void setRemark(final String remark) {
      this.remark = remark;
   }

   @Generated
   public void setItemOutcomes(final List<WorkOrderItemOutcomesRequest.ItemOutcome> itemOutcomes) {
      this.itemOutcomes = itemOutcomes;
   }
}
