package com.vuln.platform.web.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Generated;

public class VulnDispositionRequest {
   @NotBlank
   private String dispositionStatus;
   private String remark;
   private Boolean markFalsePositive;
   private Boolean markRiskAccepted;
   private Boolean forceClose;

   @Generated
   public String getDispositionStatus() {
      return this.dispositionStatus;
   }

   @Generated
   public String getRemark() {
      return this.remark;
   }

   @Generated
   public Boolean getMarkFalsePositive() {
      return this.markFalsePositive;
   }

   @Generated
   public Boolean getMarkRiskAccepted() {
      return this.markRiskAccepted;
   }

   @Generated
   public Boolean getForceClose() {
      return this.forceClose;
   }

   @Generated
   public void setDispositionStatus(final String dispositionStatus) {
      this.dispositionStatus = dispositionStatus;
   }

   @Generated
   public void setRemark(final String remark) {
      this.remark = remark;
   }

   @Generated
   public void setMarkFalsePositive(final Boolean markFalsePositive) {
      this.markFalsePositive = markFalsePositive;
   }

   @Generated
   public void setMarkRiskAccepted(final Boolean markRiskAccepted) {
      this.markRiskAccepted = markRiskAccepted;
   }

   @Generated
   public void setForceClose(final Boolean forceClose) {
      this.forceClose = forceClose;
   }
}
