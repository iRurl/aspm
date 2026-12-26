package com.vuln.platform.discovery;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.Generated;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class SarifParser {
   private final ObjectMapper objectMapper;

   public List<Map<String, Object>> parse(byte[] content) {
      try {
         JsonNode root = this.objectMapper.readTree(content);
         List<Map<String, Object>> out = new ArrayList<>();
         JsonNode runs = root.path("runs");
         if (!runs.isArray()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "无效 SARIF：缺少 runs");
         } else {
            int runIdx = 0;

            for (JsonNode run : runs) {
               Map<String, String> ruleIndex = this.indexRules(run.path("tool").path("driver").path("rules"));
               JsonNode results = run.path("results");
               if (!results.isArray()) {
                  runIdx++;
               } else {
                  int i = 0;

                  for (JsonNode result : results) {
                     out.add(this.toPayload(runIdx, i, result, ruleIndex));
                     i++;
                  }

                  runIdx++;
               }
            }

            return out;
         }
      } catch (ResponseStatusException var13) {
         throw var13;
      } catch (Exception var14) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "SARIF 解析失败: " + var14.getMessage());
      }
   }

   private Map<String, String> indexRules(JsonNode rules) {
      Map<String, String> map = new LinkedHashMap<>();
      if (rules != null && rules.isArray()) {
         for (JsonNode rule : rules) {
            String id = text(rule, "id");
            if (id != null) {
               String name = text(rule.path("shortDescription"), "text");
               if (name == null) {
                  name = text(rule.path("fullDescription"), "text");
               }

               map.put(id, name != null ? name : id);
            }
         }

         return map;
      } else {
         return map;
      }
   }

   private Map<String, Object> toPayload(int runIdx, int idx, JsonNode result, Map<String, String> ruleIndex) {
      Map<String, Object> m = new LinkedHashMap<>();
      String ruleId = text(result, "ruleId");
      String guid = text(result, "guid");
      String fingerprint = firstFingerprint(result);
      String externalId = guid != null ? guid : (fingerprint != null ? fingerprint : "sarif-" + runIdx + "-" + idx + (ruleId != null ? "-" + ruleId : ""));
      m.put("key", externalId);
      m.put("externalId", externalId);
      String msg = text(result.path("message"), "text");
      if (msg == null && ruleId != null) {
         msg = ruleIndex.getOrDefault(ruleId, ruleId);
      }

      m.put("message", msg != null ? msg : "SARIF finding");
      m.put("title", m.get("message"));
      m.put("rule", ruleId);
      m.put("vendorVulnId", ruleId);
      m.put("severity", mapLevel(text(result, "level")));
      m.put("type", "VULNERABILITY");
      JsonNode loc = firstLocation(result);
      if (loc != null) {
         String uri = text(loc.path("physicalLocation").path("artifactLocation"), "uri");
         JsonNode region = loc.path("physicalLocation").path("region");
         Integer line = region.has("startLine") && region.get("startLine").canConvertToInt() ? region.get("startLine").asInt() : null;
         if (uri != null && line != null) {
            m.put("component", uri + ":" + line);
            m.put("location", uri + ":" + line);
         } else if (uri != null) {
            m.put("component", uri);
            m.put("location", uri);
         }
      }

      JsonNode props = result.path("properties");
      if (props.isObject()) {
         copyProp(props, m, "cve", "cveId");
         copyProp(props, m, "cveId", "cveId");
         copyProp(props, m, "ghsa", "ghsaId");
         copyProp(props, m, "packageName", "componentName");
         copyProp(props, m, "componentName", "componentName");
         copyProp(props, m, "affectedVersion", "affectedVersionRange");
         copyProp(props, m, "fixedVersion", "fixedVersion");
         copyProp(props, m, "purl", "purl");
      }

      if (fingerprint != null) {
         m.put("fingerprint", fingerprint);
      }

      return m;
   }

   private static void copyProp(JsonNode props, Map<String, Object> m, String from, String to) {
      if (props.has(from) && !props.get(from).isNull()) {
         m.put(to, props.get(from).asText());
      }
   }

   private static JsonNode firstLocation(JsonNode result) {
      JsonNode locs = result.path("locations");
      return locs.isArray() && !locs.isEmpty() ? locs.get(0) : null;
   }

   private static String firstFingerprint(JsonNode result) {
      JsonNode fps = result.path("fingerprints");
      if (fps.isObject()) {
         Iterator<String> names = fps.fieldNames();
         if (names.hasNext()) {
            return fps.get(names.next()).asText();
         }
      }

      JsonNode partial = result.path("partialFingerprints");
      if (partial.isObject()) {
         Iterator<String> names = partial.fieldNames();
         if (names.hasNext()) {
            return partial.get(names.next()).asText();
         }
      }

      return null;
   }

   static String mapLevel(String level) {
      if (level != null && !level.isBlank()) {
         String var1 = level.trim().toLowerCase(Locale.ROOT);

         return switch (var1) {
            case "error", "critical" -> "CRITICAL";
            case "high" -> "HIGH";
            case "warning", "medium", "moderate" -> "MEDIUM";
            case "note", "none", "low", "info" -> "LOW";
            default -> level.trim().toUpperCase(Locale.ROOT);
         };
      } else {
         return "MEDIUM";
      }
   }

   private static String text(JsonNode node, String field) {
      if (node != null && !node.isMissingNode() && node.has(field) && !node.get(field).isNull()) {
         String s = node.get(field).asText();
         return s != null && !s.isBlank() ? s.trim() : null;
      } else {
         return null;
      }
   }

   @Generated
   public SarifParser(final ObjectMapper objectMapper) {
      this.objectMapper = objectMapper;
   }
}
