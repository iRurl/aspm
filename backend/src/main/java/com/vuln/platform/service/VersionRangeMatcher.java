package com.vuln.platform.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class VersionRangeMatcher {
   private static final Pattern BRACKET = Pattern.compile("^([\\[\\(])\\s*([^,\\]\\)]*)\\s*,\\s*([^,\\]\\)]*)\\s*([\\]\\)])$");
   private static final Pattern OP = Pattern.compile("^(>=|<=|>|<|==|=)\\s*(.+)$");
   private static final Pattern DASH = Pattern.compile("^(.+?)\\s*[-~～至到]\\s*(\\d.*)$");
   private static final Pattern HAS_OP = Pattern.compile("[<>=\\[\\](),]");

   private VersionRangeMatcher() {
   }

   public static boolean matches(String catalogRange, String... versions) {
      if (versions != null && versions.length != 0) {
         VersionRangeMatcher.Interval range = parseRange(catalogRange);
         if (range == null) {
            return false;
         } else {
            for (String raw : versions) {
               if (raw != null && !raw.isBlank()) {
                  String spec = raw.trim();
                  if (looksLikeRange(spec)) {
                     VersionRangeMatcher.Interval other = parseRange(spec);
                     if (other != null && range.overlaps(other)) {
                        return true;
                     }
                  } else {
                     VersionRangeMatcher.Version ver = VersionRangeMatcher.Version.parse(spec);
                     if (ver != null && range.contains(ver)) {
                        return true;
                     }
                  }
               }
            }

            return false;
         }
      } else {
         return false;
      }
   }

   static boolean looksLikeRange(String raw) {
      if (raw == null) {
         return false;
      } else {
         String s = raw.trim();
         return HAS_OP.matcher(s).find() || DASH.matcher(s).matches();
      }
   }

   static VersionRangeMatcher.Interval parseRange(String raw) {
      if (raw != null && !raw.isBlank()) {
         String s = raw.trim().replace('，', ',').replace("&&", ",").replace("且", ",").replace("以及", ",");
         Matcher bracket = BRACKET.matcher(s);
         if (bracket.matches()) {
            boolean loInc = "[".equals(bracket.group(1));
            boolean hiInc = "]".equals(bracket.group(4));
            VersionRangeMatcher.Version lo = VersionRangeMatcher.Version.parse(bracket.group(2));
            VersionRangeMatcher.Version hi = VersionRangeMatcher.Version.parse(bracket.group(3));
            return lo == null && hi == null ? null : new VersionRangeMatcher.Interval(lo, loInc, hi, hiInc);
         } else {
            VersionRangeMatcher.Interval acc = VersionRangeMatcher.Interval.unbounded();
            boolean any = false;

            for (String part : s.split("[,;]+")) {
               String p = part.trim();
               if (!p.isEmpty()) {
                  VersionRangeMatcher.Interval one = parseConstraint(p);
                  if (one == null) {
                     return null;
                  }

                  acc = acc.intersect(one);
                  any = true;
               }
            }

            return any ? acc : null;
         }
      } else {
         return null;
      }
   }

   private static VersionRangeMatcher.Interval parseConstraint(String raw) {
      String s = raw.trim();
      Matcher op = OP.matcher(s);
      if (op.matches()) {
         VersionRangeMatcher.Version v = VersionRangeMatcher.Version.parse(op.group(2));
         if (v == null) {
            return null;
         } else {
            String var8 = op.group(1);

            return switch (var8) {
               case ">" -> new VersionRangeMatcher.Interval(v, false, null, false);
               case ">=" -> new VersionRangeMatcher.Interval(v, true, null, false);
               case "<" -> new VersionRangeMatcher.Interval(null, false, v, false);
               case "<=" -> new VersionRangeMatcher.Interval(null, false, v, true);
               default -> new VersionRangeMatcher.Interval(v, true, v, true);
            };
         }
      } else {
         Matcher dash = DASH.matcher(s);
         if (dash.matches()) {
            VersionRangeMatcher.Version lo = VersionRangeMatcher.Version.parse(dash.group(1));
            VersionRangeMatcher.Version hi = VersionRangeMatcher.Version.parse(dash.group(2));
            return lo == null && hi == null ? null : new VersionRangeMatcher.Interval(lo, true, hi, true);
         } else {
            VersionRangeMatcher.Version exact = VersionRangeMatcher.Version.parse(s);
            return exact == null ? null : new VersionRangeMatcher.Interval(exact, true, exact, true);
         }
      }
   }

   static final class Interval {
      final VersionRangeMatcher.Version lower;
      final boolean lowerInc;
      final VersionRangeMatcher.Version upper;
      final boolean upperInc;

      Interval(VersionRangeMatcher.Version lower, boolean lowerInc, VersionRangeMatcher.Version upper, boolean upperInc) {
         this.lower = lower;
         this.lowerInc = lowerInc;
         this.upper = upper;
         this.upperInc = upperInc;
      }

      static VersionRangeMatcher.Interval unbounded() {
         return new VersionRangeMatcher.Interval(null, false, null, false);
      }

      boolean contains(VersionRangeMatcher.Version v) {
         if (v == null) {
            return false;
         } else {
            if (this.lower != null) {
               int c = v.compareTo(this.lower);
               if (c < 0 || c == 0 && !this.lowerInc) {
                  return false;
               }
            }

            if (this.upper != null) {
               int c = v.compareTo(this.upper);
               if (c > 0 || c == 0 && !this.upperInc) {
                  return false;
               }
            }

            return true;
         }
      }

      boolean overlaps(VersionRangeMatcher.Interval o) {
         if (o == null) {
            return false;
         } else {
            if (this.upper != null && o.lower != null) {
               int c = this.upper.compareTo(o.lower);
               if (c < 0 || c == 0 && (!this.upperInc || !o.lowerInc)) {
                  return false;
               }
            }

            if (o.upper != null && this.lower != null) {
               int c = o.upper.compareTo(this.lower);
               if (c < 0 || c == 0 && (!o.upperInc || !this.lowerInc)) {
                  return false;
               }
            }

            return true;
         }
      }

      VersionRangeMatcher.Interval intersect(VersionRangeMatcher.Interval o) {
         VersionRangeMatcher.Version lo = this.lower;
         boolean loInc = this.lowerInc;
         if (o.lower != null && (lo == null || o.lower.compareTo(lo) > 0 || o.lower.compareTo(lo) == 0 && !o.lowerInc)) {
            lo = o.lower;
            loInc = o.lowerInc;
         }

         VersionRangeMatcher.Version hi = this.upper;
         boolean hiInc = this.upperInc;
         if (o.upper != null && (hi == null || o.upper.compareTo(hi) < 0 || o.upper.compareTo(hi) == 0 && !o.upperInc)) {
            hi = o.upper;
            hiInc = o.upperInc;
         }

         return new VersionRangeMatcher.Interval(lo, loInc, hi, hiInc);
      }
   }

   private record Item(boolean numeric, long num, String qual) {
      static VersionRangeMatcher.Item num(long n) {
         return new VersionRangeMatcher.Item(true, n, "");
      }

      static VersionRangeMatcher.Item qual(String q) {
         return new VersionRangeMatcher.Item(false, 0L, q);
      }

      boolean isZero() {
         return this.numeric && this.num == 0L;
      }

      int compareTo(VersionRangeMatcher.Item o) {
         if (this.numeric && o.numeric) {
            return Long.compare(this.num, o.num);
         } else if (this.numeric != o.numeric) {
            return this.numeric ? 1 : -1;
         } else {
            return Integer.compare(qualRank(this.qual), qualRank(o.qual));
         }
      }

      private static int qualRank(String q) {
         return switch (q) {
            case "alpha", "a" -> 1;
            case "beta", "b" -> 2;
            case "milestone", "m" -> 3;
            case "rc", "cr", "preview" -> 4;
            case "snapshot" -> 5;
            case "", "ga", "final", "release", "sp" -> 6;
            default -> 7;
         };
      }
   }

   static final class Version implements Comparable<VersionRangeMatcher.Version> {
      final List<VersionRangeMatcher.Item> items;

      private Version(List<VersionRangeMatcher.Item> items) {
         this.items = items;
      }

      static VersionRangeMatcher.Version parse(String raw) {
         if (raw == null) {
            return null;
         } else {
            String s = raw.trim();
            if (!s.isEmpty() && !"*".equals(s)) {
               if (s.length() > 1 && (s.charAt(0) == 'v' || s.charAt(0) == 'V') && Character.isDigit(s.charAt(1))) {
                  s = s.substring(1);
               }

               List<VersionRangeMatcher.Item> items = new ArrayList<>();
               StringBuilder buf = new StringBuilder();
               boolean digit = false;
               boolean started = false;

               for (int i = 0; i < s.length(); i++) {
                  char c = s.charAt(i);
                  boolean d = Character.isDigit(c);
                  if (started || d || Character.isLetter(c)) {
                     if (!started) {
                        digit = d;
                        started = true;
                        buf.append(c);
                     } else if (d != digit || !d && !Character.isLetter(c)) {
                        flush(items, buf, digit);
                        digit = d;
                        if (d || Character.isLetter(c)) {
                           buf.append(c);
                        }
                     } else {
                        buf.append(c);
                     }
                  }
               }

               flush(items, buf, digit);

               while (!items.isEmpty() && items.get(items.size() - 1).isZero()) {
                  items.remove(items.size() - 1);
               }

               return items.isEmpty() ? null : new VersionRangeMatcher.Version(items);
            } else {
               return null;
            }
         }
      }

      private static void flush(List<VersionRangeMatcher.Item> items, StringBuilder buf, boolean digit) {
         if (!buf.isEmpty()) {
            String t = buf.toString();
            buf.setLength(0);
            if (digit) {
               try {
                  items.add(VersionRangeMatcher.Item.num(Long.parseLong(t)));
               } catch (NumberFormatException var5) {
                  items.add(VersionRangeMatcher.Item.num(Long.MAX_VALUE));
               }
            } else {
               items.add(VersionRangeMatcher.Item.qual(t.toLowerCase(Locale.ROOT)));
            }
         }
      }

      public int compareTo(VersionRangeMatcher.Version o) {
         int n = Math.max(this.items.size(), o.items.size());

         for (int i = 0; i < n; i++) {
            VersionRangeMatcher.Item a = i < this.items.size() ? this.items.get(i) : VersionRangeMatcher.Item.num(0L);
            VersionRangeMatcher.Item b = i < o.items.size() ? o.items.get(i) : VersionRangeMatcher.Item.num(0L);
            int c = a.compareTo(b);
            if (c != 0) {
               return c;
            }
         }

         return 0;
      }
   }
}
