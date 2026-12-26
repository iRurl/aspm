package com.vuln.platform.service;

import com.vuln.platform.domain.VptModel;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class VptJob {
   @Generated
   private static final Logger log = LoggerFactory.getLogger(VptJob.class);
   private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
   private final VptService vptService;
   private final VptModelService vptModelService;

   @Scheduled(
      cron = "0 * * * * *",
      zone = "Asia/Shanghai"
   )
   public void tick() {
      try {
         VptModel model = this.vptModelService.current();
         if (!model.isScheduleEnabled() || !due(model)) {
            return;
         }

         log.info("VPT schedule fired: {} {:02d}:{:02d}", new Object[]{model.getScheduleCycle(), model.getScheduleHour(), model.getScheduleMinute()});
         this.vptService.refreshFeedsBestEffort();
         this.vptService.submit("ALL", null);
      } catch (Exception var2) {
         log.error("Scheduled VPT calculation was not started", var2);
      }
   }

   private static boolean due(VptModel model) {
      ZonedDateTime now = ZonedDateTime.now(ZONE);
      if (now.getHour() != model.getScheduleHour() || now.getMinute() != model.getScheduleMinute()) {
         return false;
      } else {
         return "WEEKLY".equalsIgnoreCase(model.getScheduleCycle()) ? now.getDayOfWeek().getValue() == model.getScheduleWeekday() : true;
      }
   }

   @Generated
   public VptJob(final VptService vptService, final VptModelService vptModelService) {
      this.vptService = vptService;
      this.vptModelService = vptModelService;
   }
}
