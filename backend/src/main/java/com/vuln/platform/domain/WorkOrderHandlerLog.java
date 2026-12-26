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
   name = "work_order_handler_log"
)
public class WorkOrderHandlerLog {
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
      name = "event_type",
      nullable = false,
      length = 32
   )
   private String eventType;
   @Column(
      name = "actor_id"
   )
   private Long actorId;
   @Column(
      name = "from_assignee_id"
   )
   private Long fromAssigneeId;
   @Column(
      name = "to_assignee_id"
   )
   private Long toAssigneeId;
   @Column(
      name = "from_stage",
      length = 64
   )
   private String fromStage;
   @Column(
      name = "to_stage",
      length = 64
   )
   private String toStage;
   @Column(
      columnDefinition = "TEXT"
   )
   private String remark;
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
   public Long getWorkOrderId() {
      return this.workOrderId;
   }

   @Generated
   public String getEventType() {
      return this.eventType;
   }

   @Generated
   public Long getActorId() {
      return this.actorId;
   }

   @Generated
   public Long getFromAssigneeId() {
      return this.fromAssigneeId;
   }

   @Generated
   public Long getToAssigneeId() {
      return this.toAssigneeId;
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
   public String getRemark() {
      return this.remark;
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
   public void setWorkOrderId(final Long workOrderId) {
      this.workOrderId = workOrderId;
   }

   @Generated
   public void setEventType(final String eventType) {
      this.eventType = eventType;
   }

   @Generated
   public void setActorId(final Long actorId) {
      this.actorId = actorId;
   }

   @Generated
   public void setFromAssigneeId(final Long fromAssigneeId) {
      this.fromAssigneeId = fromAssigneeId;
   }

   @Generated
   public void setToAssigneeId(final Long toAssigneeId) {
      this.toAssigneeId = toAssigneeId;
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
   public void setRemark(final String remark) {
      this.remark = remark;
   }

   @Generated
   public void setCreatedAt(final OffsetDateTime createdAt) {
      this.createdAt = createdAt;
   }
}
