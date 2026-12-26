package com.vuln.platform.service;

import com.vuln.platform.domain.Vulnerability;
import java.time.OffsetDateTime;

public final class VulnTrackExemption {
   private VulnTrackExemption() {
   }

   public static boolean isWhitelistedEffective(Vulnerability v) {
      if (v != null && v.isWhitelisted()) {
         OffsetDateTime exp = v.getWhitelistExpiresAt();
         return exp == null || exp.isAfter(OffsetDateTime.now());
      } else {
         return false;
      }
   }

   public static boolean isTrackExempted(Vulnerability v) {
      return v == null ? false : v.isInBaseline() || isWhitelistedEffective(v);
   }

   public static boolean isPendingTrack(Vulnerability v) {
      if (v == null || v.getDeletedAt() != null) {
         return false;
      } else {
         return !"PENDING".equalsIgnoreCase(nullToEmpty(v.getDispositionStatus())) ? false : !isTrackExempted(v);
      }
   }

   private static String nullToEmpty(String s) {
      return s == null ? "" : s;
   }
}
