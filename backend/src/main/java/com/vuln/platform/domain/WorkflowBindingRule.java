package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.Generated;

@Entity
@Table(
   name = "workflow_binding_rule"
)
public class WorkflowBindingRule {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      nullable = false
   )
   private String name;
   @Column(
      name = "tool_type_code",
      length = 64
   )
   private String toolTypeCode;
   @Column(
      name = "org_unit_id"
   )
   private Long orgUnitId;
   @Column(
      name = "workflow_id",
      nullable = false
   )
   private Long workflowId;
   @Column(
      nullable = false
   )
   private Integer priority = 100;
   @Column(
      nullable = false
   )
   private Boolean enabled = true;
   @Column(
      name = "created_at",
      nullable = false
   )
   private OffsetDateTime createdAt;
   @Column(
      name = "updated_at",
      nullable = false
   )
   private OffsetDateTime updatedAt;

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public String getName() {
      return this.name;
   }

   @Generated
   public String getToolTypeCode() {
      return this.toolTypeCode;
   }

   @Generated
   public Long getOrgUnitId() {
      return this.orgUnitId;
   }

   @Generated
   public Long getWorkflowId() {
      return this.workflowId;
   }

   @Generated
   public Integer getPriority() {
      return this.priority;
   }

   @Generated
   public Boolean getEnabled() {
      return this.enabled;
   }

   @Generated
   public OffsetDateTime getCreatedAt() {
      return this.createdAt;
   }

   @Generated
   public OffsetDateTime getUpdatedAt() {
      return this.updatedAt;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setName(final String name) {
      this.name = name;
   }

   @Generated
   public void setToolTypeCode(final String toolTypeCode) {
      this.toolTypeCode = toolTypeCode;
   }

   @Generated
   public void setOrgUnitId(final Long orgUnitId) {
      this.orgUnitId = orgUnitId;
   }

   @Generated
   public void setWorkflowId(final Long workflowId) {
      this.workflowId = workflowId;
   }

   @Generated
   public void setPriority(final Integer priority) {
      this.priority = priority;
   }

   @Generated
   public void setEnabled(final Boolean enabled) {
      this.enabled = enabled;
   }

   @Generated
   public void setCreatedAt(final OffsetDateTime createdAt) {
      this.createdAt = createdAt;
   }

   @Generated
   public void setUpdatedAt(final OffsetDateTime updatedAt) {
      this.updatedAt = updatedAt;
   }
}
