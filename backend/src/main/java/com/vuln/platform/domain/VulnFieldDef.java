package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.List;
import lombok.Generated;
import org.hibernate.annotations.JdbcTypeCode;

@Entity
@Table(
   name = "vuln_field_def"
)
public class VulnFieldDef {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "field_key",
      nullable = false,
      length = 64,
      unique = true
   )
   private String fieldKey;
   @Column(
      nullable = false,
      length = 128
   )
   private String label;
   @Column(
      name = "field_type",
      nullable = false,
      length = 32
   )
   private String fieldType;
   @JdbcTypeCode(3001)
   @Column(
      columnDefinition = "jsonb"
   )
   private List<String> options;
   @JdbcTypeCode(3001)
   @Column(
      name = "applies_to",
      nullable = false,
      columnDefinition = "jsonb"
   )
   private List<String> appliesTo;
   @Column(
      nullable = false
   )
   private boolean required;
   @Column(
      name = "list_visible",
      nullable = false
   )
   private boolean listVisible;
   @Column(
      nullable = false
   )
   private boolean filterable;
   @Column(
      nullable = false
   )
   private boolean enabled = true;
   @Column(
      nullable = false
   )
   private boolean builtin;
   @Column(
      name = "sort_order",
      nullable = false
   )
   private int sortOrder = 100;
   @Column(
      columnDefinition = "TEXT"
   )
   private String description;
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
   public String getFieldKey() {
      return this.fieldKey;
   }

   @Generated
   public String getLabel() {
      return this.label;
   }

   @Generated
   public String getFieldType() {
      return this.fieldType;
   }

   @Generated
   public List<String> getOptions() {
      return this.options;
   }

   @Generated
   public List<String> getAppliesTo() {
      return this.appliesTo;
   }

   @Generated
   public boolean isRequired() {
      return this.required;
   }

   @Generated
   public boolean isListVisible() {
      return this.listVisible;
   }

   @Generated
   public boolean isFilterable() {
      return this.filterable;
   }

   @Generated
   public boolean isEnabled() {
      return this.enabled;
   }

   @Generated
   public boolean isBuiltin() {
      return this.builtin;
   }

   @Generated
   public int getSortOrder() {
      return this.sortOrder;
   }

   @Generated
   public String getDescription() {
      return this.description;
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
   public void setFieldKey(final String fieldKey) {
      this.fieldKey = fieldKey;
   }

   @Generated
   public void setLabel(final String label) {
      this.label = label;
   }

   @Generated
   public void setFieldType(final String fieldType) {
      this.fieldType = fieldType;
   }

   @Generated
   public void setOptions(final List<String> options) {
      this.options = options;
   }

   @Generated
   public void setAppliesTo(final List<String> appliesTo) {
      this.appliesTo = appliesTo;
   }

   @Generated
   public void setRequired(final boolean required) {
      this.required = required;
   }

   @Generated
   public void setListVisible(final boolean listVisible) {
      this.listVisible = listVisible;
   }

   @Generated
   public void setFilterable(final boolean filterable) {
      this.filterable = filterable;
   }

   @Generated
   public void setEnabled(final boolean enabled) {
      this.enabled = enabled;
   }

   @Generated
   public void setBuiltin(final boolean builtin) {
      this.builtin = builtin;
   }

   @Generated
   public void setSortOrder(final int sortOrder) {
      this.sortOrder = sortOrder;
   }

   @Generated
   public void setDescription(final String description) {
      this.description = description;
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
