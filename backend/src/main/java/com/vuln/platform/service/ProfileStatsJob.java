package com.vuln.platform.service;

import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ProfileStatsJob {
   @Generated
   private static final Logger log = LoggerFactory.getLogger(ProfileStatsJob.class);
   private final ProfileStatsAggregationService aggregationService;

   @Scheduled(
      cron = "0 15 * * * *"
   )
   public void hourlyRefresh() {
      try {
         this.aggregationService.refreshAllScopes(true);
      } catch (Exception var2) {
         log.error("Hourly profile stats refresh failed", var2);
      }
   }

   @Scheduled(
      cron = "0 10 2 * * *"
   )
   public void dailyFullRefresh() {
      try {
         this.aggregationService.refreshAllScopes(true);
      } catch (Exception var2) {
         log.error("Daily profile stats refresh failed", var2);
      }
   }

   @EventListener({ApplicationReadyEvent.class})
   public void onReady() {
      Thread t = new Thread(() -> {
         try {
            log.info("Starting profile stats warmup...");
            this.aggregationService.refreshAllScopes(true);
         } catch (Exception var2) {
            log.warn("Profile stats warmup failed: {}", var2.getMessage());
         }
      }, "profile-stats-warmup");
      t.setDaemon(true);
      t.start();
   }

   @Generated
   public ProfileStatsJob(final ProfileStatsAggregationService aggregationService) {
      this.aggregationService = aggregationService;
   }
}
