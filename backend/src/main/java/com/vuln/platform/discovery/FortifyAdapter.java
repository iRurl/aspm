package com.vuln.platform.discovery;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vuln.platform.domain.ToolInstance;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.Generated;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClient.Builder;
import org.springframework.web.server.ResponseStatusException;

@Component
public class FortifyAdapter implements ToolAdapter {
   private final Builder restClientBuilder;
   private final ObjectMapper objectMapper;
   private final SarifParser sarifParser;

   @Override
   public String adapterCode() {
      return "fortify";
   }

   @Override
   public void validateConnection(ToolInstance instance) {
      String base = requireUrl(instance);

      try {
         this.client(instance).get().uri("/api/v1/projects?limit=1", new Object[0]).retrieve().toBodilessEntity();
      } catch (RestClientException var4) {
         throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Fortify SSC 连接失败: " + var4.getMessage());
      }
   }

   @Override
   public ToolAdapter.PullResult pull(ToolInstance instance, List<Map<String, Object>> suppliedPayloads) {
      if (suppliedPayloads != null && !suppliedPayloads.isEmpty()) {
          return new ToolAdapter.PullResult(this.normalizeList(suppliedPayloads), null);
      }
      Map<String, Object> auth = FortifyAdapter.auth(instance);
      List<String> versionIds = FortifyAdapter.stringList(auth.get("projectVersionIds"));
      if (versionIds.isEmpty()) {
          throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "auth_config.projectVersionIds \u5fc5\u586b");
      }
      ArrayList<Map<String, Object>> all = new ArrayList<Map<String, Object>>();
      RestClient client = this.client(instance);
      block2: for (String versionId : versionIds) {
          List list;
          int start = 0;
          int limit = 200;
          do {
              Object data;
              Map body;
              try {
                  body = (Map)client.get().uri("/api/v1/projectVersions/{id}/issues?start={start}&limit={limit}", new Object[]{versionId, start, limit}).retrieve().body(Map.class);
              }
              catch (RestClientException e) {
                  throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Fortify \u62c9\u53d6\u5931\u8d25: " + e.getMessage());
              }
              if (body == null || !((data = body.get("data")) instanceof List) || (list = (List)data).isEmpty()) continue block2;
              for (Object row : list) {
                  if (!(row instanceof Map)) continue;
                  Map issue = (Map)row;
                  all.add(this.normalizeIssue(versionId, issue));
              }
          } while (list.size() >= limit && (start += limit) <= 50000);
      }
      return new ToolAdapter.PullResult(all, null);
   }

   @Override
   public ToolAdapter.PullResult parseFile(ToolInstance instance, byte[] content, String formatHint) {
      String hint = formatHint == null ? "" : formatHint.toLowerCase(Locale.ROOT);
      if (!hint.contains("sarif") && !looksLikeSarif(content)) {
         try {
            JsonNode root = this.objectMapper.readTree(content);
            List<Map<String, Object>> out = new ArrayList<>();
            JsonNode arr = root.isArray() ? root : root.path("data");
            if (!arr.isArray()) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Fortify 文件需为 Issue JSON 数组或 SARIF");
            }
            for (JsonNode n : arr) {
               Map<String, Object> map = (Map<String, Object>)this.objectMapper.convertValue(n, Map.class);
               out.add(this.normalizeIssue("file", map));
            }
            return new ToolAdapter.PullResult(out, null);
         } catch (ResponseStatusException e) {
            throw e;
         } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Fortify 文件解析失败: " + e.getMessage());
         }
      }
      return new ToolAdapter.PullResult(this.sarifParser.parse(content), null);
   }

   private Map<String, Object> normalizeIssue(String versionId, Map<?, ?> issue) {
      Map<String, Object> m = new LinkedHashMap<>();
      String id = str(issue.get("id"));
      if (id == null) {
         id = str(issue.get("issueInstanceId"));
      }

      m.put("key", versionId + ":" + id);
      m.put("message", firstNonBlank(str(issue.get("fullFileName")), str(issue.get("displayName")), str(issue.get("issueName")), "Fortify issue"));
      if (str(issue.get("issueName")) != null) {
         m.put("message", str(issue.get("issueName")));
      }

      m.put("severity", mapPriority(str(issue.get("friority")) != null ? str(issue.get("friority")) : str(issue.get("priority"))));
      m.put("rule", firstNonBlank(str(issue.get("checkerName")), str(issue.get("issueName"))));
      String file = str(issue.get("fullFileName"));
      Object line = issue.get("lineNumber");
      if (file != null && line != null) {
         m.put("component", file + ":" + line);
      } else if (file != null) {
         m.put("component", file);
      }

      m.put("type", "VULNERABILITY");
      return m;
   }

   private List<Map<String, Object>> normalizeList(List<Map<String, Object>> raw) {
      List<Map<String, Object>> out = new ArrayList<>();

      for (Map<String, Object> m : raw) {
         out.add(this.normalizeIssue("supplied", m));
      }

      return out;
   }

   static String mapPriority(String p) {
      if (p == null) {
         return "MEDIUM";
      } else {
         String var1 = p.trim().toLowerCase(Locale.ROOT);

         return switch (var1) {
            case "critical" -> "CRITICAL";
            case "high" -> "HIGH";
            case "medium" -> "MEDIUM";
            case "low" -> "LOW";
            default -> p.trim().toUpperCase(Locale.ROOT);
         };
      }
   }

   private RestClient client(ToolInstance instance) {
      Map<String, Object> auth = auth(instance);
      String user = str(auth.get("username"));
      String pass = str(auth.get("password"));
      String basic = Base64.getEncoder().encodeToString(((user == null ? "" : user) + ":" + (pass == null ? "" : pass)).getBytes(StandardCharsets.UTF_8));
      return this.restClientBuilder
         .baseUrl(requireUrl(instance))
         .defaultHeader("Accept", new String[]{"application/json"})
         .defaultHeader("Authorization", new String[]{"Basic " + basic})
         .build();
   }

   private static String requireUrl(ToolInstance instance) {
      String url = instance.getBaseUrl();
      if (url == null || url.isBlank()) {
         Map<String, Object> auth = instance.getAuthConfig();
         if (auth != null && auth.get("sscUrl") != null) {
            url = String.valueOf(auth.get("sscUrl"));
         }
      }

      if (url != null && !url.isBlank()) {
         return url.replaceAll("/+$", "");
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Fortify sscUrl/baseUrl required");
      }
   }

   private static Map<String, Object> auth(ToolInstance instance) {
      return instance.getAuthConfig() == null ? Map.of() : instance.getAuthConfig();
   }

   private static boolean looksLikeSarif(byte[] content) {
      String head = new String(content, 0, Math.min(content.length, 64), StandardCharsets.UTF_8).trim();
      return head.startsWith("{") && head.contains("\"runs\"");
   }

   private static String str(Object o) {
      if (o == null) {
         return null;
      } else {
         String s = String.valueOf(o).trim();
         return s.isEmpty() ? null : s;
      }
   }

   private static String firstNonBlank(String... vals) {
      for (String v : vals) {
         if (v != null && !v.isBlank()) {
            return v;
         }
      }

      return null;
   }

   private static List<String> stringList(Object o) {
      if (o == null) {
         return List.of();
      } else if (o instanceof List<?> list) {
         List<String> out = new ArrayList<>();

         for (Object x : list) {
            if (x != null && !String.valueOf(x).isBlank()) {
               out.add(String.valueOf(x).trim());
            }
         }

         return out;
      } else {
         String s = String.valueOf(o).trim();
         return s.isEmpty() ? List.of() : List.of(s.split("\\s*,\\s*"));
      }
   }

   @Generated
   public FortifyAdapter(final Builder restClientBuilder, final ObjectMapper objectMapper, final SarifParser sarifParser) {
      this.restClientBuilder = restClientBuilder;
      this.objectMapper = objectMapper;
      this.sarifParser = sarifParser;
   }
}
