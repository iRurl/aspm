package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.Generated;

@Entity
@Table(
   name = "vpt_model"
)
public class VptModel {
   @Id
   private Short id;
   @Column(
      name = "cvss_multiplier",
      nullable = false
   )
   private int cvssMultiplier;
   @Column(
      name = "cvss_cap",
      nullable = false
   )
   private int cvssCap;
   @Column(
      name = "severity_critical",
      nullable = false
   )
   private int severityCritical;
   @Column(
      name = "severity_high",
      nullable = false
   )
   private int severityHigh;
   @Column(
      name = "severity_medium",
      nullable = false
   )
   private int severityMedium;
   @Column(
      name = "severity_low",
      nullable = false
   )
   private int severityLow;
   @Column(
      name = "exposure_public",
      nullable = false
   )
   private int exposurePublic;
   @Column(
      name = "exposure_internal",
      nullable = false
   )
   private int exposureInternal;
   @Column(
      name = "cert_level4",
      nullable = false
   )
   private int certLevel4;
   @Column(
      name = "cert_level3",
      nullable = false
   )
   private int certLevel3;
   @Column(
      name = "cert_level2",
      nullable = false
   )
   private int certLevel2;
   @Column(
      name = "cert_level1",
      nullable = false
   )
   private int certLevel1;
   @Column(
      name = "cert_other",
      nullable = false
   )
   private int certOther;
   @Column(
      name = "regulatory_hit",
      nullable = false
   )
   private int regulatoryHit;
   @Column(
      name = "epss_multiplier",
      nullable = false
   )
   private int epssMultiplier;
   @Column(
      name = "epss_cap",
      nullable = false
   )
   private int epssCap;
   @Column(
      name = "score_cap",
      nullable = false
   )
   private int scoreCap;
   @Column(
      name = "level_p0",
      nullable = false
   )
   private int levelP0;
   @Column(
      name = "level_p1",
      nullable = false
   )
   private int levelP1;
   @Column(
      name = "level_p2",
      nullable = false
   )
   private int levelP2;
   @Column(
      name = "kev_floor_score",
      nullable = false
   )
   private int kevFloorScore;
   @Column(
      name = "kev_exposed_floor_score",
      nullable = false
   )
   private int kevExposedFloorScore;
   @Column(
      name = "schedule_enabled",
      nullable = false
   )
   private boolean scheduleEnabled;
   @Column(
      name = "schedule_cycle",
      nullable = false,
      length = 16
   )
   private String scheduleCycle;
   @Column(
      name = "schedule_hour",
      nullable = false
   )
   private int scheduleHour;
   @Column(
      name = "schedule_minute",
      nullable = false
   )
   private int scheduleMinute;
   @Column(
      name = "schedule_weekday",
      nullable = false
   )
   private int scheduleWeekday;
   @Column(
      name = "whitelist_soon_days",
      nullable = false
   )
   private int whitelistSoonDays;
   @Column(
      name = "whitelist_soon_points",
      nullable = false
   )
   private int whitelistSoonPoints;
   @Column(
      name = "sla_push_enabled",
      nullable = false
   )
   private boolean slaPushEnabled;
   @Column(
      name = "sla_p0_days",
      nullable = false
   )
   private int slaP0Days = 7;
   @Column(
      name = "sla_p1_days",
      nullable = false
   )
   private int slaP1Days = 15;
   @Column(
      name = "sla_p2_days",
      nullable = false
   )
   private int slaP2Days = 30;
   @Column(
      name = "sla_p3_days",
      nullable = false
   )
   private int slaP3Days = 90;
   @Column(
      name = "epss_url",
      length = 512
   )
   private String epssUrl;
   @Column(
      name = "kev_url",
      length = 512
   )
   private String kevUrl;
   @Column(
      name = "epss_file_name",
      length = 255
   )
   private String epssFileName;
   @Column(
      name = "epss_imported_at"
   )
   private OffsetDateTime epssImportedAt;
   @Column(
      name = "epss_updated_count"
   )
   private Integer epssUpdatedCount;
   @Column(
      name = "kev_file_name",
      length = 255
   )
   private String kevFileName;
   @Column(
      name = "kev_imported_at"
   )
   private OffsetDateTime kevImportedAt;
   @Column(
      name = "kev_count"
   )
   private Integer kevCount;
   @Column(
      name = "updated_at",
      nullable = false
   )
   private OffsetDateTime updatedAt;

   @Generated
   public Short getId() {
      return this.id;
   }

   @Generated
   public int getCvssMultiplier() {
      return this.cvssMultiplier;
   }

   @Generated
   public int getCvssCap() {
      return this.cvssCap;
   }

   @Generated
   public int getSeverityCritical() {
      return this.severityCritical;
   }

   @Generated
   public int getSeverityHigh() {
      return this.severityHigh;
   }

   @Generated
   public int getSeverityMedium() {
      return this.severityMedium;
   }

   @Generated
   public int getSeverityLow() {
      return this.severityLow;
   }

   @Generated
   public int getExposurePublic() {
      return this.exposurePublic;
   }

   @Generated
   public int getExposureInternal() {
      return this.exposureInternal;
   }

   @Generated
   public int getCertLevel4() {
      return this.certLevel4;
   }

   @Generated
   public int getCertLevel3() {
      return this.certLevel3;
   }

   @Generated
   public int getCertLevel2() {
      return this.certLevel2;
   }

   @Generated
   public int getCertLevel1() {
      return this.certLevel1;
   }

   @Generated
   public int getCertOther() {
      return this.certOther;
   }

   @Generated
   public int getRegulatoryHit() {
      return this.regulatoryHit;
   }

   @Generated
   public int getEpssMultiplier() {
      return this.epssMultiplier;
   }

   @Generated
   public int getEpssCap() {
      return this.epssCap;
   }

   @Generated
   public int getScoreCap() {
      return this.scoreCap;
   }

   @Generated
   public int getLevelP0() {
      return this.levelP0;
   }

   @Generated
   public int getLevelP1() {
      return this.levelP1;
   }

   @Generated
   public int getLevelP2() {
      return this.levelP2;
   }

   @Generated
   public int getKevFloorScore() {
      return this.kevFloorScore;
   }

   @Generated
   public int getKevExposedFloorScore() {
      return this.kevExposedFloorScore;
   }

   @Generated
   public boolean isScheduleEnabled() {
      return this.scheduleEnabled;
   }

   @Generated
   public String getScheduleCycle() {
      return this.scheduleCycle;
   }

   @Generated
   public int getScheduleHour() {
      return this.scheduleHour;
   }

   @Generated
   public int getScheduleMinute() {
      return this.scheduleMinute;
   }

   @Generated
   public int getScheduleWeekday() {
      return this.scheduleWeekday;
   }

   @Generated
   public int getWhitelistSoonDays() {
      return this.whitelistSoonDays;
   }

   @Generated
   public int getWhitelistSoonPoints() {
      return this.whitelistSoonPoints;
   }

   @Generated
   public boolean isSlaPushEnabled() {
      return this.slaPushEnabled;
   }

   @Generated
   public int getSlaP0Days() {
      return this.slaP0Days;
   }

   @Generated
   public int getSlaP1Days() {
      return this.slaP1Days;
   }

   @Generated
   public int getSlaP2Days() {
      return this.slaP2Days;
   }

   @Generated
   public int getSlaP3Days() {
      return this.slaP3Days;
   }

   @Generated
   public String getEpssUrl() {
      return this.epssUrl;
   }

   @Generated
   public String getKevUrl() {
      return this.kevUrl;
   }

   @Generated
   public String getEpssFileName() {
      return this.epssFileName;
   }

   @Generated
   public OffsetDateTime getEpssImportedAt() {
      return this.epssImportedAt;
   }

   @Generated
   public Integer getEpssUpdatedCount() {
      return this.epssUpdatedCount;
   }

   @Generated
   public String getKevFileName() {
      return this.kevFileName;
   }

   @Generated
   public OffsetDateTime getKevImportedAt() {
      return this.kevImportedAt;
   }

   @Generated
   public Integer getKevCount() {
      return this.kevCount;
   }

   @Generated
   public OffsetDateTime getUpdatedAt() {
      return this.updatedAt;
   }

   @Generated
   public void setId(final Short id) {
      this.id = id;
   }

   @Generated
   public void setCvssMultiplier(final int cvssMultiplier) {
      this.cvssMultiplier = cvssMultiplier;
   }

   @Generated
   public void setCvssCap(final int cvssCap) {
      this.cvssCap = cvssCap;
   }

   @Generated
   public void setSeverityCritical(final int severityCritical) {
      this.severityCritical = severityCritical;
   }

   @Generated
   public void setSeverityHigh(final int severityHigh) {
      this.severityHigh = severityHigh;
   }

   @Generated
   public void setSeverityMedium(final int severityMedium) {
      this.severityMedium = severityMedium;
   }

   @Generated
   public void setSeverityLow(final int severityLow) {
      this.severityLow = severityLow;
   }

   @Generated
   public void setExposurePublic(final int exposurePublic) {
      this.exposurePublic = exposurePublic;
   }

   @Generated
   public void setExposureInternal(final int exposureInternal) {
      this.exposureInternal = exposureInternal;
   }

   @Generated
   public void setCertLevel4(final int certLevel4) {
      this.certLevel4 = certLevel4;
   }

   @Generated
   public void setCertLevel3(final int certLevel3) {
      this.certLevel3 = certLevel3;
   }

   @Generated
   public void setCertLevel2(final int certLevel2) {
      this.certLevel2 = certLevel2;
   }

   @Generated
   public void setCertLevel1(final int certLevel1) {
      this.certLevel1 = certLevel1;
   }

   @Generated
   public void setCertOther(final int certOther) {
      this.certOther = certOther;
   }

   @Generated
   public void setRegulatoryHit(final int regulatoryHit) {
      this.regulatoryHit = regulatoryHit;
   }

   @Generated
   public void setEpssMultiplier(final int epssMultiplier) {
      this.epssMultiplier = epssMultiplier;
   }

   @Generated
   public void setEpssCap(final int epssCap) {
      this.epssCap = epssCap;
   }

   @Generated
   public void setScoreCap(final int scoreCap) {
      this.scoreCap = scoreCap;
   }

   @Generated
   public void setLevelP0(final int levelP0) {
      this.levelP0 = levelP0;
   }

   @Generated
   public void setLevelP1(final int levelP1) {
      this.levelP1 = levelP1;
   }

   @Generated
   public void setLevelP2(final int levelP2) {
      this.levelP2 = levelP2;
   }

   @Generated
   public void setKevFloorScore(final int kevFloorScore) {
      this.kevFloorScore = kevFloorScore;
   }

   @Generated
   public void setKevExposedFloorScore(final int kevExposedFloorScore) {
      this.kevExposedFloorScore = kevExposedFloorScore;
   }

   @Generated
   public void setScheduleEnabled(final boolean scheduleEnabled) {
      this.scheduleEnabled = scheduleEnabled;
   }

   @Generated
   public void setScheduleCycle(final String scheduleCycle) {
      this.scheduleCycle = scheduleCycle;
   }

   @Generated
   public void setScheduleHour(final int scheduleHour) {
      this.scheduleHour = scheduleHour;
   }

   @Generated
   public void setScheduleMinute(final int scheduleMinute) {
      this.scheduleMinute = scheduleMinute;
   }

   @Generated
   public void setScheduleWeekday(final int scheduleWeekday) {
      this.scheduleWeekday = scheduleWeekday;
   }

   @Generated
   public void setWhitelistSoonDays(final int whitelistSoonDays) {
      this.whitelistSoonDays = whitelistSoonDays;
   }

   @Generated
   public void setWhitelistSoonPoints(final int whitelistSoonPoints) {
      this.whitelistSoonPoints = whitelistSoonPoints;
   }

   @Generated
   public void setSlaPushEnabled(final boolean slaPushEnabled) {
      this.slaPushEnabled = slaPushEnabled;
   }

   @Generated
   public void setSlaP0Days(final int slaP0Days) {
      this.slaP0Days = slaP0Days;
   }

   @Generated
   public void setSlaP1Days(final int slaP1Days) {
      this.slaP1Days = slaP1Days;
   }

   @Generated
   public void setSlaP2Days(final int slaP2Days) {
      this.slaP2Days = slaP2Days;
   }

   @Generated
   public void setSlaP3Days(final int slaP3Days) {
      this.slaP3Days = slaP3Days;
   }

   @Generated
   public void setEpssUrl(final String epssUrl) {
      this.epssUrl = epssUrl;
   }

   @Generated
   public void setKevUrl(final String kevUrl) {
      this.kevUrl = kevUrl;
   }

   @Generated
   public void setEpssFileName(final String epssFileName) {
      this.epssFileName = epssFileName;
   }

   @Generated
   public void setEpssImportedAt(final OffsetDateTime epssImportedAt) {
      this.epssImportedAt = epssImportedAt;
   }

   @Generated
   public void setEpssUpdatedCount(final Integer epssUpdatedCount) {
      this.epssUpdatedCount = epssUpdatedCount;
   }

   @Generated
   public void setKevFileName(final String kevFileName) {
      this.kevFileName = kevFileName;
   }

   @Generated
   public void setKevImportedAt(final OffsetDateTime kevImportedAt) {
      this.kevImportedAt = kevImportedAt;
   }

   @Generated
   public void setKevCount(final Integer kevCount) {
      this.kevCount = kevCount;
   }

   @Generated
   public void setUpdatedAt(final OffsetDateTime updatedAt) {
      this.updatedAt = updatedAt;
   }
}
