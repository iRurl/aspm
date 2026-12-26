package com.vuln.platform.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import java.util.Map;
import lombok.Generated;

public class OpenBatchIngestRequest {
   private Map<String, Object> pipeline;
   private String sourceType;
   @NotBlank
   private String toolInstanceCode;
   private String taskName;
   private Long defaultProjectAssetId;
   private Long defaultAppSystemId;
   private Long defaultAppSubsystemId;
   @NotEmpty
   @Valid
   private List<NormalizedFindingDto> items;

   @Generated
   public Map<String, Object> getPipeline() {
      return this.pipeline;
   }

   @Generated
   public String getSourceType() {
      return this.sourceType;
   }

   @Generated
   public String getToolInstanceCode() {
      return this.toolInstanceCode;
   }

   @Generated
   public String getTaskName() {
      return this.taskName;
   }

   @Generated
   public Long getDefaultProjectAssetId() {
      return this.defaultProjectAssetId;
   }

   @Generated
   public Long getDefaultAppSystemId() {
      return this.defaultAppSystemId;
   }

   @Generated
   public Long getDefaultAppSubsystemId() {
      return this.defaultAppSubsystemId;
   }

   @Generated
   public List<NormalizedFindingDto> getItems() {
      return this.items;
   }

   @Generated
   public void setPipeline(final Map<String, Object> pipeline) {
      this.pipeline = pipeline;
   }

   @Generated
   public void setSourceType(final String sourceType) {
      this.sourceType = sourceType;
   }

   @Generated
   public void setToolInstanceCode(final String toolInstanceCode) {
      this.toolInstanceCode = toolInstanceCode;
   }

   @Generated
   public void setTaskName(final String taskName) {
      this.taskName = taskName;
   }

   @Generated
   public void setDefaultProjectAssetId(final Long defaultProjectAssetId) {
      this.defaultProjectAssetId = defaultProjectAssetId;
   }

   @Generated
   public void setDefaultAppSystemId(final Long defaultAppSystemId) {
      this.defaultAppSystemId = defaultAppSystemId;
   }

   @Generated
   public void setDefaultAppSubsystemId(final Long defaultAppSubsystemId) {
      this.defaultAppSubsystemId = defaultAppSubsystemId;
   }

   @Generated
   public void setItems(final List<NormalizedFindingDto> items) {
      this.items = items;
   }
}
