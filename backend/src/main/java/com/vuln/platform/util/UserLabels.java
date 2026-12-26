package com.vuln.platform.util;

import com.vuln.platform.domain.SysUser;

public final class UserLabels {
   private UserLabels() {
   }

   public static String format(SysUser user) {
      return user == null ? null : format(user.getDisplayName(), user.getUsername());
   }

   public static String format(String displayName, String username) {
      String name = blankToNull(displayName);
      String login = blankToNull(username);
      if (name != null && login != null) {
         return name + "（" + login + "）";
      } else if (name != null) {
         return name;
      } else {
         return login != null ? login : null;
      }
   }

   public static String formatOrId(SysUser user, Long userId) {
      String label = format(user);
      if (label != null) {
         return label;
      } else {
         return userId == null ? null : "#" + userId;
      }
   }

   private static String blankToNull(String s) {
      if (s == null) {
         return null;
      } else {
         String t = s.trim();
         return t.isEmpty() ? null : t;
      }
   }
}
