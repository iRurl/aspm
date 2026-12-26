package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.Generated;

@Entity
@Table(
   name = "notification_event"
)
public class NotificationEvent {
   @Id
   @Column(
      length = 64
   )
   private String code;
   @Column(
      nullable = false,
      length = 128
   )
   private String name;
   @Column(
      length = 512
   )
   private String description;
   @Column(
      nullable = false
   )
   private boolean enabled = true;
   @Column(
      name = "skip_self",
      nullable = false
   )
   private boolean skipSelf = true;
   @Column(
      name = "title_template",
      nullable = false,
      length = 256
   )
   private String titleTemplate;
   @Column(
      name = "body_template",
      nullable = false,
      length = 2048
   )
   private String bodyTemplate;
   @Column(
      length = 1024
   )
   private String placeholders;
   @Column(
      name = "sort_order",
      nullable = false
   )
   private int sortOrder;
   @Column(
      name = "lead_days"
   )
   private Integer leadDays;
   @Column(
      name = "remind_times"
   )
   private Integer remindTimes;
   @Column(
      name = "remind_targets",
      length = 64
   )
   private String remindTargets;
   @Column(
      name = "updated_at",
      nullable = false
   )
   private OffsetDateTime updatedAt;

   @Generated
   public String getCode() {
      return this.code;
   }

   @Generated
   public String getName() {
      return this.name;
   }

   @Generated
   public String getDescription() {
      return this.description;
   }

   @Generated
   public boolean isEnabled() {
      return this.enabled;
   }

   @Generated
   public boolean isSkipSelf() {
      return this.skipSelf;
   }

   @Generated
   public String getTitleTemplate() {
      return this.titleTemplate;
   }

   @Generated
   public String getBodyTemplate() {
      return this.bodyTemplate;
   }

   @Generated
   public String getPlaceholders() {
      return this.placeholders;
   }

   @Generated
   public int getSortOrder() {
      return this.sortOrder;
   }

   @Generated
   public Integer getLeadDays() {
      return this.leadDays;
   }

   @Generated
   public Integer getRemindTimes() {
      return this.remindTimes;
   }

   @Generated
   public String getRemindTargets() {
      return this.remindTargets;
   }

   @Generated
   public OffsetDateTime getUpdatedAt() {
      return this.updatedAt;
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
   public void setDescription(final String description) {
      this.description = description;
   }

   @Generated
   public void setEnabled(final boolean enabled) {
      this.enabled = enabled;
   }

   @Generated
   public void setSkipSelf(final boolean skipSelf) {
      this.skipSelf = skipSelf;
   }

   @Generated
   public void setTitleTemplate(final String titleTemplate) {
      this.titleTemplate = titleTemplate;
   }

   @Generated
   public void setBodyTemplate(final String bodyTemplate) {
      this.bodyTemplate = bodyTemplate;
   }

   @Generated
   public void setPlaceholders(final String placeholders) {
      this.placeholders = placeholders;
   }

   @Generated
   public void setSortOrder(final int sortOrder) {
      this.sortOrder = sortOrder;
   }

   @Generated
   public void setLeadDays(final Integer leadDays) {
      this.leadDays = leadDays;
   }

   @Generated
   public void setRemindTimes(final Integer remindTimes) {
      this.remindTimes = remindTimes;
   }

   @Generated
   public void setRemindTargets(final String remindTargets) {
      this.remindTargets = remindTargets;
   }

   @Generated
   public void setUpdatedAt(final OffsetDateTime updatedAt) {
      this.updatedAt = updatedAt;
   }
}
