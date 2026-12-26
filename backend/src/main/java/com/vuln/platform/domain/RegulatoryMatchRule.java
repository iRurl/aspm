package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.List;
import lombok.Generated;
import org.hibernate.annotations.JdbcTypeCode;

@Entity
@Table(
   name = "regulatory_match_rule"
)
public class RegulatoryMatchRule {
   @Id
   private Long id;
   @Column(
      nullable = false
   )
   private boolean enabled;
   @JdbcTypeCode(3001)
   @Column(
      name = "match_fields",
      nullable = false,
      columnDefinition = "jsonb"
   )
   private List<String> matchFields;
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
   public boolean isEnabled() {
      return this.enabled;
   }

   @Generated
   public List<String> getMatchFields() {
      return this.matchFields;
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
   public void setEnabled(final boolean enabled) {
      this.enabled = enabled;
   }

   @Generated
   public void setMatchFields(final List<String> matchFields) {
      this.matchFields = matchFields;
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
