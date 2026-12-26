package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import lombok.Generated;

@Entity
@Table(
   name = "whitelist_expiry_remind"
)
public class WhitelistExpiryRemind {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "rule_id",
      nullable = false
   )
   private Long ruleId;
   @Column(
      name = "sent_on",
      nullable = false
   )
   private LocalDate sentOn;
   @Column(
      name = "sent_at",
      nullable = false
   )
   private OffsetDateTime sentAt;

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public Long getRuleId() {
      return this.ruleId;
   }

   @Generated
   public LocalDate getSentOn() {
      return this.sentOn;
   }

   @Generated
   public OffsetDateTime getSentAt() {
      return this.sentAt;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setRuleId(final Long ruleId) {
      this.ruleId = ruleId;
   }

   @Generated
   public void setSentOn(final LocalDate sentOn) {
      this.sentOn = sentOn;
   }

   @Generated
   public void setSentAt(final OffsetDateTime sentAt) {
      this.sentAt = sentAt;
   }
}
