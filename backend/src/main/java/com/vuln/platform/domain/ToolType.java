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
   name = "tool_type"
)
public class ToolType {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      nullable = false,
      unique = true,
      length = 64
   )
   private String code;
   @Column(
      nullable = false
   )
   private String name;
   @Column(
      name = "adapter_code",
      nullable = false,
      length = 64
   )
   private String adapterCode;
   @Column(
      name = "source_type_id"
   )
   private Long sourceTypeId;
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
   public String getCode() {
      return this.code;
   }

   @Generated
   public String getName() {
      return this.name;
   }

   @Generated
   public String getAdapterCode() {
      return this.adapterCode;
   }

   @Generated
   public Long getSourceTypeId() {
      return this.sourceTypeId;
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
   public void setCode(final String code) {
      this.code = code;
   }

   @Generated
   public void setName(final String name) {
      this.name = name;
   }

   @Generated
   public void setAdapterCode(final String adapterCode) {
      this.adapterCode = adapterCode;
   }

   @Generated
   public void setSourceTypeId(final Long sourceTypeId) {
      this.sourceTypeId = sourceTypeId;
   }

   @Generated
   public void setCreatedAt(final OffsetDateTime createdAt) {
      this.createdAt = createdAt;
   }
}
