package com.vuln.platform.util;

import java.util.List;
import java.util.Locale;

public final class SeverityLevels {
   private SeverityLevels() {
   }

   public static String normalize(String raw) {
      if (raw != null && !raw.isBlank()) {
         String v = raw.trim();
         String upper = v.toUpperCase(Locale.ROOT);

         return switch (upper) {
            case "CRITICAL", "BLOCKER", "严重", "超危" -> "CRITICAL";
            case "HIGH", "MAJOR", "高危", "高" -> "HIGH";
            case "MEDIUM", "MINOR", "中危", "中" -> "MEDIUM";
            case "LOW", "INFO", "低危", "低" -> "LOW";
            default -> upper;
         };
      } else {
         return null;
      }
   }

   public static List<String> storedForms(String raw) {
      String canonical = normalize(raw);
      if (canonical == null) {
         return List.of();
      } else {
         return switch (canonical) {
            case "CRITICAL" -> List.of("CRITICAL", "BLOCKER", "严重", "超危");
            case "HIGH" -> List.of("HIGH", "MAJOR", "高危", "高");
            case "MEDIUM" -> List.of("MEDIUM", "MINOR", "中危", "中");
            case "LOW" -> List.of("LOW", "INFO", "低危", "低");
            default -> List.of(canonical);
         };
      }
   }

   public static List<String> highPlusForms() {
      return List.of("CRITICAL", "BLOCKER", "严重", "超危", "HIGH", "MAJOR", "高危", "高");
   }

   public static String normalizeFilter(String raw) {
      String n = normalize(raw);
      if (n == null) {
         return null;
      } else {
         return switch (n) {
            case "CRITICAL", "HIGH", "MEDIUM", "LOW" -> n;
            default -> n;
         };
      }
   }
}
