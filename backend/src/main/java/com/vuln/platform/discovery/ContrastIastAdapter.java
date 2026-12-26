package com.vuln.platform.discovery;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vuln.platform.domain.ToolInstance;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import lombok.Generated;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClient.Builder;
import org.springframework.web.server.ResponseStatusException;

@Component
public class ContrastIastAdapter implements ToolAdapter {
   private final Builder restClientBuilder;
   private final ObjectMapper objectMapper;

   @Override
   public String adapterCode() {
      return "contrast-iast";
   }

   @Override
   public String supportedSourceType() {
      return "IAST";
   }

   @Override
   public void validateConnection(ToolInstance instance) {
      Map<String, Object> auth = auth(instance);
      String apiKey = str(auth.get("apiKey"));
      String orgId = str(auth.get("orgId"));
      String serviceKey = str(auth.get("serviceKey"));
      if (apiKey != null && orgId != null) {
         try {
            this.client(instance, apiKey, serviceKey)
               .get()
               .uri("/Contrast/api/ng/{org}/applications?limit=1", new Object[]{orgId})
               .retrieve()
               .toBodilessEntity();
         } catch (RestClientException var7) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "IAST 连接失败: " + var7.getMessage());
         }
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "IAST 需配置 apiKey 与 orgId");
      }
   }

   @Override
   public ToolAdapter.PullResult pull(ToolInstance instance, List<Map<String, Object>> suppliedPayloads) {
      if (suppliedPayloads != null && !suppliedPayloads.isEmpty()) {
         return new ToolAdapter.PullResult(this.normalizeList(suppliedPayloads), null);
      } else {
         Map<String, Object> auth = auth(instance);
         String orgId = str(auth.get("orgId"));
         String appId = str(auth.get("appId"));
         if (appId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "auth_config.appId 必填");
         } else {
            String apiKey = str(auth.get("apiKey"));
            String serviceKey = str(auth.get("serviceKey"));
            List<Map<String, Object>> all = new ArrayList<>();

            try {
               Map<?, ?> body = (Map<?, ?>)this.client(instance, apiKey, serviceKey)
                  .get()
                  .uri("/Contrast/api/ng/{org}/traces/{app}/filter?limit=200", new Object[]{orgId, appId})
                  .retrieve()
                  .body(Map.class);
               Object traces = body == null ? null : body.get("traces");
               if (traces instanceof List) {
                  for (Object row : (List)traces) {
                     if (row instanceof Map<?, ?> t) {
                        all.add(this.normalizeTrace(t));
                     }
                  }
               }
            } catch (RestClientException var15) {
               throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "IAST 拉取失败: " + var15.getMessage());
            }

            return new ToolAdapter.PullResult(all, null);
         }
      }
   }

   @Override
   public ToolAdapter.PullResult parseWebhook(ToolInstance instance, Map<String, String> headers, byte[] body) {
      this.verifySignature(instance, headers, body);

      try {
         JsonNode root = this.objectMapper.readTree(body);
         List<Map<String, Object>> out = new ArrayList<>();
         if (root.has("traces") && root.get("traces").isArray()) {
            for (JsonNode n : root.get("traces")) {
               Map<String, Object> map = (Map<String, Object>)this.objectMapper.convertValue(n, Map.class);
               out.add(this.normalizeTrace(map));
            }
         } else if (root.isArray()) {
            for (JsonNode n : root) {
               Map<String, Object> map = (Map<String, Object>)this.objectMapper.convertValue(n, Map.class);
               out.add(this.normalizeTrace(map));
            }
         } else {
            Map<String, Object> map = (Map<String, Object>)this.objectMapper.convertValue(root, Map.class);
            out.add(this.normalizeTrace(map));
         }

         return new ToolAdapter.PullResult(out, null);
      } catch (ResponseStatusException var9) {
         throw var9;
      } catch (Exception var10) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "IAST Webhook 解析失败: " + var10.getMessage());
      }
   }

   private void verifySignature(ToolInstance instance, Map<String, String> headers, byte[] body) {
      Map<String, Object> auth = auth(instance);
      String secret = str(auth.get("webhookSecret"));
      if (secret != null && !secret.isBlank()) {
         String sig = headers.getOrDefault("x-contrast-signature", headers.getOrDefault("X-Signature", headers.getOrDefault("x-signature", "")));
         if (sig != null && !sig.isBlank()) {
            try {
               Mac mac = Mac.getInstance("HmacSHA256");
               mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
               String expect = HexFormat.of().formatHex(mac.doFinal(body));
               String got = sig.startsWith("sha256=") ? sig.substring(7) : sig;
               if (!expect.equalsIgnoreCase(got)) {
                  throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Webhook 签名校验失败");
               }
            } catch (ResponseStatusException var10) {
               throw var10;
            } catch (Exception var11) {
               throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "签名校验异常");
            }
         } else {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "缺少 Webhook 签名");
         }
      }
   }

   private Map<String, Object> normalizeTrace(Map<?, ?> t) {
      Map<String, Object> m = new LinkedHashMap<>();
      String uuid = str(t.get("uuid"));
      if (uuid == null) {
         uuid = str(t.get("hash"));
      }

      if (uuid == null) {
         uuid = str(t.get("id"));
      }

      m.put("key", uuid != null ? uuid : "iast-" + System.nanoTime());
      m.put("message", firstNonBlank(str(t.get("title")), str(t.get("ruleName")), "IAST finding"));
      m.put("severity", mapSeverity(str(t.get("severity"))));
      m.put("rule", firstNonBlank(str(t.get("ruleName")), str(t.get("category"))));
      if (t.get("events") instanceof List<?> list && !list.isEmpty() && list.get(0) instanceof Map<?, ?> ev) {
         String file = str(ev.get("file"));
         Object line = ev.get("line");
         if (file != null) {
            m.put("component", line != null ? file + ":" + line : file);
         }
      } else if (str(t.get("fileName")) != null) {
         m.put("component", str(t.get("fileName")));
      }

      m.put("type", "VULNERABILITY");
      return m;
   }

   private List<Map<String, Object>> normalizeList(List<Map<String, Object>> raw) {
      List<Map<String, Object>> out = new ArrayList<>();

      for (Map<String, Object> m : raw) {
         out.add(this.normalizeTrace(m));
      }

      return out;
   }

   static String mapSeverity(String s) {
      if (s == null) {
         return "MEDIUM";
      } else {
         String var1 = s.trim().toLowerCase(Locale.ROOT);

         return switch (var1) {
            case "critical" -> "CRITICAL";
            case "high" -> "HIGH";
            case "medium" -> "MEDIUM";
            case "low", "note" -> "LOW";
            default -> s.trim().toUpperCase(Locale.ROOT);
         };
      }
   }

   private RestClient client(ToolInstance instance, String apiKey, String serviceKey) {
      Builder b = this.restClientBuilder
         .baseUrl(requireBase(instance))
         .defaultHeader("Accept", new String[]{"application/json"})
         .defaultHeader("Authorization", new String[]{apiKey});
      if (serviceKey != null) {
         b = b.defaultHeader("API-Key", new String[]{serviceKey});
      }

      return b.build();
   }

   private static String requireBase(ToolInstance instance) {
      if (instance.getBaseUrl() != null && !instance.getBaseUrl().isBlank()) {
         return instance.getBaseUrl().replaceAll("/+$", "");
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "IAST baseUrl required");
      }
   }

   private static Map<String, Object> auth(ToolInstance instance) {
      return instance.getAuthConfig() == null ? Map.of() : instance.getAuthConfig();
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
   public ContrastIastAdapter(final Builder restClientBuilder, final ObjectMapper objectMapper) {
      this.restClientBuilder = restClientBuilder;
      this.objectMapper = objectMapper;
   }
}
