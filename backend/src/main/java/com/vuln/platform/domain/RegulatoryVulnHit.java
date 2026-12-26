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
   name = "regulatory_vuln_hit"
)
public class RegulatoryVulnHit {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "regulatory_id",
      nullable = false
   )
   private Long regulatoryId;
   @Column(
      name = "vulnerability_id",
      nullable = false
   )
   private Long vulnerabilityId;
   @Column(
      name = "match_type",
      nullable = false,
      length = 32
   )
   private String matchType;
   @Column(
      name = "created_by"
   )
   private Long createdBy;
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
   public Long getRegulatoryId() {
      return this.regulatoryId;
   }

   @Generated
   public Long getVulnerabilityId() {
      return this.vulnerabilityId;
   }

   @Generated
   public String getMatchType() {
      return this.matchType;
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
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setRegulatoryId(final Long regulatoryId) {
      this.regulatoryId = regulatoryId;
   }

   @Generated
   public void setVulnerabilityId(final Long vulnerabilityId) {
      this.vulnerabilityId = vulnerabilityId;
   }

   @Generated
   public void setMatchType(final String matchType) {
      this.matchType = matchType;
   }

   @Generated
   public void setCreatedBy(final Long createdBy) {
      this.createdBy = createdBy;
   }

   @Generated
   public void setCreatedAt(final OffsetDateTime createdAt) {
      this.createdAt = createdAt;
   }
}
