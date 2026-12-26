package com.vuln.platform.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import lombok.Generated;

public class VulnBatchDispositionRequest {
   @NotEmpty
   private List<Long> ids;
   @NotBlank
   private String dispositionStatus;

   @Generated
   public List<Long> getIds() {
      return this.ids;
   }

   @Generated
   public String getDispositionStatus() {
      return this.dispositionStatus;
   }

   @Generated
   public void setIds(final List<Long> ids) {
      this.ids = ids;
   }

   @Generated
   public void setDispositionStatus(final String dispositionStatus) {
      this.dispositionStatus = dispositionStatus;
   }
}
