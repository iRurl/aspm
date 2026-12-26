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
   name = "op_log"
)
public class OpLog {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      nullable = false,
      length = 32
   )
   private String category;
   @Column(
      nullable = false,
      length = 16
   )
   private String level;
   @Column(
      nullable = false,
      length = 64
   )
   private String action;
   @Column(
      nullable = false,
      length = 256
   )
   private String title;
   @Column(
      columnDefinition = "TEXT"
   )
   private String detail;
   @Column(
      nullable = false
   )
   private boolean success = true;
   @Column(
      name = "operator_id"
   )
   private Long operatorId;
   @Column(
      name = "operator_username",
      length = 64
   )
   private String operatorUsername;
   @Column(
      name = "client_ip",
      length = 64
   )
   private String clientIp;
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
   public String getCategory() {
      return this.category;
   }

   @Generated
   public String getLevel() {
      return this.level;
   }

   @Generated
   public String getAction() {
      return this.action;
   }

   @Generated
   public String getTitle() {
      return this.title;
   }

   @Generated
   public String getDetail() {
      return this.detail;
   }

   @Generated
   public boolean isSuccess() {
      return this.success;
   }

   @Generated
   public Long getOperatorId() {
      return this.operatorId;
   }

   @Generated
   public String getOperatorUsername() {
      return this.operatorUsername;
   }

   @Generated
   public String getClientIp() {
      return this.clientIp;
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
   public void setCategory(final String category) {
      this.category = category;
   }

   @Generated
   public void setLevel(final String level) {
      this.level = level;
   }

   @Generated
   public void setAction(final String action) {
      this.action = action;
   }

   @Generated
   public void setTitle(final String title) {
      this.title = title;
   }

   @Generated
   public void setDetail(final String detail) {
      this.detail = detail;
   }

   @Generated
   public void setSuccess(final boolean success) {
      this.success = success;
   }

   @Generated
   public void setOperatorId(final Long operatorId) {
      this.operatorId = operatorId;
   }

   @Generated
   public void setOperatorUsername(final String operatorUsername) {
      this.operatorUsername = operatorUsername;
   }

   @Generated
   public void setClientIp(final String clientIp) {
      this.clientIp = clientIp;
   }

   @Generated
   public void setCreatedAt(final OffsetDateTime createdAt) {
      this.createdAt = createdAt;
   }
}
