package com.vuln.platform.service;

import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class VulnWhitelistExpireJob {
   @Generated
   private static final Logger log = LoggerFactory.getLogger(VulnWhitelistExpireJob.class);
   private final VulnWhitelistService whitelistService;
   private final WhitelistExpiryRemindService remindService;

   @Scheduled(
      cron = "0 25 * * * *"
   )
   public void expireDue() {
      try {
         int n = this.whitelistService.expireDueRules();
         if (n > 0) {
            log.info("Expired {} whitelist rules", n);
         }
      } catch (Exception var3) {
         log.error("Whitelist expire job failed", var3);
      }

      try {
         int n = this.remindService.remindDue();
         if (n > 0) {
            log.info("Sent {} whitelist expiry reminders", n);
         }
      } catch (Exception var2) {
         log.error("Whitelist expiry remind job failed", var2);
      }
   }

   @Generated
   public VulnWhitelistExpireJob(final VulnWhitelistService whitelistService, final WhitelistExpiryRemindService remindService) {
      this.whitelistService = whitelistService;
      this.remindService = remindService;
   }
}
