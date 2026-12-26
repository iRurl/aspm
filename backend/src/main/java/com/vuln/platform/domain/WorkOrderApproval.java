package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.Generated;
import org.hibernate.annotations.JdbcTypeCode;

@Entity
@Table(
   name = "work_order_approval"
)
public class WorkOrderApproval {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "work_order_id",
      nullable = false
   )
   private Long workOrderId;
   @Column(
      name = "from_stage",
      nullable = false,
      length = 64
   )
   private String fromStage;
   @Column(
      name = "to_stage",
      nullable = false,
      length = 64
   )
   private String toStage;
   @Column(
      name = "transition_type",
      nullable = false,
      length = 32
   )
   private String transitionType;
   @Column(
      nullable = false,
      length = 32
   )
   private String status;
   @Column(
      name = "approval_mode",
      nullable = false,
      length = 16
   )
   private String approvalMode;
   @Column(
      columnDefinition = "TEXT"
   )
   private String remark;
   @JdbcTypeCode(3001)
   @Column(
      name = "approver_user_ids",
      columnDefinition = "jsonb",
      nullable = false
   )
   private List<Long> approverUserIds;
   @JdbcTypeCode(3001)
   @Column(
      name = "approved_user_ids",
      columnDefinition = "jsonb",
      nullable = false
   )
   private List<Long> approvedUserIds;
   @JdbcTypeCode(3001)
   @Column(
      name = "countersign_user_ids",
      columnDefinition = "jsonb",
      nullable = false
   )
   private List<Long> countersignUserIds = new ArrayList<>();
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
      name = "decided_by"
   )
   private Long decidedBy;
   @Column(
      name = "decided_at"
   )
   private OffsetDateTime decidedAt;
   @Column(
      name = "decision_remark",
      columnDefinition = "TEXT"
   )
   private String decisionRemark;

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public Long getWorkOrderId() {
      return this.workOrderId;
   }

   @Generated
   public String getFromStage() {
      return this.fromStage;
   }

   @Generated
   public String getToStage() {
      return this.toStage;
   }

   @Generated
   public String getTransitionType() {
      return this.transitionType;
   }

   @Generated
   public String getStatus() {
      return this.status;
   }

   @Generated
   public String getApprovalMode() {
      return this.approvalMode;
   }

   @Generated
   public String getRemark() {
      return this.remark;
   }

   @Generated
   public List<Long> getApproverUserIds() {
      return this.approverUserIds;
   }

   @Generated
   public List<Long> getApprovedUserIds() {
      return this.approvedUserIds;
   }

   @Generated
   public List<Long> getCountersignUserIds() {
      return this.countersignUserIds;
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
   public Long getDecidedBy() {
      return this.decidedBy;
   }

   @Generated
   public OffsetDateTime getDecidedAt() {
      return this.decidedAt;
   }

   @Generated
   public String getDecisionRemark() {
      return this.decisionRemark;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setWorkOrderId(final Long workOrderId) {
      this.workOrderId = workOrderId;
   }

   @Generated
   public void setFromStage(final String fromStage) {
      this.fromStage = fromStage;
   }

   @Generated
   public void setToStage(final String toStage) {
      this.toStage = toStage;
   }

   @Generated
   public void setTransitionType(final String transitionType) {
      this.transitionType = transitionType;
   }

   @Generated
   public void setStatus(final String status) {
      this.status = status;
   }

   @Generated
   public void setApprovalMode(final String approvalMode) {
      this.approvalMode = approvalMode;
   }

   @Generated
   public void setRemark(final String remark) {
      this.remark = remark;
   }

   @Generated
   public void setApproverUserIds(final List<Long> approverUserIds) {
      this.approverUserIds = approverUserIds;
   }

   @Generated
   public void setApprovedUserIds(final List<Long> approvedUserIds) {
      this.approvedUserIds = approvedUserIds;
   }

   @Generated
   public void setCountersignUserIds(final List<Long> countersignUserIds) {
      this.countersignUserIds = countersignUserIds;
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
   public void setDecidedBy(final Long decidedBy) {
      this.decidedBy = decidedBy;
   }

   @Generated
   public void setDecidedAt(final OffsetDateTime decidedAt) {
      this.decidedAt = decidedAt;
   }

   @Generated
   public void setDecisionRemark(final String decisionRemark) {
      this.decisionRemark = decisionRemark;
   }
}
