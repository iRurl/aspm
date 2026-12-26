package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Generated;

@Entity
@Table(
   name = "vuln_campaign_item",
   uniqueConstraints = {@UniqueConstraint(
      columnNames = {"campaign_id", "vulnerability_id"}
   )}
)
public class VulnCampaignItem {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "campaign_id",
      nullable = false
   )
   private Long campaignId;
   @Column(
      name = "vulnerability_id",
      nullable = false
   )
   private Long vulnerabilityId;
   @Column(
      name = "work_order_id"
   )
   private Long workOrderId;
   @Column(
      name = "created_work_order",
      nullable = false
   )
   private boolean createdWorkOrder;

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public Long getCampaignId() {
      return this.campaignId;
   }

   @Generated
   public Long getVulnerabilityId() {
      return this.vulnerabilityId;
   }

   @Generated
   public Long getWorkOrderId() {
      return this.workOrderId;
   }

   @Generated
   public boolean isCreatedWorkOrder() {
      return this.createdWorkOrder;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setCampaignId(final Long campaignId) {
      this.campaignId = campaignId;
   }

   @Generated
   public void setVulnerabilityId(final Long vulnerabilityId) {
      this.vulnerabilityId = vulnerabilityId;
   }

   @Generated
   public void setWorkOrderId(final Long workOrderId) {
      this.workOrderId = workOrderId;
   }

   @Generated
   public void setCreatedWorkOrder(final boolean createdWorkOrder) {
      this.createdWorkOrder = createdWorkOrder;
   }
}
