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
   name = "remediation_report_item"
)
public class RemediationReportItem {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "report_id",
      nullable = false
   )
   private Long reportId;
   @Column(
      name = "vuln_id",
      nullable = false
   )
   private Long vulnId;
   @Column(
      name = "item_status",
      nullable = false,
      length = 32
   )
   private String itemStatus;
   @Column(
      name = "skip_reason",
      length = 512
   )
   private String skipReason;
   @Column(
      name = "work_order_id"
   )
   private Long workOrderId;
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
   public Long getReportId() {
      return this.reportId;
   }

   @Generated
   public Long getVulnId() {
      return this.vulnId;
   }

   @Generated
   public String getItemStatus() {
      return this.itemStatus;
   }

   @Generated
   public String getSkipReason() {
      return this.skipReason;
   }

   @Generated
   public Long getWorkOrderId() {
      return this.workOrderId;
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
   public void setReportId(final Long reportId) {
      this.reportId = reportId;
   }

   @Generated
   public void setVulnId(final Long vulnId) {
      this.vulnId = vulnId;
   }

   @Generated
   public void setItemStatus(final String itemStatus) {
      this.itemStatus = itemStatus;
   }

   @Generated
   public void setSkipReason(final String skipReason) {
      this.skipReason = skipReason;
   }

   @Generated
   public void setWorkOrderId(final Long workOrderId) {
      this.workOrderId = workOrderId;
   }

   @Generated
   public void setCreatedAt(final OffsetDateTime createdAt) {
      this.createdAt = createdAt;
   }
}
