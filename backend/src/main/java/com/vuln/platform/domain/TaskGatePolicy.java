package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.hibernate.annotations.JdbcTypeCode;

@Entity
@Table(
   name = "task_gate_policy"
)
public class TaskGatePolicy {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      nullable = false,
      length = 256
   )
   private String name;
   @Column(
      nullable = false
   )
   private boolean enabled = true;
   @Enumerated(EnumType.STRING)
   @Column(
      name = "scope_type",
      length = 32
   )
   private ScopeType scopeType;
   @Column(
      name = "scope_id"
   )
   private Long scopeId;
   @Column(
      name = "repo_url",
      length = 1024
   )
   private String repoUrl;
   @Column(
      name = "repo_branch",
      length = 256
   )
   private String repoBranch;
   @Column(
      name = "effective_from"
   )
   private OffsetDateTime effectiveFrom;
   @Column(
      name = "effective_to"
   )
   private OffsetDateTime effectiveTo;
   @Column(
      name = "count_scope",
      nullable = false,
      length = 32
   )
   private String countScope = "THIS_JOB";
   @Column(
      name = "honor_baseline",
      nullable = false
   )
   private boolean honorBaseline = true;
   @Column(
      name = "honor_whitelist",
      nullable = false
   )
   private boolean honorWhitelist = true;
   @Column(
      name = "fail_combine",
      nullable = false,
      length = 8
   )
   private String failCombine = "OR";
   @JdbcTypeCode(3001)
   @Column(
      name = "fail_rules",
      nullable = false,
      columnDefinition = "jsonb"
   )
   private List<Map<String, Object>> failRules;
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

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public String getName() {
      return this.name;
   }

   @Generated
   public boolean isEnabled() {
      return this.enabled;
   }

   @Generated
   public ScopeType getScopeType() {
      return this.scopeType;
   }

   @Generated
   public Long getScopeId() {
      return this.scopeId;
   }

   @Generated
   public String getRepoUrl() {
      return this.repoUrl;
   }

   @Generated
   public String getRepoBranch() {
      return this.repoBranch;
   }

   @Generated
   public OffsetDateTime getEffectiveFrom() {
      return this.effectiveFrom;
   }

   @Generated
   public OffsetDateTime getEffectiveTo() {
      return this.effectiveTo;
   }

   @Generated
   public String getCountScope() {
      return this.countScope;
   }

   @Generated
   public boolean isHonorBaseline() {
      return this.honorBaseline;
   }

   @Generated
   public boolean isHonorWhitelist() {
      return this.honorWhitelist;
   }

   @Generated
   public String getFailCombine() {
      return this.failCombine;
   }

   @Generated
   public List<Map<String, Object>> getFailRules() {
      return this.failRules;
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
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setName(final String name) {
      this.name = name;
   }

   @Generated
   public void setEnabled(final boolean enabled) {
      this.enabled = enabled;
   }

   @Generated
   public void setScopeType(final ScopeType scopeType) {
      this.scopeType = scopeType;
   }

   @Generated
   public void setScopeId(final Long scopeId) {
      this.scopeId = scopeId;
   }

   @Generated
   public void setRepoUrl(final String repoUrl) {
      this.repoUrl = repoUrl;
   }

   @Generated
   public void setRepoBranch(final String repoBranch) {
      this.repoBranch = repoBranch;
   }

   @Generated
   public void setEffectiveFrom(final OffsetDateTime effectiveFrom) {
      this.effectiveFrom = effectiveFrom;
   }

   @Generated
   public void setEffectiveTo(final OffsetDateTime effectiveTo) {
      this.effectiveTo = effectiveTo;
   }

   @Generated
   public void setCountScope(final String countScope) {
      this.countScope = countScope;
   }

   @Generated
   public void setHonorBaseline(final boolean honorBaseline) {
      this.honorBaseline = honorBaseline;
   }

   @Generated
   public void setHonorWhitelist(final boolean honorWhitelist) {
      this.honorWhitelist = honorWhitelist;
   }

   @Generated
   public void setFailCombine(final String failCombine) {
      this.failCombine = failCombine;
   }

   @Generated
   public void setFailRules(final List<Map<String, Object>> failRules) {
      this.failRules = failRules;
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
}
