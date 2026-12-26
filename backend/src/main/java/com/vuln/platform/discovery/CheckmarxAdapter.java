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
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClient.Builder;
import org.springframework.web.client.RestClient.RequestBodySpec;
import org.springframework.web.server.ResponseStatusException;

@Component
public class CheckmarxAdapter implements ToolAdapter {
   private final Builder restClientBuilder;
   private final ObjectMapper objectMapper;
   private final SarifParser sarifParser;

   @Override
   public String adapterCode() {
      return "checkmarx";
   }

   @Override
   public void validateConnection(ToolInstance instance) {
      this.obtainToken(instance);
   }

   @Override
   public ToolAdapter.PullResult pull(ToolInstance instance, List<Map<String, Object>> suppliedPayloads) {
      if (suppliedPayloads != null && !suppliedPayloads.isEmpty()) {
         return new ToolAdapter.PullResult(this.normalizeList(suppliedPayloads), null);
      } else {
         Map<String, Object> auth = auth(instance);
         String scanId = str(auth.get("scanId"));
         String projectId = firstProjectId(auth);
         if (scanId != null && !scanId.isBlank()) {
            String token = this.obtainToken(instance);
            String base = requireBase(instance);
            String apiVer = str(auth.get("apiVersion"));
            List<Map<String, Object>> all = new ArrayList<>();

            try {
               if (apiVer != null && apiVer.toLowerCase(Locale.ROOT).contains("cxone")) {
                  Map<?, ?> body = (Map<?, ?>)this.restClientBuilder
                     .baseUrl(base)
                     .defaultHeader("Authorization", new String[]{"Bearer " + token})
                     .defaultHeader("Accept", new String[]{"application/json"})
                     .build()
                     .get()
                     .uri("/api/results/?scan-id={scanId}&limit=1000", new Object[]{scanId})
                     .retrieve()
                     .body(Map.class);
                  Object results = body == null ? null : body.get("results");
                  if (results instanceof List) {
                     for (Object row : (List)results) {
                        if (row instanceof Map<?, ?> r) {
                           all.add(this.normalizeCxOne(projectId, scanId, r));
                        }
                     }
                  }
               } else {
                  Map<?, ?> body = (Map<?, ?>)this.restClientBuilder
                     .baseUrl(base)
                     .defaultHeader("Authorization", new String[]{"Bearer " + token})
                     .defaultHeader("Accept", new String[]{"application/json"})
                     .build()
                     .get()
                     .uri("/cxrestapi/sast/results?scanId={scanId}&limit=1000", new Object[]{scanId})
                     .retrieve()
                     .body(Map.class);
                  Object value = body == null ? null : (body.containsKey("value") ? body.get("value") : body.get("results"));
                  if (value instanceof List) {
                     for (Object rowx : (List)value) {
                        if (rowx instanceof Map<?, ?> r) {
                           all.add(this.normalizeClassic(projectId, scanId, r));
                        }
                     }
                  }
               }
            } catch (RestClientException var16) {
               throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Checkmarx 拉取失败: " + var16.getMessage());
            }

            return new ToolAdapter.PullResult(all, scanId);
         } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "auth_config.scanId 必填（或使用 FILE_IMPORT / Open API 推送）");
         }
      }
   }

   @Override
   public ToolAdapter.PullResult parseFile(ToolInstance instance, byte[] content, String formatHint) {
      String head = new String(content, 0, Math.min(content.length, 80), StandardCharsets.UTF_8);
      if (head.contains("\"runs\"")) {
         return new ToolAdapter.PullResult(this.sarifParser.parse(content), null);
      } else {
         try {
            JsonNode root = this.objectMapper.readTree(content);
            List<Map<String, Object>> out = new ArrayList<>();
            JsonNode arr = root.isArray() ? root : root.path("results");
            if (!arr.isArray()) {
               arr = root.path("value");
            }

            if (!arr.isArray()) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Checkmarx 文件需为 results JSON 或 SARIF");
            } else {
               for (JsonNode n : arr) {
                  Map<String, Object> map = (Map<String, Object>)this.objectMapper.convertValue(n, Map.class);
                  out.add(this.normalizeClassic("file", "file", map));
               }

               return new ToolAdapter.PullResult(out, null);
            }
         } catch (ResponseStatusException var11) {
            throw var11;
         } catch (Exception var12) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Checkmarx 文件解析失败: " + var12.getMessage());
         }
      }
   }

   private String obtainToken(ToolInstance instance) {
      Map<String, Object> auth = auth(instance);
      String existing = str(auth.get("accessToken"));
      if (existing != null) {
         return existing;
      } else {
         String base = requireBase(instance);
         String clientId = str(auth.get("clientId"));
         String clientSecret = str(auth.get("clientSecret"));
         String username = str(auth.get("username"));
         String password = str(auth.get("password"));

         try {
            if (clientId != null && clientSecret != null) {
               MultiValueMap<String, String> form = new LinkedMultiValueMap();
               form.add("grant_type", "client_credentials");
               form.add("client_id", clientId);
               form.add("client_secret", clientSecret);
               Map<?, ?> tokenResp = (Map<?, ?>)((RequestBodySpec)this.restClientBuilder
                     .baseUrl(base)
                     .build()
                     .post()
                     .uri("/identity/connect/token", new Object[0]))
                  .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                  .body(form)
                  .retrieve()
                  .body(Map.class);
               Object at = tokenResp == null ? null : tokenResp.get("access_token");
               if (at == null) {
                  throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Checkmarx OAuth 未返回 access_token");
               }

               return String.valueOf(at);
            }

            if (username != null && password != null) {
               MultiValueMap<String, String> form = new LinkedMultiValueMap();
               form.add("username", username);
               form.add("password", password);
               form.add("grant_type", "password");
               form.add("scope", "sast_rest_api");
               form.add("client_id", clientId != null ? clientId : "resource_owner_client");
               if (clientSecret != null) {
                  form.add("client_secret", clientSecret);
               }

               Map<?, ?> tokenResp = (Map<?, ?>)((RequestBodySpec)this.restClientBuilder
                     .baseUrl(base)
                     .build()
                     .post()
                     .uri("/cxrestapi/auth/identity/connect/token", new Object[0]))
                  .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                  .body(form)
                  .retrieve()
                  .body(Map.class);
               Object at = tokenResp == null ? null : tokenResp.get("access_token");
               if (at == null) {
                  throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Checkmarx 登录未返回 access_token");
               }

               return String.valueOf(at);
            }
         } catch (ResponseStatusException var12) {
            throw var12;
         } catch (RestClientException var13) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Checkmarx 认证失败: " + var13.getMessage());
         }

         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请配置 clientId/clientSecret 或 username/password，或 accessToken");
      }
   }

   private Map<String, Object> normalizeClassic(String projectId, String scanId, Map<?, ?> r) {
      Map<String, Object> m = new LinkedHashMap<>();
      String pathId = str(r.get("pathId"));
      String queryId = str(r.get("queryId"));
      String resultId = str(r.get("resultId"));
      String external = projectId
         + ":"
         + scanId
         + ":"
         + (pathId != null ? pathId : "0")
         + ":"
         + (queryId != null ? queryId : (resultId != null ? resultId : "x"));
      m.put("key", external);
      m.put("message", firstNonBlank(str(r.get("queryName")), str(r.get("name")), "Checkmarx finding"));
      m.put("severity", mapSeverity(str(r.get("severity"))));
      m.put("rule", firstNonBlank(str(r.get("queryName")), queryId));
      String file = str(r.get("fileName"));
      Object line = r.get("line");
      Object col = r.get("column");
      if (file != null) {
         String loc = file;
         if (line != null) {
            loc = file + ":" + line;
         }

         if (col != null) {
            loc = loc + ":" + col;
         }

         m.put("component", loc);
      }

      m.put("type", "VULNERABILITY");
      return m;
   }

   private Map<String, Object> normalizeCxOne(String projectId, String scanId, Map<?, ?> r) {
      Map<String, Object> m = new LinkedHashMap<>();
      String id = str(r.get("similarityId"));
      if (id == null) {
         id = str(r.get("id"));
      }

      m.put("key", projectId + ":" + scanId + ":" + id);
      m.put("message", firstNonBlank(str(r.get("queryName")), str(r.get("description")), "Checkmarx finding"));
      m.put("severity", mapSeverity(str(r.get("severity"))));
      m.put("rule", str(r.get("queryName")));
      if (r.get("nodes") instanceof List<?> list && !list.isEmpty() && list.get(0) instanceof Map<?, ?> node) {
         String file = str(node.get("fileName"));
         Object line = node.get("line");
         if (file != null) {
            m.put("component", line != null ? file + ":" + line : file);
         }
      }

      m.put("type", "VULNERABILITY");
      return m;
   }

   private List<Map<String, Object>> normalizeList(List<Map<String, Object>> raw) {
      List<Map<String, Object>> out = new ArrayList<>();

      for (Map<String, Object> m : raw) {
         out.add(this.normalizeClassic("supplied", "supplied", m));
      }

      return out;
   }

   static String mapSeverity(String s) {
      if (s == null) {
         return "MEDIUM";
      } else {
         String var1 = s.trim().toLowerCase(Locale.ROOT);

         return switch (var1) {
            case "critical", "high" -> s.trim().equalsIgnoreCase("critical") ? "CRITICAL" : "HIGH";
            case "medium" -> "MEDIUM";
            case "low", "information", "info" -> "LOW";
            default -> s.trim().toUpperCase(Locale.ROOT);
         };
      }
   }

   private static String requireBase(ToolInstance instance) {
      if (instance.getBaseUrl() != null && !instance.getBaseUrl().isBlank()) {
         return instance.getBaseUrl().replaceAll("/+$", "");
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Checkmarx baseUrl required");
      }
   }

   private static Map<String, Object> auth(ToolInstance instance) {
      return instance.getAuthConfig() == null ? Map.of() : instance.getAuthConfig();
   }

   private static String firstProjectId(Map<String, Object> auth) {
      if (auth.get("projectIds") instanceof List<?> list && !list.isEmpty()) {
         return String.valueOf(list.get(0));
      } else {
         String one = str(auth.get("projectId"));
         return one != null ? one : "0";
      }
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

   @Generated
   public CheckmarxAdapter(final Builder restClientBuilder, final ObjectMapper objectMapper, final SarifParser sarifParser) {
      this.restClientBuilder = restClientBuilder;
      this.objectMapper = objectMapper;
      this.sarifParser = sarifParser;
   }
}
