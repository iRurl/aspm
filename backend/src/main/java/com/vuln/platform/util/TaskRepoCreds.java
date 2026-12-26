package com.vuln.platform.util;

import com.vuln.platform.domain.ScanTask;
import com.vuln.platform.domain.ToolInstance;
import java.util.Map;

public final class TaskRepoCreds {
   private TaskRepoCreds() {
   }

   public static void applyUserOverride(ScanTask task, ToolInstance instance, String username, String password, boolean keepPasswordIfMasked) {
      String instUser = instanceValue(instance, "repoUsername", "repoUser");
      String instPass = instanceValue(instance, "repoPassword");
      if (!blankOrMasked(username) && !same(username, instUser)) {
         task.setRepoUsername(username.trim());
      } else {
         task.setRepoUsername(null);
      }

      if (password == null || password.isBlank()) {
         task.setRepoPassword(null);
      } else if (!"******".equals(password.trim())) {
         if (same(password, instPass)) {
            task.setRepoPassword(null);
         } else {
            task.setRepoPassword(password.trim());
         }
      } else {
         if (!keepPasswordIfMasked || same(task.getRepoPassword(), instPass)) {
            task.setRepoPassword(null);
         }
      }
   }

   private static String instanceValue(ToolInstance instance, String... keys) {
      if (instance != null && instance.getAuthConfig() != null) {
         Map<String, Object> auth = instance.getAuthConfig();

         for (String k : keys) {
            Object v = auth.get(k);
            if (v != null) {
               String s = String.valueOf(v).trim();
               if (!s.isEmpty() && !"******".equals(s)) {
                  return s;
               }
            }
         }

         return null;
      } else {
         return null;
      }
   }

   private static boolean blankOrMasked(String v) {
      return v == null || v.isBlank() || "******".equals(v.trim());
   }

   private static boolean same(String a, String b) {
      String x = a == null ? "" : a.trim();
      String y = b == null ? "" : b.trim();
      return x.equals(y);
   }
}
