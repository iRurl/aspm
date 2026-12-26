package com.vuln.platform.util;

import com.vuln.platform.domain.ScopeType;
import com.vuln.platform.web.dto.NormalizedFindingDto;

public final class MatchKeyUtil {
   private MatchKeyUtil() {
   }

   public static String build(ScopeType scopeType, Long scopeId, NormalizedFindingDto finding) {
      String externalId = blankToNull(finding.getExternalId());
      if (externalId != null) {
         String tool = blankToNull(finding.getToolInstanceId());
         String version = blankToNull(finding.getAppSubsystemVersion());
         return "EXT:"
            + (tool == null ? "" : tool)
            + ":"
            + externalId
            + ":SUB"
            + (finding.getAppSubsystemId() == null ? "" : finding.getAppSubsystemId())
            + ":VER"
            + (version == null ? "" : version);
      } else {
         String vendorId = blankToNull(finding.getVendorVulnId());
         String location = blankToNull(finding.getLocation());
         if (vendorId == null && location == null) {
            String fp = blankToNull(finding.getFingerprint());
            return fp != null ? "FP:" + fp : "LOC:" + nullSafe(finding.getVulnType()) + ":" + nullSafe(finding.getLocation());
         } else {
            String prefix = switch (scopeType) {
               case APP_SUBSYSTEM -> "SUB" + scopeId;
               case APP_SYSTEM -> "SYS" + scopeId;
               case PROJECT -> "PJT" + scopeId;
            };
            return prefix + ":" + nullSafe(vendorId) + "@" + nullSafe(location);
         }
      }
   }

   private static String blankToNull(String value) {
      return value != null && !value.isBlank() ? value.trim() : null;
   }

   private static String nullSafe(String value) {
      return value == null ? "" : value;
   }
}
