package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Map;
import lombok.Generated;
import org.hibernate.annotations.JdbcTypeCode;

@Entity
@Table(
   name = "mapping_rule"
)
public class MappingRule {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "profile_id",
      nullable = false
   )
   private Long profileId;
   @Column(
      name = "source_path",
      nullable = false
   )
   private String sourcePath;
   @Column(
      name = "target_field",
      nullable = false
   )
   private String targetField;
   @Column(
      length = 64
   )
   private String transform;
   @JdbcTypeCode(3001)
   @Column(
      name = "transform_config"
   )
   private Map<String, Object> transformConfig;
   @Column(
      name = "required_flag",
      nullable = false
   )
   private Boolean requiredFlag = false;
   @Column(
      name = "sort_order",
      nullable = false
   )
   private Integer sortOrder = 100;

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public Long getProfileId() {
      return this.profileId;
   }

   @Generated
   public String getSourcePath() {
      return this.sourcePath;
   }

   @Generated
   public String getTargetField() {
      return this.targetField;
   }

   @Generated
   public String getTransform() {
      return this.transform;
   }

   @Generated
   public Map<String, Object> getTransformConfig() {
      return this.transformConfig;
   }

   @Generated
   public Boolean getRequiredFlag() {
      return this.requiredFlag;
   }

   @Generated
   public Integer getSortOrder() {
      return this.sortOrder;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setProfileId(final Long profileId) {
      this.profileId = profileId;
   }

   @Generated
   public void setSourcePath(final String sourcePath) {
      this.sourcePath = sourcePath;
   }

   @Generated
   public void setTargetField(final String targetField) {
      this.targetField = targetField;
   }

   @Generated
   public void setTransform(final String transform) {
      this.transform = transform;
   }

   @Generated
   public void setTransformConfig(final Map<String, Object> transformConfig) {
      this.transformConfig = transformConfig;
   }

   @Generated
   public void setRequiredFlag(final Boolean requiredFlag) {
      this.requiredFlag = requiredFlag;
   }

   @Generated
   public void setSortOrder(final Integer sortOrder) {
      this.sortOrder = sortOrder;
   }
}
