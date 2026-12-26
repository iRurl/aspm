package com.vuln.platform.discovery;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vuln.platform.domain.ToolInstance;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.Generated;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class TrivyScaAdapter implements ToolAdapter {
   private final ObjectMapper objectMapper;
   private final SarifParser sarifParser;

   @Override
   public String adapterCode() {
      return "trivy-sca";
   }

   @Override
   public String supportedSourceType() {
      return "SCA";
   }

   @Override
   public void validateConnection(ToolInstance instance) {
   }

   @Override
   public ToolAdapter.PullResult pull(ToolInstance instance, List<Map<String, Object>> suppliedPayloads) {
      if (suppliedPayloads != null && !suppliedPayloads.isEmpty()) {
         return new ToolAdapter.PullResult(new ArrayList<>(suppliedPayloads), null);
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "SCA 适配器请使用文件导入或 Open API 推送");
      }
   }

   @Override
   public ToolAdapter.PullResult parseFile(ToolInstance instance, byte[] content, String formatHint) {
      String head = new String(content, 0, Math.min(content.length, 80), StandardCharsets.UTF_8);
      if (head.contains("\"runs\"") || formatHint != null && formatHint.toLowerCase(Locale.ROOT).contains("sarif")) {
         List<Map<String, Object>> sarif = this.sarifParser.parse(content);

         for (Map<String, Object> m : sarif) {
            m.putIfAbsent("type", "SCA");
         }

         return new ToolAdapter.PullResult(sarif, null);
      } else {
         try {
            JsonNode root = this.objectMapper.readTree(content);
            List<Map<String, Object>> out = new ArrayList<>();
            JsonNode results = root.path("Results");
            if (results.isArray()) {
               for (JsonNode res : results) {
                  String target = text(res, "Target");
                  JsonNode vulns = res.path("Vulnerabilities");
                  if (vulns.isArray()) {
                     for (JsonNode v : vulns) {
                        out.add(this.fromTrivy(target, v));
                     }
                  }
               }
            } else {
               if (!root.path("dependencies").isArray()) {
                  throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "无法识别的 SCA 报告格式（支持 Trivy JSON / Dependency-Check / SARIF）");
               }

               for (JsonNode dep : root.path("dependencies")) {
                  JsonNode vulns = dep.path("vulnerabilities");
                  if (vulns.isArray()) {
                     String pkg = text(dep, "fileName");

                     for (JsonNode v : vulns) {
                        out.add(this.fromDependencyCheck(pkg, v));
                     }
                  }
               }
            }

            return new ToolAdapter.PullResult(out, null);
         } catch (ResponseStatusException var14) {
            throw var14;
         } catch (Exception var15) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "SCA 报告解析失败: " + var15.getMessage());
         }
      }
   }

   private Map<String, Object> fromTrivy(String target, JsonNode v) {
      Map<String, Object> m = new LinkedHashMap<>();
      String vulnId = text(v, "VulnerabilityID");
      String pkg = text(v, "PkgName");
      m.put("key", (pkg != null ? pkg : "pkg") + ":" + (vulnId != null ? vulnId : text(v, "Title")));
      m.put("message", first(text(v, "Title"), vulnId, "SCA vulnerability"));
      m.put("severity", mapSev(text(v, "Severity")));
      m.put("rule", vulnId);
      m.put("cveId", vulnId != null && vulnId.startsWith("CVE-") ? vulnId : null);
      m.put("component", target);
      m.put("componentName", pkg);
      m.put("affectedVersionRange", text(v, "InstalledVersion"));
      m.put("fixedVersion", text(v, "FixedVersion"));
      m.put("type", "SCA");
      return m;
   }

   private Map<String, Object> fromDependencyCheck(String pkg, JsonNode v) {
      Map<String, Object> m = new LinkedHashMap<>();
      String name = text(v, "name");
      m.put("key", (pkg != null ? pkg : "dep") + ":" + name);
      m.put("message", first(text(v, "description"), name, "Dependency vulnerability"));
      m.put("severity", mapSev(text(v, "severity")));
      m.put("rule", name);
      m.put("cveId", name != null && name.startsWith("CVE-") ? name : null);
      m.put("component", pkg);
      m.put("componentName", pkg);
      m.put("type", "SCA");
      return m;
   }

   static String mapSev(String s) {
      if (s == null) {
         return "MEDIUM";
      } else {
         String var1 = s.trim().toUpperCase(Locale.ROOT);

         return switch (var1) {
            case "CRITICAL" -> "CRITICAL";
            case "HIGH" -> "HIGH";
            case "MEDIUM", "MODERATE" -> "MEDIUM";
            case "LOW", "UNKNOWN" -> "LOW";
            default -> s.trim().toUpperCase(Locale.ROOT);
         };
      }
   }

   private static String text(JsonNode n, String field) {
      if (n != null && n.has(field) && !n.get(field).isNull()) {
         String s = n.get(field).asText();
         return s != null && !s.isBlank() ? s.trim() : null;
      } else {
         return null;
      }
   }

   private static String first(String... vals) {
      for (String v : vals) {
         if (v != null && !v.isBlank()) {
            return v;
         }
      }

      return null;
   }

   @Generated
   public TrivyScaAdapter(final ObjectMapper objectMapper, final SarifParser sarifParser) {
      this.objectMapper = objectMapper;
      this.sarifParser = sarifParser;
   }
}
