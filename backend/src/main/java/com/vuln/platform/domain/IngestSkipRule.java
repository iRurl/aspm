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
   name = "ingest_skip_rule"
)
public class IngestSkipRule {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      nullable = false,
      length = 128
   )
   private String name;
   @Column(
      nullable = false
   )
   private boolean enabled;
   @Column(
      nullable = false
   )
   private int priority;
   @JdbcTypeCode(3001)
   @Column(
      name = "match_fields",
      nullable = false,
      columnDefinition = "jsonb"
   )
   private List<String> matchFields;
   @Column(
      name = "match_mode",
      nullable = false,
      length = 8
   )
   private String matchMode;
   @Enumerated(EnumType.STRING)
   @Column(
      name = "scope_type",
      nullable = false,
      length = 32
   )
   private ScopeType scopeType;
   @Column(
      name = "empty_field_policy",
      nullable = false,
      length = 32
   )
   private String emptyFieldPolicy;
   @Column(
      name = "on_match",
      nullable = false,
      length = 32
   )
   private String onMatch;
   @JdbcTypeCode(3001)
   @Column(
      name = "apply_to",
      columnDefinition = "jsonb"
   )
   private Map<String, Object> applyTo;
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
   public int getPriority() {
      return this.priority;
   }

   @Generated
   public List<String> getMatchFields() {
      return this.matchFields;
   }

   @Generated
   public String getMatchMode() {
      return this.matchMode;
   }

   @Generated
   public ScopeType getScopeType() {
      return this.scopeType;
   }

   @Generated
   public String getEmptyFieldPolicy() {
      return this.emptyFieldPolicy;
   }

   @Generated
   public String getOnMatch() {
      return this.onMatch;
   }

   @Generated
   public Map<String, Object> getApplyTo() {
      return this.applyTo;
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
   public void setPriority(final int priority) {
      this.priority = priority;
   }

   @Generated
   public void setMatchFields(final List<String> matchFields) {
      this.matchFields = matchFields;
   }

   @Generated
   public void setMatchMode(final String matchMode) {
      this.matchMode = matchMode;
   }

   @Generated
   public void setScopeType(final ScopeType scopeType) {
      this.scopeType = scopeType;
   }

   @Generated
   public void setEmptyFieldPolicy(final String emptyFieldPolicy) {
      this.emptyFieldPolicy = emptyFieldPolicy;
   }

   @Generated
   public void setOnMatch(final String onMatch) {
      this.onMatch = onMatch;
   }

   @Generated
   public void setApplyTo(final Map<String, Object> applyTo) {
      this.applyTo = applyTo;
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
