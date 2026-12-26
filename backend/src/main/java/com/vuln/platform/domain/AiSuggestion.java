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
   name = "ai_suggestion"
)
public class AiSuggestion {
   public static final String FEATURE_INTERPRET = "INTERPRET";
   public static final String FEATURE_EXTRACT_NOTICE = "EXTRACT_NOTICE";
   public static final String STATUS_PENDING = "PENDING";
   public static final String STATUS_ACCEPTED = "ACCEPTED";
   public static final String STATUS_REJECTED = "REJECTED";
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      nullable = false,
      length = 32
   )
   private String feature;
   @Column(
      nullable = false,
      length = 16
   )
   private String status = "PENDING";
   @Column(
      name = "target_type",
      nullable = false,
      length = 32
   )
   private String targetType;
   @Column(
      name = "target_id"
   )
   private Long targetId;
   @Column(
      name = "source_name",
      length = 256
   )
   private String sourceName;
   @Column(
      length = 128
   )
   private String model;
   @Column(
      nullable = false
   )
   private boolean fallback;
   @JdbcTypeCode(3001)
   @Column(
      name = "result_json",
      nullable = false,
      columnDefinition = "jsonb"
   )
   private Map<String, Object> resultJson;
   @Column(
      name = "accepted_fields",
      columnDefinition = "TEXT"
   )
   private String acceptedFields;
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
      name = "resolved_at"
   )
   private OffsetDateTime resolvedAt;
   @Column(
      name = "resolved_by"
   )
   private Long resolvedBy;

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public String getFeature() {
      return this.feature;
   }

   @Generated
   public String getStatus() {
      return this.status;
   }

   @Generated
   public String getTargetType() {
      return this.targetType;
   }

   @Generated
   public Long getTargetId() {
      return this.targetId;
   }

   @Generated
   public String getSourceName() {
      return this.sourceName;
   }

   @Generated
   public String getModel() {
      return this.model;
   }

   @Generated
   public boolean isFallback() {
      return this.fallback;
   }

   @Generated
   public Map<String, Object> getResultJson() {
      return this.resultJson;
   }

   @Generated
   public String getAcceptedFields() {
      return this.acceptedFields;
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
   public OffsetDateTime getResolvedAt() {
      return this.resolvedAt;
   }

   @Generated
   public Long getResolvedBy() {
      return this.resolvedBy;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setFeature(final String feature) {
      this.feature = feature;
   }

   @Generated
   public void setStatus(final String status) {
      this.status = status;
   }

   @Generated
   public void setTargetType(final String targetType) {
      this.targetType = targetType;
   }

   @Generated
   public void setTargetId(final Long targetId) {
      this.targetId = targetId;
   }

   @Generated
   public void setSourceName(final String sourceName) {
      this.sourceName = sourceName;
   }

   @Generated
   public void setModel(final String model) {
      this.model = model;
   }

   @Generated
   public void setFallback(final boolean fallback) {
      this.fallback = fallback;
   }

   @Generated
   public void setResultJson(final Map<String, Object> resultJson) {
      this.resultJson = resultJson;
   }

   @Generated
   public void setAcceptedFields(final String acceptedFields) {
      this.acceptedFields = acceptedFields;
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
   public void setResolvedAt(final OffsetDateTime resolvedAt) {
      this.resolvedAt = resolvedAt;
   }

   @Generated
   public void setResolvedBy(final Long resolvedBy) {
      this.resolvedBy = resolvedBy;
   }
}
