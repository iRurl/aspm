package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Generated;

@Entity
@Table(
   name = "vuln_campaign_key"
)
public class VulnCampaignKey {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "campaign_id",
      nullable = false
   )
   private Long campaignId;
   @Column(
      name = "group_type",
      nullable = false,
      length = 32
   )
   private String groupType;
   @Column(
      name = "group_key",
      nullable = false,
      length = 512
   )
   private String groupKey;
   @Column(
      name = "component_name",
      length = 256
   )
   private String componentName;
   @Column(
      name = "fixed_version",
      length = 128
   )
   private String fixedVersion;

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public Long getCampaignId() {
      return this.campaignId;
   }

   @Generated
   public String getGroupType() {
      return this.groupType;
   }

   @Generated
   public String getGroupKey() {
      return this.groupKey;
   }

   @Generated
   public String getComponentName() {
      return this.componentName;
   }

   @Generated
   public String getFixedVersion() {
      return this.fixedVersion;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setCampaignId(final Long campaignId) {
      this.campaignId = campaignId;
   }

   @Generated
   public void setGroupType(final String groupType) {
      this.groupType = groupType;
   }

   @Generated
   public void setGroupKey(final String groupKey) {
      this.groupKey = groupKey;
   }

   @Generated
   public void setComponentName(final String componentName) {
      this.componentName = componentName;
   }

   @Generated
   public void setFixedVersion(final String fixedVersion) {
      this.fixedVersion = fixedVersion;
   }
}
