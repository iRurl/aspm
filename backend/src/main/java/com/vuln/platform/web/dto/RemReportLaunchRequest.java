package com.vuln.platform.web.dto;

import java.util.List;
import java.util.Map;
import lombok.Generated;

public class RemReportLaunchRequest {
   private String mode;
   private List<Long> ids;
   private Map<String, Object> filter;
   private String remark;
   private String title;

   @Generated
   public String getMode() {
      return this.mode;
   }

   @Generated
   public List<Long> getIds() {
      return this.ids;
   }

   @Generated
   public Map<String, Object> getFilter() {
      return this.filter;
   }

   @Generated
   public String getRemark() {
      return this.remark;
   }

   @Generated
   public String getTitle() {
      return this.title;
   }

   @Generated
   public void setMode(final String mode) {
      this.mode = mode;
   }

   @Generated
   public void setIds(final List<Long> ids) {
      this.ids = ids;
   }

   @Generated
   public void setFilter(final Map<String, Object> filter) {
      this.filter = filter;
   }

   @Generated
   public void setRemark(final String remark) {
      this.remark = remark;
   }

   @Generated
   public void setTitle(final String title) {
      this.title = title;
   }
}
