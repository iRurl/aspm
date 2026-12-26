package com.vuln.platform.service;

import com.vuln.platform.domain.MappingRule;
import com.vuln.platform.repository.MappingRuleRepository;
import com.vuln.platform.util.SeverityLevels;
import com.vuln.platform.util.JsScriptRunner;
import com.vuln.platform.web.dto.NormalizedFindingDto;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import lombok.Generated;
import org.springframework.stereotype.Service;

@Service
public class CleansingService {
   private final MappingRuleRepository mappingRuleRepository;
   private final JsScriptRunner scriptRunner;

   public NormalizedFindingDto cleanse(Long profileId, String toolInstanceCode, Map<String, Object> payload) {
      List<MappingRule> rules = this.mappingRuleRepository.findByProfileIdOrderBySortOrderAsc(profileId);
      NormalizedFindingDto.NormalizedFindingDtoBuilder builder = NormalizedFindingDto.builder().toolInstanceId(toolInstanceCode);
      Map<String, Object> custom = new LinkedHashMap<>();

      for (MappingRule rule : rules) {
         Object raw = resolvePath(payload, rule.getSourcePath());
         boolean isScript = rule.getTransform() != null && "SCRIPT".equalsIgnoreCase(rule.getTransform().trim());
         if (isBlank(raw) && !isScript) {
            if (Boolean.TRUE.equals(rule.getRequiredFlag())) {
               throw new IllegalArgumentException("required field missing: " + rule.getSourcePath());
            }
         } else {
            Object value = isScript
               ? this.scriptRunner.runFieldScript(str(this.scriptConfigScript(rule.getTransformConfig())), raw, payload, 10000L)
               : this.transform(raw, rule.getTransform(), rule.getTransformConfig());
            if (isBlank(value)) {
               if (Boolean.TRUE.equals(rule.getRequiredFlag())) {
                  throw new IllegalArgumentException("required field empty after transform: " + rule.getSourcePath());
               }
            } else {
               this.applyTarget(builder, custom, rule.getTargetField(), value);
            }
         }
      }

      if (!custom.isEmpty()) {
         builder.customFields(custom);
      }

      return builder.build();
   }

   static Object resolvePath(Object root, String path) {
      if (root != null && path != null && !path.isBlank()) {
         String[] parts = path.split("\\.");
         Object cur = root;

         for (int i = 0; i < parts.length; i++) {
            if (cur == null) {
               return null;
            }

            String part = parts[i].trim();
            if (!part.isEmpty()) {
               if (part.endsWith("[]")) {
                  String key = part.substring(0, part.length() - 2);
                  if (getChild(cur, key) instanceof Collection<?> col) {
                     String rest = joinRest(parts, i + 1);
                     if (rest.isEmpty()) {
                        return new ArrayList<>(col);
                     }

                     List<Object> out = new ArrayList<>();

                     for (Object el : col) {
                        Object v = resolvePath(el, rest);
                        if (v instanceof Collection<?> nested) {
                           out.addAll((Collection<? extends Object>)nested);
                        } else if (v != null) {
                           out.add(v);
                        }
                     }

                     return out;
                  }

                  return null;
               }

               cur = getChild(cur, part);
            }
         }

         return cur;
      } else {
         return null;
      }
   }

   private static String joinRest(String[] parts, int from) {
      if (from >= parts.length) {
         return "";
      } else {
         StringBuilder sb = new StringBuilder();

         for (int i = from; i < parts.length; i++) {
            if (i > from) {
               sb.append('.');
            }

            sb.append(parts[i]);
         }

         return sb.toString();
      }
   }

   private static Object getChild(Object cur, String key) {
      if (cur instanceof Map<?, ?> map) {
         return map.containsKey(key) ? map.get(key) : null;
      } else {
         if (cur instanceof List<?> list) {
            try {
               int idx = Integer.parseInt(key);
               if (idx >= 0 && idx < list.size()) {
                  return list.get(idx);
               }
            } catch (NumberFormatException var4) {
               return null;
            }
         }

         return null;
      }
   }

   private Object transform(Object raw, String transform, Map<String, Object> config) {
      if (transform != null && !transform.isBlank()) {
         String t = transform.trim().toUpperCase(Locale.ROOT);
         Map<String, Object> cfg = config == null ? Map.of() : config;

         return switch (t) {
            case "SEVERITY_UPPER" -> {
               String up = String.valueOf(raw).trim().toUpperCase(Locale.ROOT);
               yield SeverityLevels.normalize(up);
            }
            case "TO_LONG" -> Long.parseLong(String.valueOf(raw).trim());
            case "TRIM" -> String.valueOf(raw).trim();
            case "VALUE_MAP" -> this.applyValueMap(raw, cfg);
            case "ARRAY_MAP" -> this.applyArrayMap(raw, cfg);
            default -> raw;
         };
      } else {
         return raw;
      }
   }

   private Object applyValueMap(Object raw, Map<String, Object> cfg) {
      Map<String, String> map = stringMap(cfg.get("map"));
      boolean ci = bool(cfg.get("caseInsensitive"), true);
      String key = String.valueOf(raw).trim();
      String mapped = lookup(map, key, ci);
      if (mapped != null) {
         return mapped;
      } else if (cfg.containsKey("default")) {
         Object d = cfg.get("default");
         return d == null ? null : String.valueOf(d);
      } else {
         return key;
      }
   }

   private Object applyArrayMap(Object raw, Map<String, Object> cfg) {
      List<Object> elements = new ArrayList<>();
      if (raw instanceof Collection<?> col) {
         elements.addAll((Collection<? extends Object>)col);
      } else if (raw != null && !String.valueOf(raw).isBlank()) {
         for (String p : String.valueOf(raw).split("\\s*,\\s*")) {
            if (!p.isBlank()) {
               elements.add(p);
            }
         }
      }

      String elementPath = str(cfg.get("elementPath"));
      Map<String, String> map = stringMap(cfg.get("map"));
      boolean ci = bool(cfg.get("caseInsensitive"), true);
      boolean keepUnmapped = bool(cfg.get("keepUnmapped"), true);
      String defaultVal = cfg.containsKey("default") && cfg.get("default") != null ? String.valueOf(cfg.get("default")) : null;
      List<String> out = new ArrayList<>();

      for (Object el : elements) {
         Object v = el;
         if (elementPath != null && !elementPath.isBlank()) {
            v = resolvePath(el, elementPath);
         }

         if (!isBlank(v)) {
            if (v instanceof Collection) {
               for (Object n : (Collection)v) {
                  this.mapOne(out, n, map, ci, keepUnmapped, defaultVal);
               }
            } else {
               this.mapOne(out, v, map, ci, keepUnmapped, defaultVal);
            }
         }
      }

      return out;
   }

   private void mapOne(List<String> out, Object v, Map<String, String> map, boolean ci, boolean keepUnmapped, String defaultVal) {
      String key = String.valueOf(v).trim();
      String mapped = lookup(map, key, ci);
      if (mapped != null) {
         out.add(mapped);
      } else if (defaultVal != null) {
         out.add(defaultVal);
      } else if (keepUnmapped) {
         out.add(key);
      }
   }

   private static String lookup(Map<String, String> map, String key, boolean ci) {
      if (map.containsKey(key)) {
         return map.get(key);
      } else {
         if (ci) {
            for (Entry<String, String> e : map.entrySet()) {
               if (e.getKey() != null && e.getKey().equalsIgnoreCase(key)) {
                  return e.getValue();
               }
            }
         }

         return null;
      }
   }

   private static Map<String, String> stringMap(Object o) {
      Map<String, String> out = new LinkedHashMap<>();
      if (o instanceof Map<?, ?> m) {
         m.forEach((k, v) -> {
            if (k != null && v != null) {
               out.put(String.valueOf(k), String.valueOf(v));
            }
         });
         return out;
      } else {
         return out;
      }
   }

   private void applyTarget(NormalizedFindingDto.NormalizedFindingDtoBuilder builder, Map<String, Object> custom, String target, Object value) {
      if (value instanceof Collection<?> col && !isScalarTarget(target)) {
         custom.put(target, new ArrayList<>(col));
      } else {
         if (value instanceof Collection<?> col && isScalarTarget(target)) {
            List<Object> list = new ArrayList<>((Collection<? extends Object>)col);
            if (list.isEmpty()) {
               return;
            }

            value = list.size() == 1 ? list.get(0) : String.join(",", list.stream().map(String::valueOf).toList());
         }

         switch (target) {
            case "externalId":
               builder.externalId(String.valueOf(value));
               break;
            case "title":
               builder.title(String.valueOf(value));
               break;
            case "severityLevel":
               builder.severityLevel(String.valueOf(value));
               break;
            case "vendorVulnId":
               builder.vendorVulnId(String.valueOf(value));
               break;
            case "location":
               builder.location(String.valueOf(value));
               break;
            case "vulnType":
               builder.vulnType(String.valueOf(value));
               break;
            case "sourceTypeCode":
               builder.sourceTypeCode(String.valueOf(value));
               break;
            case "cveId":
               builder.cveId(String.valueOf(value));
               break;
            case "fingerprint":
               builder.fingerprint(String.valueOf(value));
               break;
            case "projectAssetId":
               builder.projectAssetId(toLong(value));
               break;
            case "appSystemId":
               builder.appSystemId(toLong(value));
               break;
            case "appSubsystemId":
               builder.appSubsystemId(toLong(value));
               break;
            case "description":
               builder.description(String.valueOf(value));
               break;
            case "remediation":
               builder.remediation(String.valueOf(value));
               break;
            case "cweId":
               builder.cweId(String.valueOf(value));
               break;
            case "cvssScore":
               builder.cvssScore(toDecimal(value));
               break;
            case "componentName":
               builder.componentName(String.valueOf(value));
               break;
            case "affectedVersionRange":
               builder.affectedVersionRange(String.valueOf(value));
               break;
            case "fixedVersion":
               builder.fixedVersion(String.valueOf(value));
               break;
            case "ghsaId":
               builder.ghsaId(String.valueOf(value));
               break;
            case "affectedComponent":
               builder.affectedComponent(String.valueOf(value));
               break;
            case "customFields":
               if (value instanceof Map<?, ?> m) {
                  m.forEach((k, v) -> custom.put(String.valueOf(k), v));
               }
               break;
            default:
               custom.put(target, value);
         }
      }
   }

   private static boolean isScalarTarget(String target) {
      return switch (target) {
         case "externalId", "title", "severityLevel", "vendorVulnId", "location", "vulnType", "sourceTypeCode", "cveId", "fingerprint", "projectAssetId", "appSystemId", "appSubsystemId", "description", "remediation", "cweId", "cvssScore", "componentName", "affectedVersionRange", "fixedVersion", "ghsaId", "affectedComponent" -> true;
         default -> false;
      };
   }

   private static BigDecimal toDecimal(Object value) {
      if (value instanceof BigDecimal d) {
         return d;
      } else {
         return value instanceof Number n ? BigDecimal.valueOf(n.doubleValue()) : new BigDecimal(String.valueOf(value).trim());
      }
   }

   private static Long toLong(Object value) {
      return value instanceof Number n ? n.longValue() : Long.parseLong(String.valueOf(value).trim());
   }

   private static boolean isBlank(Object o) {
      if (o == null) {
         return true;
      } else if (o instanceof Collection<?> c) {
         return c.isEmpty();
      } else {
         return o instanceof Map<?, ?> m ? m.isEmpty() : String.valueOf(o).isBlank();
      }
   }

   private static boolean bool(Object o, boolean def) {
      if (o == null) {
         return def;
      } else {
         return o instanceof Boolean b ? b : "true".equalsIgnoreCase(String.valueOf(o));
      }
   }

   private static String scriptConfigScript(Map<String, Object> cfg) {
      if (cfg == null) return null;
      Object s = cfg.get("script");
      return s == null ? (cfg.get("code") == null ? null : String.valueOf(cfg.get("code"))) : String.valueOf(s);
   }

   private static String str(Object o) {
      if (o == null) {
         return null;
      } else {
         String s = String.valueOf(o).trim();
         return s.isEmpty() ? null : s;
      }
   }

   @Generated
   public CleansingService(final MappingRuleRepository mappingRuleRepository, final JsScriptRunner scriptRunner) {
      this.mappingRuleRepository = mappingRuleRepository;
      this.scriptRunner = scriptRunner;
   }
}
