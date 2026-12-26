package com.vuln.platform.service.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpClient.Version;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpRequest.Builder;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Map.Entry;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class LlmClient {
   @Generated
   private static final Logger log = LoggerFactory.getLogger(LlmClient.class);
   public static final String AUTH_BEARER = "BEARER";
   public static final String AUTH_API_KEY = "API_KEY";
   private static final Pattern LOOSE_KEY = Pattern.compile(
      "[\"'「]?(summary|risk|howToFix|falsePositiveHint|remediationDraft|regNo|title|agency|sourceType|docNo|noticeName|issuedAt|cveId|cnvdId|cnnvdId|vendorVulnId|severity|vulnType|affectedComponent|affectedVersionRange|investigateDeadline|fixDeadline|applyYear|batchLabel|investigateScope|remediationReq|referenceUrl)[\"'」]?\\s*[：:]",
      2
   );
   private final ObjectMapper objectMapper;
   @Value("${vuln.ai.timeout-seconds:60}")
   private int timeoutSeconds;
   private final HttpClient httpClient = HttpClient.newBuilder().version(Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(15L)).build();

   public LlmClient.ChatOutcome chatJson(LlmClient.Endpoint ep, String system, String user) {
      return this.chatJson(ep, system, user, 2200);
   }

   public LlmClient.ChatOutcome chatJson(LlmClient.Endpoint ep, String system, String user, int maxTokens) {
      LlmClient.ChatOutcome raw = this.chat(ep, system, user, maxTokens, false);
      if (!raw.ok()) {
         return raw;
      } else {
         try {
            return new LlmClient.ChatOutcome(true, this.parseJsonObject(raw.content()), raw.content(), null, raw.httpStatus(), raw.endpoint());
         } catch (Exception var7) {
            return LlmClient.ChatOutcome.fail("模型未返回 JSON：" + clip(raw.content(), 180), raw.httpStatus(), raw.endpoint());
         }
      }
   }

   public LlmClient.ChatOutcome ping(LlmClient.Endpoint ep) {
      return this.chat(ep, "You are a connectivity probe. Reply with the single word pong.", "ping", 16, true);
   }

   public LlmClient.ChatOutcome chat(LlmClient.Endpoint ep, String system, String user, int maxTokens, boolean allowPlain) {
      if (ep != null && ep.ready()) {
         String url = completionsUrl(ep.baseUrl());

         try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("model", ep.model().trim());
            payload.put("temperature", allowPlain ? 0.0 : 0.2);
            payload.put("max_tokens", Math.max(16, Math.min(maxTokens, 4096)));
            payload.put("messages", List.of(Map.of("role", "system", "content", system), Map.of("role", "user", "content", user)));
            String body = this.objectMapper.writeValueAsString(payload);
            int timeout = Math.max(10, Math.min(this.timeoutSeconds, 180));
            Builder builder = HttpRequest.newBuilder(URI.create(url))
               .timeout(Duration.ofSeconds(timeout))
               .header("Content-Type", "application/json; charset=UTF-8")
               .header("Accept", "application/json");
            this.applyAuth(builder, ep);
            applyExtraHeaders(builder, ep.extraHeaders());
            HttpRequest request = builder.POST(BodyPublishers.ofString(body, StandardCharsets.UTF_8)).build();
            HttpResponse<String> response = this.httpClient.send(request, BodyHandlers.ofString(StandardCharsets.UTF_8));
            int status = response.statusCode();
            String respBody = response.body() == null ? "" : response.body();
            if (status >= 200 && status < 300) {
               JsonNode root = this.objectMapper.readTree(respBody);
               String content = extractContent(root);
               if (content.isBlank()) {
                  String err = root.path("error").path("message").asText("");
                  if (err.isBlank()) {
                     err = "网关返回空内容";
                  }

                  return LlmClient.ChatOutcome.fail(err, status, url);
               } else {
                  return allowPlain
                     ? new LlmClient.ChatOutcome(true, root, content, null, status, url)
                     : new LlmClient.ChatOutcome(true, root, content, null, status, url);
               }
            } else {
               log.warn("LLM HTTP {} from {}: {}", new Object[]{status, url, clip(respBody, 240)});
               return LlmClient.ChatOutcome.fail(httpError(status, respBody), status, url);
            }
         } catch (IllegalArgumentException var18) {
            return LlmClient.ChatOutcome.fail("接口地址无效：" + var18.getMessage(), 0, url);
         } catch (InterruptedException var19) {
            Thread.currentThread().interrupt();
            return LlmClient.ChatOutcome.fail("调用被中断", 0, url);
         } catch (Exception var20) {
            log.warn("LLM call failed: {}", var20.toString());
            return LlmClient.ChatOutcome.fail(networkError(var20), 0, url);
         }
      } else {
         return LlmClient.ChatOutcome.fail("未配置接口地址、模型和 API Key", 0, "");
      }
   }

   static String completionsUrl(String baseUrl) {
      String raw = baseUrl == null ? "" : baseUrl.trim();
      String query = "";
      int q = raw.indexOf(63);
      if (q >= 0) {
         query = raw.substring(q);
         raw = raw.substring(0, q);
      }

      while (raw.endsWith("/")) {
         raw = raw.substring(0, raw.length() - 1);
      }

      if (raw.contains("/chat/completions")) {
         return raw + query;
      } else {
         String path = pathOf(raw);
         String last = lastSegment(path);
         if (last.matches("v\\d+")) {
            return raw + "/chat/completions" + query;
         } else {
            return !path.isEmpty() && !"/".equals(path) ? raw + "/chat/completions" + query : raw + "/v1/chat/completions" + query;
         }
      }
   }

   JsonNode parseJsonObject(String content) throws Exception {
      return parseJsonObject(content, this.objectMapper);
   }

   static JsonNode parseJsonObject(String content, ObjectMapper mapper) throws Exception {
      String raw = unwrapFence(content);
      Exception last = null;

      for (String candidate : jsonCandidates(raw)) {
         try {
            JsonNode node = mapper.readTree(candidate);
            if (node != null && node.isObject()) {
               return node;
            }

            if (node != null && node.isArray()) {
               ObjectNode wrap = mapper.createObjectNode();
               wrap.set("items", node);
               return wrap;
            }
         } catch (Exception var8) {
            last = var8;
         }
      }

      Map<String, String> loose = extractLooseFields(raw);
      if (!loose.isEmpty()) {
         return mapper.valueToTree(loose);
      } else if (last != null) {
         throw last;
      } else {
         throw new IllegalArgumentException("empty json");
      }
   }

   static String unwrapFence(String content) {
      String s = content == null ? "" : content.trim();
      if (s.startsWith("```")) {
         int nl = s.indexOf(10);
         int fence = s.lastIndexOf("```");
         if (nl > 0 && fence > nl) {
            s = s.substring(nl + 1, fence).trim();
         } else if (s.startsWith("```json")) {
            s = s.substring(7).trim();
         }
      }

      return s;
   }

   static List<String> jsonCandidates(String raw) {
      List<String> out = new ArrayList<>();
      String isolated = isolateObject(raw);
      out.add(isolated);
      String escaped = escapeRawControlsInStrings(isolated);
      if (!escaped.equals(isolated)) {
         out.add(escaped);
      }

      String noTrail = escaped.replaceAll(",\\s*([}\\]])", "$1");
      if (!noTrail.equals(escaped)) {
         out.add(noTrail);
      }

      return out;
   }

   static String isolateObject(String s) {
      if (s == null) {
         return "";
      } else {
         String t = s.trim();
         if (t.startsWith("[")) {
            int end = t.lastIndexOf(93);
            if (end > 0) {
               return t.substring(0, end + 1);
            }
         }

         int start = t.indexOf(123);
         int end = t.lastIndexOf(125);
         if (start >= 0 && end > start) {
            return t.substring(start, end + 1);
         } else if (t.contains(":") && (t.contains("\"") || t.contains("summary") || t.contains("regNo"))) {
            if (t.endsWith(",")) {
               t = t.substring(0, t.length() - 1).trim();
            }

            return "{" + t + "}";
         } else {
            return t;
         }
      }
   }

   static String escapeRawControlsInStrings(String json) {
      if (json != null && !json.isEmpty()) {
         StringBuilder out = new StringBuilder(json.length() + 16);
         boolean inString = false;
         boolean escape = false;

         for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);
            if (inString) {
               if (escape) {
                  out.append(c);
                  escape = false;
               } else if (c == '\\') {
                  out.append(c);
                  escape = true;
               } else if (c == '"') {
                  inString = false;
                  out.append(c);
               } else if (c == '\n') {
                  out.append("\\n");
               } else if (c == '\r') {
                  out.append("\\r");
               } else if (c == '\t') {
                  out.append("\\t");
               } else if (c >= ' ') {
                  out.append(c);
               }
            } else {
               if (c == '"') {
                  inString = true;
               }

               out.append(c);
            }
         }

         return out.toString();
      } else {
         return "";
      }
   }

   static Map<String, String> extractLooseFields(String raw) {
      LinkedHashMap<String, String> out = new LinkedHashMap<>();
      if (raw != null && !raw.isBlank()) {
         Matcher m = LOOSE_KEY.matcher(raw);
         List<int[]> hits = new ArrayList<>();
         List<String> keys = new ArrayList<>();

         while (m.find()) {
            keys.add(m.group(1));
            hits.add(new int[]{m.start(), m.end()});
         }

         for (int i = 0; i < keys.size(); i++) {
            int from = hits.get(i)[1];
            int to = i + 1 < hits.size() ? hits.get(i + 1)[0] : raw.length();
            String val = raw.substring(from, to).trim();
            val = val.replace("\\n", "\n").replace("\\t", "\t").trim();
            if (val.endsWith(",")) {
               val = val.substring(0, val.length() - 1).trim();
            }

            if (val.endsWith("}")) {
               val = val.substring(0, val.length() - 1).trim();
            }

            if (val.length() >= 2) {
               char a = val.charAt(0);
               char b = val.charAt(val.length() - 1);
               if (a == '"' && b == '"' || a == '\'' && b == '\'' || a == 12300 && b == 12301) {
                  val = val.substring(1, val.length() - 1);
               }
            }

            out.putIfAbsent(keys.get(i), val.trim());
         }

         return out;
      } else {
         return out;
      }
   }

   static Map<String, String> parseExtraHeaders(Object raw, ObjectMapper mapper) {
      if (raw == null) {
         return Map.of();
      } else if (raw instanceof Map<?, ?> map) {
         LinkedHashMap<String, String> out = new LinkedHashMap<>();

         for (Entry<?, ?> e : map.entrySet()) {
            if (e.getKey() != null && e.getValue() != null) {
               String k = String.valueOf(e.getKey()).trim();
               String v = String.valueOf(e.getValue()).trim();
               if (!k.isEmpty()) {
                  out.put(k, v);
               }
            }
         }

         return out;
      } else {
         String s = String.valueOf(raw).trim();
         if (!s.isEmpty() && !"{}".equals(s)) {
            try {
               JsonNode node = mapper.readTree(s);
               if (!node.isObject()) {
                  return Map.of();
               } else {
                  LinkedHashMap<String, String> out = new LinkedHashMap<>();
                  node.fields().forEachRemaining(ex -> {
                     if (!((JsonNode)ex.getValue()).isNull()) {
                        out.put((String)ex.getKey(), ((JsonNode)ex.getValue()).asText(""));
                     }
                  });
                  return out;
               }
            } catch (Exception var8) {
               throw new IllegalArgumentException("额外请求头须为 JSON 对象，例如 {\"X-Gateway-Key\":\"...\"}");
            }
         } else {
            return Map.of();
         }
      }
   }

   static String extraHeadersJson(Map<String, String> headers, ObjectMapper mapper) {
      try {
         return mapper.writeValueAsString(headers == null ? Map.of() : headers);
      } catch (Exception var3) {
         return "{}";
      }
   }

   private void applyAuth(Builder builder, LlmClient.Endpoint ep) {
      String type = ep.authType() == null ? "BEARER" : ep.authType().trim().toUpperCase(Locale.ROOT);
      String key = ep.apiKey().trim();
      if ("API_KEY".equals(type)) {
         builder.header("api-key", key);
      } else {
         builder.header("Authorization", "Bearer " + key);
      }
   }

   private static void applyExtraHeaders(Builder builder, Map<String, String> headers) {
      if (headers != null && !headers.isEmpty()) {
         int n = 0;

         for (Entry<String, String> e : headers.entrySet()) {
            if (n++ >= 20) {
               break;
            }

            String name = e.getKey() == null ? "" : e.getKey().trim();
            String value = e.getValue() == null ? "" : e.getValue().trim();
            if (isSafeHeaderName(name)
               && !name.equalsIgnoreCase("Authorization")
               && !name.equalsIgnoreCase("api-key")
               && !name.equalsIgnoreCase("Content-Type")) {
               builder.header(name, value);
            }
         }
      }
   }

   private static boolean isSafeHeaderName(String name) {
      if (name != null && !name.isEmpty() && name.length() <= 64) {
         for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (c <= ' ' || c >= 127 || c == ':' || c == '\r' || c == '\n') {
               return false;
            }
         }

         return true;
      } else {
         return false;
      }
   }

   private static String extractContent(JsonNode root) {
      JsonNode content = root.path("choices").path(0).path("message").path("content");
      if (content.isMissingNode() || content.isNull()) {
         return "";
      } else if (content.isTextual()) {
         return content.asText("");
      } else if (content.isArray()) {
         StringBuilder sb = new StringBuilder();

         for (JsonNode part : content) {
            if (part.isTextual()) {
               sb.append(part.asText());
            } else if (part.has("text")) {
               sb.append(part.path("text").asText(""));
            }
         }

         return sb.toString().trim();
      } else {
         return content.asText("");
      }
   }

   private static String httpError(int status, String body) {
      String msg = extractErrorMessage(body);

      String hint = switch (status) {
         case 401, 403 -> "鉴权失败，请检查 API Key 或网关令牌";
         case 404 -> "接口路径不存在，请核对网关地址是否指向 /chat/completions";
         case 429 -> "调用过于频繁或额度用尽";
         default -> "HTTP " + status;
      };
      return msg.isBlank() ? hint : hint + "：" + clip(msg, 180);
   }

   private static String extractErrorMessage(String body) {
      if (body != null && !body.isBlank()) {
         try {
            JsonNode n = new ObjectMapper().readTree(body);
            String m = n.path("error").path("message").asText("");
            if (m.isBlank()) {
               m = n.path("message").asText("");
            }

            return m;
         } catch (Exception var3) {
            return clip(body, 160);
         }
      } else {
         return "";
      }
   }

   private static String networkError(Exception e) {
      Throwable t = e;

      while (t.getCause() != null && t.getCause() != t) {
         t = t.getCause();
      }

      String name = t.getClass().getSimpleName();
      if (t instanceof ConnectException || name.contains("Connect")) {
         return "连不上接口地址，请检查网关是否可达、本机是否需要代理";
      } else if (name.contains("SSL") || name.contains("Certificate") || name.contains("Handshake")) {
         return "TLS 握手失败，请检查网关证书是否受信任";
      } else if (!name.contains("Timeout") && !name.contains("timed out")) {
         String msg = Optional.ofNullable(t.getMessage()).orElse(e.getMessage());
         return "调用失败：" + clip(msg == null ? name : msg, 160);
      } else {
         return "调用超时，请检查网关延迟或增大 VULN_AI_TIMEOUT";
      }
   }

   private static String pathOf(String url) {
      try {
         String p = URI.create(url).getPath();
         return p == null ? "" : p;
      } catch (Exception var2) {
         return "";
      }
   }

   private static String lastSegment(String path) {
      if (path != null && !path.isBlank() && !"/".equals(path)) {
         String p = path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
         int i = p.lastIndexOf(47);
         return i < 0 ? p : p.substring(i + 1);
      } else {
         return "";
      }
   }

   private static String clip(String s, int max) {
      if (s == null) {
         return "";
      } else {
         String one = s.replace('\n', ' ').replace('\r', ' ').trim();
         return one.length() > max ? one.substring(0, max) + "…" : one;
      }
   }

   private static boolean notBlank(String s) {
      return s != null && !s.isBlank();
   }

   @Generated
   public LlmClient(final ObjectMapper objectMapper) {
      this.objectMapper = objectMapper;
   }

   public record ChatOutcome(boolean ok, JsonNode json, String content, String error, int httpStatus, String endpoint) {
      public static LlmClient.ChatOutcome fail(String error, int status, String endpoint) {
         return new LlmClient.ChatOutcome(false, null, "", error, status, endpoint);
      }
   }

   public record Endpoint(String baseUrl, String apiKey, String model, String authType, Map<String, String> extraHeaders) {
      boolean ready() {
         return LlmClient.notBlank(this.baseUrl) && LlmClient.notBlank(this.apiKey) && LlmClient.notBlank(this.model);
      }
   }
}
