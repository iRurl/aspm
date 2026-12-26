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
   name = "work_order_item"
)
public class WorkOrderItem {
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
      name = "vulnerability_id",
      nullable = false
   )
   private Long vulnerabilityId;
   @Column(
      nullable = false
   )
   private boolean active = true;
   @Column(
      nullable = false,
      length = 32
   )
   private String outcome = "FOLLOW";
   @Column(
      name = "split_to_work_order_id"
   )
   private Long splitToWorkOrderId;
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
   public Long getVulnerabilityId() {
      return this.vulnerabilityId;
   }

   @Generated
   public boolean isActive() {
      return this.active;
   }

   @Generated
   public String getOutcome() {
      return this.outcome;
   }

   @Generated
   public Long getSplitToWorkOrderId() {
      return this.splitToWorkOrderId;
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
   public void setVulnerabilityId(final Long vulnerabilityId) {
      this.vulnerabilityId = vulnerabilityId;
   }

   @Generated
   public void setActive(final boolean active) {
      this.active = active;
   }

   @Generated
   public void setOutcome(final String outcome) {
      this.outcome = outcome;
   }

   @Generated
   public void setSplitToWorkOrderId(final Long splitToWorkOrderId) {
      this.splitToWorkOrderId = splitToWorkOrderId;
   }

   @Generated
   public void setCreatedAt(final OffsetDateTime createdAt) {
      this.createdAt = createdAt;
   }
}
