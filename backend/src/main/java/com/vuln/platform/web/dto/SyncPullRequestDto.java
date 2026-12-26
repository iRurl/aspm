package com.vuln.platform.web.dto;

import java.util.List;
import java.util.Map;
import lombok.Generated;

public class SyncPullRequestDto {
   private String toolInstanceCode;
   private String taskName;
   private Long defaultProjectAssetId;
   private Long defaultAppSystemId;
   private Long defaultAppSubsystemId;
   private Long defaultAppSystemVersionId;
   private Long defaultAppSubsystemVersionId;
   private Map<String, Object> taskConfig;
   private List<Map<String, Object>> payloads;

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
   public Long getDefaultAppSystemVersionId() {
      return this.defaultAppSystemVersionId;
   }

   @Generated
   public Long getDefaultAppSubsystemVersionId() {
      return this.defaultAppSubsystemVersionId;
   }

   @Generated
   public Map<String, Object> getTaskConfig() {
      return this.taskConfig;
   }

   @Generated
   public List<Map<String, Object>> getPayloads() {
      return this.payloads;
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
   public void setDefaultAppSystemVersionId(final Long defaultAppSystemVersionId) {
      this.defaultAppSystemVersionId = defaultAppSystemVersionId;
   }

   @Generated
   public void setDefaultAppSubsystemVersionId(final Long defaultAppSubsystemVersionId) {
      this.defaultAppSubsystemVersionId = defaultAppSubsystemVersionId;
   }

   @Generated
   public void setTaskConfig(final Map<String, Object> taskConfig) {
      this.taskConfig = taskConfig;
   }

   @Generated
   public void setPayloads(final List<Map<String, Object>> payloads) {
      this.payloads = payloads;
   }
}
