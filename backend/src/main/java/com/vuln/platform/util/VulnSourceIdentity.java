package com.vuln.platform.util;

import com.vuln.platform.domain.ScanTask;
import com.vuln.platform.domain.Vulnerability;
import com.vuln.platform.web.dto.NormalizedFindingDto;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public final class VulnSourceIdentity {
   private VulnSourceIdentity() {
   }

   public static String normalizeVersion(String version) {
      return blankToEmpty(version).toLowerCase(Locale.ROOT);
   }

   public static String normalizeRepoUrl(String url) {
      String s = blankToEmpty(url).toLowerCase(Locale.ROOT);

      while (s.endsWith("/")) {
         s = s.substring(0, s.length() - 1);
      }

      return s;
   }

   public static String normalizeBranch(String branch) {
      return blankToEmpty(branch).toLowerCase(Locale.ROOT);
   }

   public static String resolveVersion(ScanTask task, NormalizedFindingDto finding) {
      if (finding != null) {
         String fromFinding = blankToNull(finding.getAppSubsystemVersion());
         if (fromFinding != null) {
            return fromFinding;
         }
      }

      if (task == null) {
         return null;
      } else {
         String sub = blankToNull(task.getAppSubsystemVersion());
         return sub != null ? sub : blankToNull(task.getAppSystemVersion());
      }
   }

   public static boolean sameScope(Vulnerability vuln, Long subsystemId, String version) {
      return vuln == null
         ? false
         : Objects.equals(vuln.getAppSubsystemId(), subsystemId) && normalizeVersion(vuln.getAppSubsystemVersion()).equals(normalizeVersion(version));
   }

   public static Optional<Vulnerability> pickIdentity(List<Vulnerability> candidates, String version, String repoUrl, String repoBranch) {
      if (candidates != null && !candidates.isEmpty()) {
         String v = normalizeVersion(version);
         String u = normalizeRepoUrl(repoUrl);
         String b = normalizeBranch(repoBranch);
         return candidates.stream()
            .filter(x -> normalizeVersion(x.getAppSubsystemVersion()).equals(v))
            .filter(x -> normalizeRepoUrl(x.getSourceRepoUrl()).equals(u))
            .filter(x -> normalizeBranch(x.getSourceRepoBranch()).equals(b))
            .findFirst();
      } else {
         return Optional.empty();
      }
   }

   public static String sourceKey(String toolInstanceId, String externalId, Long subsystemId, String version, String repoUrl, String repoBranch) {
      return String.join(
         "|",
         blankToEmpty(toolInstanceId),
         blankToEmpty(externalId),
         subsystemId == null ? "0" : String.valueOf(subsystemId),
         normalizeVersion(version),
         normalizeRepoUrl(repoUrl),
         normalizeBranch(repoBranch)
      );
   }

   public static String sourceKey(NormalizedFindingDto finding) {
      return finding == null
         ? ""
         : sourceKey(
            finding.getToolInstanceId(),
            finding.getExternalId(),
            finding.getAppSubsystemId(),
            finding.getAppSubsystemVersion(),
            finding.getSourceRepoUrl(),
            finding.getSourceRepoBranch()
         );
   }

   public static String blankToEmpty(String s) {
      return s == null ? "" : s.trim();
   }

   public static String blankToNull(String s) {
      String t = blankToEmpty(s);
      return t.isEmpty() ? null : t;
   }
}
