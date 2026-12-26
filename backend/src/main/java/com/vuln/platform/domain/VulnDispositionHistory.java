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
   name = "vuln_disposition_history"
)
public class VulnDispositionHistory {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "vuln_id",
      nullable = false
   )
   private Long vulnId;
   @Column(
      name = "from_status",
      length = 32
   )
   private String fromStatus;
   @Column(
      name = "to_status",
      nullable = false,
      length = 32
   )
   private String toStatus;
   @Column(
      name = "action_code",
      nullable = false,
      length = 64
   )
   private String actionCode;
   @Column(
      name = "action_title",
      nullable = false,
      length = 128
   )
   private String actionTitle;
   @Column(
      columnDefinition = "TEXT"
   )
   private String remark;
   @Column(
      name = "false_positive_mark",
      nullable = false
   )
   private boolean falsePositiveMark;
   @Column(
      name = "risk_accepted_mark",
      nullable = false
   )
   private boolean riskAcceptedMark;
   @Column(
      name = "workflow_id"
   )
   private Long workflowId;
   @Column(
      name = "workflow_version_id"
   )
   private Long workflowVersionId;
   @Column(
      name = "workflow_stage_code",
      length = 64
   )
   private String workflowStageCode;
   @Column(
      name = "operator_id"
   )
   private Long operatorId;
   @Column(
      name = "operator_username",
      length = 64
   )
   private String operatorUsername;
   @Column(
      name = "created_at",
      nullable = false
   )
   private OffsetDateTime createdAt;

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public Long getVulnId() {
      return this.vulnId;
   }

   @Generated
   public String getFromStatus() {
      return this.fromStatus;
   }

   @Generated
   public String getToStatus() {
      return this.toStatus;
   }

   @Generated
   public String getActionCode() {
      return this.actionCode;
   }

   @Generated
   public String getActionTitle() {
      return this.actionTitle;
   }

   @Generated
   public String getRemark() {
      return this.remark;
   }

   @Generated
   public boolean isFalsePositiveMark() {
      return this.falsePositiveMark;
   }

   @Generated
   public boolean isRiskAcceptedMark() {
      return this.riskAcceptedMark;
   }

   @Generated
   public Long getWorkflowId() {
      return this.workflowId;
   }

   @Generated
   public Long getWorkflowVersionId() {
      return this.workflowVersionId;
   }

   @Generated
   public String getWorkflowStageCode() {
      return this.workflowStageCode;
   }

   @Generated
   public Long getOperatorId() {
      return this.operatorId;
   }

   @Generated
   public String getOperatorUsername() {
      return this.operatorUsername;
   }

   @Generated
   public OffsetDateTime getCreatedAt() {
      return this.createdAt;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setVulnId(final Long vulnId) {
      this.vulnId = vulnId;
   }

   @Generated
   public void setFromStatus(final String fromStatus) {
      this.fromStatus = fromStatus;
   }

   @Generated
   public void setToStatus(final String toStatus) {
      this.toStatus = toStatus;
   }

   @Generated
   public void setActionCode(final String actionCode) {
      this.actionCode = actionCode;
   }

   @Generated
   public void setActionTitle(final String actionTitle) {
      this.actionTitle = actionTitle;
   }

   @Generated
   public void setRemark(final String remark) {
      this.remark = remark;
   }

   @Generated
   public void setFalsePositiveMark(final boolean falsePositiveMark) {
      this.falsePositiveMark = falsePositiveMark;
   }

   @Generated
   public void setRiskAcceptedMark(final boolean riskAcceptedMark) {
      this.riskAcceptedMark = riskAcceptedMark;
   }

   @Generated
   public void setWorkflowId(final Long workflowId) {
      this.workflowId = workflowId;
   }

   @Generated
   public void setWorkflowVersionId(final Long workflowVersionId) {
      this.workflowVersionId = workflowVersionId;
   }

   @Generated
   public void setWorkflowStageCode(final String workflowStageCode) {
      this.workflowStageCode = workflowStageCode;
   }

   @Generated
   public void setOperatorId(final Long operatorId) {
      this.operatorId = operatorId;
   }

   @Generated
   public void setOperatorUsername(final String operatorUsername) {
      this.operatorUsername = operatorUsername;
   }

   @Generated
   public void setCreatedAt(final OffsetDateTime createdAt) {
      this.createdAt = createdAt;
   }
}
