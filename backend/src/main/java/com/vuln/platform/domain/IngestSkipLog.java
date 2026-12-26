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
   name = "ingest_skip_log"
)
public class IngestSkipLog {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "sync_job_id",
      nullable = false
   )
   private Long syncJobId;
   @Column(
      name = "rule_id"
   )
   private Long ruleId;
   @Column(
      name = "rule_name",
      length = 128
   )
   private String ruleName;
   @JdbcTypeCode(3001)
   @Column(
      name = "match_snapshot",
      columnDefinition = "jsonb"
   )
   private Map<String, Object> matchSnapshot;
   @Column(
      name = "existing_vuln_id"
   )
   private Long existingVulnId;
   @Column(
      nullable = false,
      length = 128
   )
   private String reason;
   @Column(
      name = "raw_finding_id",
      length = 128
   )
   private String rawFindingId;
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
   public Long getSyncJobId() {
      return this.syncJobId;
   }

   @Generated
   public Long getRuleId() {
      return this.ruleId;
   }

   @Generated
   public String getRuleName() {
      return this.ruleName;
   }

   @Generated
   public Map<String, Object> getMatchSnapshot() {
      return this.matchSnapshot;
   }

   @Generated
   public Long getExistingVulnId() {
      return this.existingVulnId;
   }

   @Generated
   public String getReason() {
      return this.reason;
   }

   @Generated
   public String getRawFindingId() {
      return this.rawFindingId;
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
   public void setSyncJobId(final Long syncJobId) {
      this.syncJobId = syncJobId;
   }

   @Generated
   public void setRuleId(final Long ruleId) {
      this.ruleId = ruleId;
   }

   @Generated
   public void setRuleName(final String ruleName) {
      this.ruleName = ruleName;
   }

   @Generated
   public void setMatchSnapshot(final Map<String, Object> matchSnapshot) {
      this.matchSnapshot = matchSnapshot;
   }

   @Generated
   public void setExistingVulnId(final Long existingVulnId) {
      this.existingVulnId = existingVulnId;
   }

   @Generated
   public void setReason(final String reason) {
      this.reason = reason;
   }

   @Generated
   public void setRawFindingId(final String rawFindingId) {
      this.rawFindingId = rawFindingId;
   }

   @Generated
   public void setCreatedAt(final OffsetDateTime createdAt) {
      this.createdAt = createdAt;
   }
}
