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
   name = "in_app_message"
)
public class InAppMessage {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "user_id",
      nullable = false
   )
   private Long userId;
   @Column(
      name = "event_code",
      nullable = false,
      length = 64
   )
   private String eventCode;
   @Column(
      nullable = false,
      length = 256
   )
   private String title;
   @Column(
      nullable = false,
      length = 2048
   )
   private String body;
   @Column(
      name = "link_path",
      length = 512
   )
   private String linkPath;
   @Column(
      name = "work_order_id"
   )
   private Long workOrderId;
   @Column(
      name = "actor_id"
   )
   private Long actorId;
   @Column(
      name = "read_at"
   )
   private OffsetDateTime readAt;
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
   public Long getUserId() {
      return this.userId;
   }

   @Generated
   public String getEventCode() {
      return this.eventCode;
   }

   @Generated
   public String getTitle() {
      return this.title;
   }

   @Generated
   public String getBody() {
      return this.body;
   }

   @Generated
   public String getLinkPath() {
      return this.linkPath;
   }

   @Generated
   public Long getWorkOrderId() {
      return this.workOrderId;
   }

   @Generated
   public Long getActorId() {
      return this.actorId;
   }

   @Generated
   public OffsetDateTime getReadAt() {
      return this.readAt;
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
   public void setUserId(final Long userId) {
      this.userId = userId;
   }

   @Generated
   public void setEventCode(final String eventCode) {
      this.eventCode = eventCode;
   }

   @Generated
   public void setTitle(final String title) {
      this.title = title;
   }

   @Generated
   public void setBody(final String body) {
      this.body = body;
   }

   @Generated
   public void setLinkPath(final String linkPath) {
      this.linkPath = linkPath;
   }

   @Generated
   public void setWorkOrderId(final Long workOrderId) {
      this.workOrderId = workOrderId;
   }

   @Generated
   public void setActorId(final Long actorId) {
      this.actorId = actorId;
   }

   @Generated
   public void setReadAt(final OffsetDateTime readAt) {
      this.readAt = readAt;
   }

   @Generated
   public void setCreatedAt(final OffsetDateTime createdAt) {
      this.createdAt = createdAt;
   }
}
