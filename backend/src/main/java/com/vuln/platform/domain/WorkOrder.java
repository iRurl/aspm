package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import lombok.Generated;

@Entity
@Table(
   name = "work_order"
)
public class WorkOrder {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "ticket_no",
      nullable = false,
      unique = true,
      length = 64
   )
   private String ticketNo;
   @Column(
      nullable = false,
      length = 512
   )
   private String title;
   @Column(
      name = "vulnerability_id",
      nullable = false
   )
   private Long vulnerabilityId;
   @Column(
      name = "remediation_report_id"
   )
   private Long remediationReportId;
   @Column(
      name = "workflow_id"
   )
   private Long workflowId;
   @Column(
      name = "workflow_version_id"
   )
   private Long workflowVersionId;
   @Column(
      name = "current_stage_code",
      nullable = false,
      length = 64
   )
   private String currentStageCode;
   @Column(
      name = "disposition_status",
      nullable = false,
      length = 32
   )
   private String dispositionStatus;
   @Column(
      name = "assignee_id"
   )
   private Long assigneeId;
   @Column(
      nullable = false,
      length = 32
   )
   private String status;
   @Column(
      name = "launch_type",
      nullable = false,
      length = 32
   )
   private String launchType;
   @Column(
      name = "pending_approval_id"
   )
   private Long pendingApprovalId;
   @Column(
      name = "created_by"
   )
   private Long createdBy;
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
   @Column(
      name = "closed_at"
   )
   private OffsetDateTime closedAt;
   @Column(
      name = "checklist_file_name",
      length = 255
   )
   private String checklistFileName;
   @Column(
      name = "checklist_generated_at"
   )
   private OffsetDateTime checklistGeneratedAt;
   @Column(
      name = "split_from_work_order_id"
   )
   private Long splitFromWorkOrderId;
   @Column(
      nullable = false
   )
   private boolean suspended = false;
   @Column(
      name = "suspend_remark",
      length = 1000
   )
   private String suspendRemark;
   @Column(
      name = "suspended_at"
   )
   private OffsetDateTime suspendedAt;
   @Column(
      name = "suspended_by"
   )
   private Long suspendedBy;
   @Column(
      name = "resume_plan",
      length = 16
   )
   private String resumePlan;
   @Column(
      name = "resume_due_on"
   )
   private LocalDate resumeDueOn;
   @Column(
      name = "suspend_extended_days",
      nullable = false
   )
   private int suspendExtendedDays;

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public String getTicketNo() {
      return this.ticketNo;
   }

   @Generated
   public String getTitle() {
      return this.title;
   }

   @Generated
   public Long getVulnerabilityId() {
      return this.vulnerabilityId;
   }

   @Generated
   public Long getRemediationReportId() {
      return this.remediationReportId;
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
   public String getCurrentStageCode() {
      return this.currentStageCode;
   }

   @Generated
   public String getDispositionStatus() {
      return this.dispositionStatus;
   }

   @Generated
   public Long getAssigneeId() {
      return this.assigneeId;
   }

   @Generated
   public String getStatus() {
      return this.status;
   }

   @Generated
   public String getLaunchType() {
      return this.launchType;
   }

   @Generated
   public Long getPendingApprovalId() {
      return this.pendingApprovalId;
   }

   @Generated
   public Long getCreatedBy() {
      return this.createdBy;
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
   public OffsetDateTime getClosedAt() {
      return this.closedAt;
   }

   @Generated
   public String getChecklistFileName() {
      return this.checklistFileName;
   }

   @Generated
   public OffsetDateTime getChecklistGeneratedAt() {
      return this.checklistGeneratedAt;
   }

   @Generated
   public Long getSplitFromWorkOrderId() {
      return this.splitFromWorkOrderId;
   }

   @Generated
   public boolean isSuspended() {
      return this.suspended;
   }

   @Generated
   public String getSuspendRemark() {
      return this.suspendRemark;
   }

   @Generated
   public OffsetDateTime getSuspendedAt() {
      return this.suspendedAt;
   }

   @Generated
   public Long getSuspendedBy() {
      return this.suspendedBy;
   }

   @Generated
   public String getResumePlan() {
      return this.resumePlan;
   }

   @Generated
   public LocalDate getResumeDueOn() {
      return this.resumeDueOn;
   }

   @Generated
   public int getSuspendExtendedDays() {
      return this.suspendExtendedDays;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setTicketNo(final String ticketNo) {
      this.ticketNo = ticketNo;
   }

   @Generated
   public void setTitle(final String title) {
      this.title = title;
   }

   @Generated
   public void setVulnerabilityId(final Long vulnerabilityId) {
      this.vulnerabilityId = vulnerabilityId;
   }

   @Generated
   public void setRemediationReportId(final Long remediationReportId) {
      this.remediationReportId = remediationReportId;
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
   public void setCurrentStageCode(final String currentStageCode) {
      this.currentStageCode = currentStageCode;
   }

   @Generated
   public void setDispositionStatus(final String dispositionStatus) {
      this.dispositionStatus = dispositionStatus;
   }

   @Generated
   public void setAssigneeId(final Long assigneeId) {
      this.assigneeId = assigneeId;
   }

   @Generated
   public void setStatus(final String status) {
      this.status = status;
   }

   @Generated
   public void setLaunchType(final String launchType) {
      this.launchType = launchType;
   }

   @Generated
   public void setPendingApprovalId(final Long pendingApprovalId) {
      this.pendingApprovalId = pendingApprovalId;
   }

   @Generated
   public void setCreatedBy(final Long createdBy) {
      this.createdBy = createdBy;
   }

   @Generated
   public void setCreatedAt(final OffsetDateTime createdAt) {
      this.createdAt = createdAt;
   }

   @Generated
   public void setUpdatedAt(final OffsetDateTime updatedAt) {
      this.updatedAt = updatedAt;
   }

   @Generated
   public void setClosedAt(final OffsetDateTime closedAt) {
      this.closedAt = closedAt;
   }

   @Generated
   public void setChecklistFileName(final String checklistFileName) {
      this.checklistFileName = checklistFileName;
   }

   @Generated
   public void setChecklistGeneratedAt(final OffsetDateTime checklistGeneratedAt) {
      this.checklistGeneratedAt = checklistGeneratedAt;
   }

   @Generated
   public void setSplitFromWorkOrderId(final Long splitFromWorkOrderId) {
      this.splitFromWorkOrderId = splitFromWorkOrderId;
   }

   @Generated
   public void setSuspended(final boolean suspended) {
      this.suspended = suspended;
   }

   @Generated
   public void setSuspendRemark(final String suspendRemark) {
      this.suspendRemark = suspendRemark;
   }

   @Generated
   public void setSuspendedAt(final OffsetDateTime suspendedAt) {
      this.suspendedAt = suspendedAt;
   }

   @Generated
   public void setSuspendedBy(final Long suspendedBy) {
      this.suspendedBy = suspendedBy;
   }

   @Generated
   public void setResumePlan(final String resumePlan) {
      this.resumePlan = resumePlan;
   }

   @Generated
   public void setResumeDueOn(final LocalDate resumeDueOn) {
      this.resumeDueOn = resumeDueOn;
   }

   @Generated
   public void setSuspendExtendedDays(final int suspendExtendedDays) {
      this.suspendExtendedDays = suspendExtendedDays;
   }
}
