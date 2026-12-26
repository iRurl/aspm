package com.vuln.platform.web.dto;

import lombok.Generated;

public class WorkOrderReassignRequest {
   private Long assigneeId;
   private String remark;

   @Generated
   public Long getAssigneeId() {
      return this.assigneeId;
   }

   @Generated
   public String getRemark() {
      return this.remark;
   }

   @Generated
   public void setAssigneeId(final Long assigneeId) {
      this.assigneeId = assigneeId;
   }

   @Generated
   public void setRemark(final String remark) {
      this.remark = remark;
   }
}
