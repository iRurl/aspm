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
   name = "vuln_baseline_item"
)
public class VulnBaselineItem {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "baseline_id",
      nullable = false
   )
   private Long baselineId;
   @Column(
      name = "vulnerability_id",
      nullable = false
   )
   private Long vulnerabilityId;
   @Column(
      name = "plan_fix_at"
   )
   private LocalDate planFixAt;
   @Column(
      name = "plan_note",
      columnDefinition = "TEXT"
   )
   private String planNote;
   @Column(
      name = "item_status",
      nullable = false,
      length = 32
   )
   private String itemStatus = "ACTIVE";
   @Column(
      name = "joined_at",
      nullable = false
   )
   private OffsetDateTime joinedAt;
   @Column(
      name = "removed_at"
   )
   private OffsetDateTime removedAt;
   @Column(
      name = "updated_by"
   )
   private Long updatedBy;

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public Long getBaselineId() {
      return this.baselineId;
   }

   @Generated
   public Long getVulnerabilityId() {
      return this.vulnerabilityId;
   }

   @Generated
   public LocalDate getPlanFixAt() {
      return this.planFixAt;
   }

   @Generated
   public String getPlanNote() {
      return this.planNote;
   }

   @Generated
   public String getItemStatus() {
      return this.itemStatus;
   }

   @Generated
   public OffsetDateTime getJoinedAt() {
      return this.joinedAt;
   }

   @Generated
   public OffsetDateTime getRemovedAt() {
      return this.removedAt;
   }

   @Generated
   public Long getUpdatedBy() {
      return this.updatedBy;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setBaselineId(final Long baselineId) {
      this.baselineId = baselineId;
   }

   @Generated
   public void setVulnerabilityId(final Long vulnerabilityId) {
      this.vulnerabilityId = vulnerabilityId;
   }

   @Generated
   public void setPlanFixAt(final LocalDate planFixAt) {
      this.planFixAt = planFixAt;
   }

   @Generated
   public void setPlanNote(final String planNote) {
      this.planNote = planNote;
   }

   @Generated
   public void setItemStatus(final String itemStatus) {
      this.itemStatus = itemStatus;
   }

   @Generated
   public void setJoinedAt(final OffsetDateTime joinedAt) {
      this.joinedAt = joinedAt;
   }

   @Generated
   public void setRemovedAt(final OffsetDateTime removedAt) {
      this.removedAt = removedAt;
   }

   @Generated
   public void setUpdatedBy(final Long updatedBy) {
      this.updatedBy = updatedBy;
   }
}
