package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.Map;
import lombok.Generated;
import org.hibernate.annotations.JdbcTypeCode;

@Entity
@Table(
   name = "remediation_report"
)
public class RemediationReport {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "report_no",
      nullable = false,
      unique = true,
      length = 64
   )
   private String reportNo;
   @Column(
      nullable = false,
      length = 512
   )
   private String title;
   @Column(
      name = "app_system_id"
   )
   private Long appSystemId;
   @Column(
      name = "app_subsystem_id",
      nullable = false
   )
   private Long appSubsystemId;
   @Column(
      nullable = false,
      length = 32
   )
   private String status;
   @Column(
      name = "launch_mode",
      nullable = false,
      length = 32
   )
   private String launchMode;
   @JdbcTypeCode(3001)
   @Column(
      name = "filter_snapshot",
      columnDefinition = "jsonb"
   )
   private Map<String, Object> filterSnapshot;
   @Column(
      name = "workflow_id"
   )
   private Long workflowId;
   @Column(
      name = "workflow_version_id"
   )
   private Long workflowVersionId;
   @Column(
      name = "total_count",
      nullable = false
   )
   private int totalCount;
   @Column(
      name = "success_count",
      nullable = false
   )
   private int successCount;
   @Column(
      name = "skipped_count",
      nullable = false
   )
   private int skippedCount;
   @Column(
      columnDefinition = "TEXT"
   )
   private String remark;
   @Column(
      name = "assignee_id"
   )
   private Long assigneeId;
   @Column(
      name = "work_order_id"
   )
   private Long workOrderId;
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

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public String getReportNo() {
      return this.reportNo;
   }

   @Generated
   public String getTitle() {
      return this.title;
   }

   @Generated
   public Long getAppSystemId() {
      return this.appSystemId;
   }

   @Generated
   public Long getAppSubsystemId() {
      return this.appSubsystemId;
   }

   @Generated
   public String getStatus() {
      return this.status;
   }

   @Generated
   public String getLaunchMode() {
      return this.launchMode;
   }

   @Generated
   public Map<String, Object> getFilterSnapshot() {
      return this.filterSnapshot;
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
   public int getTotalCount() {
      return this.totalCount;
   }

   @Generated
   public int getSuccessCount() {
      return this.successCount;
   }

   @Generated
   public int getSkippedCount() {
      return this.skippedCount;
   }

   @Generated
   public String getRemark() {
      return this.remark;
   }

   @Generated
   public Long getAssigneeId() {
      return this.assigneeId;
   }

   @Generated
   public Long getWorkOrderId() {
      return this.workOrderId;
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
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setReportNo(final String reportNo) {
      this.reportNo = reportNo;
   }

   @Generated
   public void setTitle(final String title) {
      this.title = title;
   }

   @Generated
   public void setAppSystemId(final Long appSystemId) {
      this.appSystemId = appSystemId;
   }

   @Generated
   public void setAppSubsystemId(final Long appSubsystemId) {
      this.appSubsystemId = appSubsystemId;
   }

   @Generated
   public void setStatus(final String status) {
      this.status = status;
   }

   @Generated
   public void setLaunchMode(final String launchMode) {
      this.launchMode = launchMode;
   }

   @Generated
   public void setFilterSnapshot(final Map<String, Object> filterSnapshot) {
      this.filterSnapshot = filterSnapshot;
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
   public void setTotalCount(final int totalCount) {
      this.totalCount = totalCount;
   }

   @Generated
   public void setSuccessCount(final int successCount) {
      this.successCount = successCount;
   }

   @Generated
   public void setSkippedCount(final int skippedCount) {
      this.skippedCount = skippedCount;
   }

   @Generated
   public void setRemark(final String remark) {
      this.remark = remark;
   }

   @Generated
   public void setAssigneeId(final Long assigneeId) {
      this.assigneeId = assigneeId;
   }

   @Generated
   public void setWorkOrderId(final Long workOrderId) {
      this.workOrderId = workOrderId;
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
}
