package com.vuln.platform.discovery;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vuln.platform.domain.ToolInstance;
import com.vuln.platform.util.JsScriptRunner;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * 通用自定义 REST API 拉取适配器（adapterCode = "custom-api"）。
 *
 * 工具实例 authConfig 支持的配置项：
 * - url / apiUrl：接口地址（支持相对 baseUrl 的相对路径或完整 http(s) 地址）
 * - method：GET / POST，默认 GET
 * - params：请求参数 Map（GET 拼到 query；POST 也拼到 query，body 单独放 body 字段）
 * - body：POST 请求体字符串模板，支持 {{page}}、{{size}}、{{pageSize}}、{{limit}}、{{offset}}
 * - headers：自定义请求头 Map
 * - authType：NONE / BEARER / BASIC / API_KEY
 * - token：Bearer Token；username / password：Basic 认证；apiKey、apiKeyHeader（默认 X-API-Key）、apiKeyIn（header 或 query）
 * - recordsPath（别名 listPath / dataPath）：响应 JSON 中记录数组的路径，如 data.list
 * - pageEnabled：是否分页拉取（布尔），pageType（page 或 offset，默认 page），pageParam（默认 page）、sizeParam（默认 size）、
 *   offsetParam（默认 offset）、limitParam（默认 limit）、pageSize（默认 100）、startPage（默认 1）、maxPages（默认 10）、totalPath（可选总条数路径）
 * - script：拉取后的列表级 JS 脚本（变量 items、config；可写 function transform(items) 或直接操作 items）
 * - scriptTimeoutMs：脚本超时毫秒，默认 10000
 * - payloadMapping：可选字段重命名 Map，如 {"id":"key","title":"message","level":"severity"}，键为脚本后字段名、值为输出字段名
 */
@Component
public class CustomApiAdapter implements ToolAdapter {
   private final ObjectMapper objectMapper;
   private final JsScriptRunner scriptRunner;
   private final RestClient restClient;

   public CustomApiAdapter(ObjectMapper objectMapper, JsScriptRunner scriptRunner) {
      this.objectMapper = objectMapper;
      this.scriptRunner = scriptRunner;
      SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
      factory.setConnectTimeout(15000);
      factory.setReadTimeout(90000);
      this.restClient = RestClient.builder().requestFactory(factory).build();
   }

   @Override
   public String adapterCode() {
      return "custom-api";
   }

   @Override
   public String supportedSourceType() {
      return "CUSTOM";
   }

   @Override
   public void validateConnection(ToolInstance instance) {
      Map<String, Object> cfg = cfg(instance);
      String url = requireUrl(instance, cfg);
      String resp = fetchText(url, instance, cfg, HttpMethod.GET, 1, 1, 0, true);
      if (resp == null) {
         throw new ResponseStatusException((HttpStatusCode)HttpStatus.BAD_GATEWAY, "自定义接口连接失败：无响应内容");
      }
   }

   @Override
   public ToolAdapter.PullResult pull(ToolInstance instance, List<Map<String, Object>> suppliedPayloads) {
      Map<String, Object> cfg = cfg(instance);
      List<Map<String, Object>> all = new ArrayList<>();

      if (suppliedPayloads != null && !suppliedPayloads.isEmpty()) {
         for (Map<String, Object> item : suppliedPayloads) {
            all.add(new LinkedHashMap<>(item));
         }
      } else {
         HttpMethod method = httpMethod(cfg);
         boolean pageEnabled = bool(cfg.get("pageEnabled"), bool(cfg.get("pagination"), false));
         String pageType = str(cfg.get("pageType"), "page").toLowerCase(Locale.ROOT);
         int pageSize = intVal(cfg.get("pageSize"), intVal(cfg.get("size"), 100));
         int maxPages = Math.max(1, Math.min(intVal(cfg.get("maxPages"), 10), 100));
         String baseUrl = requireUrl(instance, cfg);

         if (!pageEnabled) {
            String body = fetchText(baseUrl, instance, cfg, method, 1, pageSize, 0);
            all.addAll(extractItems(body, cfg));
         } else {
            int startPage = intVal(cfg.get("startPage"), 1);
            long totalTarget = -1L;
            String totalPath = str(cfg.get("totalPath"), null);
            for (int i = 0; i < maxPages; i++) {
               int page = startPage + i;
               int offset = (page - startPage) * pageSize;
               String body = fetchText(baseUrl, instance, cfg, method, page, pageSize, offset);
               List<Map<String, Object>> chunk = extractItems(body, cfg);
               all.addAll(chunk);
               if (totalPath != null && totalTarget < 0) {
                  try {
                     JsonNode tn = nodeByPath(this.objectMapper.readTree(body), totalPath);
                     if (tn != null && tn.isNumber()) {
                        totalTarget = tn.asLong();
                     }
                  } catch (Exception ignored) {
                     // ignore
                  }
               }
               if (chunk.isEmpty() || chunk.size() < pageSize) {
                  break;
               }
               if (totalTarget >= 0 && all.size() >= totalTarget) {
                  break;
               }
            }
         }
      }

      // 列表级脚本加工
      String script = str(cfg.get("script"), null);
      long timeoutMs = longVal(cfg.get("scriptTimeoutMs"), 10000L);
      if (script != null) {
         all = this.scriptRunner.runListScript(script, all, cfg, timeoutMs);
      }

      // 可选字段重命名：key=原字段名, value=目标字段名
      Map<String, String> rename = strMap(cfg.get("payloadMapping"));

      List<Map<String, Object>> normalized = new ArrayList<>();
      for (int i = 0; i < all.size(); i++) {
         Map<String, Object> row = new LinkedHashMap<>(all.get(i));
         if (!rename.isEmpty()) {
            Map<String, Object> mapped = new LinkedHashMap<>();
            for (Map.Entry<String, Object> en : row.entrySet()) {
               String target = rename.get(en.getKey());
               mapped.put(target != null ? target : en.getKey(), en.getValue());
            }
            row = mapped;
         }
         // 常见字段兼容，便于直接复用 IAST_DEFAULT / SCA_DEFAULT 清洗配置
         if (!row.containsKey("key") || isBlank(row.get("key"))) {
            Object fallback = firstNonNull(row.get("externalId"), row.get("id"), row.get("uuid"), row.get("bugId"), row.get("vulnId"));
            if (fallback == null) {
               fallback = "api-" + md5Hex(String.valueOf(row)).substring(0, 20);
            }
            row.put("key", fallback);
         }
         if (isBlank(row.get("message"))) {
            Object t = firstNonNull(row.get("title"), row.get("name"), row.get("vulnName"));
            if (t != null) row.put("message", t);
         }
         if (isBlank(row.get("severity"))) {
            Object s = firstNonNull(row.get("level"), row.get("severityLevel"), row.get("riskLevel"));
            if (s != null) row.put("severity", s);
         }
         normalized.add(row);
      }
      return new ToolAdapter.PullResult(normalized, String.valueOf(normalized.size()));
   }

   private Map<String, Object> cfg(ToolInstance instance) {
      return instance.getAuthConfig() == null ? Map.of() : instance.getAuthConfig();
   }

   private String requireUrl(ToolInstance instance, Map<String, Object> cfg) {
      String url = str(cfg.get("url"), str(cfg.get("apiUrl"), null));
      if (url == null) {
         url = instance.getBaseUrl();
      } else if (!url.toLowerCase(Locale.ROOT).startsWith("http://") && !url.toLowerCase(Locale.ROOT).startsWith("https://")) {
         String base = instance.getBaseUrl();
         if (base == null || base.isBlank()) {
            throw new ResponseStatusException((HttpStatusCode)HttpStatus.BAD_REQUEST, "接口 url 为相对路径时，必须填写工具实例 baseUrl");
         }
         url = base.replaceAll("/+$", "") + "/" + url.replaceAll("^/+", "");
      }
      if (url == null || url.isBlank()) {
         throw new ResponseStatusException((HttpStatusCode)HttpStatus.BAD_REQUEST, "自定义 API 接口地址 url 不能为空");
      }
      return url;
   }

   private String fetchText(String url, ToolInstance instance, Map<String, Object> cfg, HttpMethod method, int page, int size, int offset) {
      return fetchText(url, instance, cfg, method, page, size, offset, false);
   }

   private String fetchText(String url, ToolInstance instance, Map<String, Object> cfg, HttpMethod method, int page, int size, int offset, boolean probe) {
      try {
         UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(url);
         Map<String, String> queryParams = new LinkedHashMap<>();
         Map<String, String> params = strMap(cfg.get("params"));
         queryParams.putAll(params);

         String authType = str(cfg.get("authType"), "NONE").toUpperCase(Locale.ROOT);
         if ("API_KEY".equals(authType)) {
            String apiKey = str(cfg.get("apiKey"), null);
            if (apiKey != null && "query".equalsIgnoreCase(str(cfg.get("apiKeyIn"), "header"))) {
               queryParams.put(str(cfg.get("apiKeyHeader"), "api_key"), apiKey);
            }
         }

         if (bool(cfg.get("pageEnabled"), bool(cfg.get("pagination"), false)) && !probe) {
            String pageType = str(cfg.get("pageType"), "page").toLowerCase(Locale.ROOT);
            if ("offset".equals(pageType)) {
               queryParams.put(str(cfg.get("offsetParam"), "offset"), String.valueOf(offset));
               queryParams.put(str(cfg.get("limitParam"), str(cfg.get("sizeParam"), "limit")), String.valueOf(size));
            } else {
               queryParams.put(str(cfg.get("pageParam"), "page"), String.valueOf(page));
               queryParams.put(str(cfg.get("sizeParam"), "size"), String.valueOf(size));
            }
         }
         if (probe && !bool(cfg.get("pageEnabled"), bool(cfg.get("pagination"), false))) {
            // 连通性探测不改变用户请求参数
         }

         for (Map.Entry<String, String> en : queryParams.entrySet()) {
            if (en.getValue() != null) builder.queryParam(en.getKey(), en.getValue());
         }

         Map<String, String> headers = new HashMap<>();
         headers.put("Accept", "application/json");
         headers.putAll(strMap(cfg.get("headers")));
         if ("BEARER".equals(authType)) {
            String token = str(cfg.get("token"), null);
            if (token != null) headers.put("Authorization", "Bearer " + token);
         } else if ("BASIC".equals(authType)) {
            String u = str(cfg.get("username"), "");
            String p = str(cfg.get("password"), "");
            String basic = Base64.getEncoder().encodeToString((u + ":" + p).getBytes(StandardCharsets.UTF_8));
            headers.put("Authorization", "Basic " + basic);
         } else if ("API_KEY".equals(authType)) {
            String apiKey = str(cfg.get("apiKey"), null);
            if (apiKey != null && !"query".equalsIgnoreCase(str(cfg.get("apiKeyIn"), "header"))) {
               headers.put(str(cfg.get("apiKeyHeader"), "X-API-Key"), apiKey);
            }
         }

         String bodyStr = null;
         if (!method.equals(HttpMethod.GET)) {
            bodyStr = str(cfg.get("body"), str(cfg.get("bodyTemplate"), null));
            if (bodyStr != null) {
               bodyStr = bodyStr.replace("{{page}}", String.valueOf(page))
                  .replace("{{size}}", String.valueOf(size))
                  .replace("{{pageSize}}", String.valueOf(size))
                  .replace("{{limit}}", String.valueOf(size))
                  .replace("{{offset}}", String.valueOf(offset));
            }
         }

         RestClient.RequestBodySpec reqSpec = this.restClient.method(method)
            .uri(builder.encode().build().toUri())
            .headers(h -> {
               for (Map.Entry<String, String> en : headers.entrySet()) {
                  if (en.getValue() != null) h.add(en.getKey(), en.getValue());
               }
            });
         if (bodyStr != null && !bodyStr.isBlank()) {
            reqSpec = reqSpec.body(bodyStr);
         }
         String resp = reqSpec.retrieve().body(String.class);
         return resp == null ? "[]" : resp;
      } catch (RestClientException e) {
         throw new ResponseStatusException((HttpStatusCode)HttpStatus.BAD_GATEWAY, "自定义 API 请求失败: " + e.getMessage());
      }
   }

   private HttpMethod httpMethod(Map<String, Object> cfg) {
      String m = str(cfg.get("method"), "GET").toUpperCase(Locale.ROOT);
      try {
         return HttpMethod.valueOf(m);
      } catch (Exception e) {
         return HttpMethod.GET;
      }
   }

   private List<Map<String, Object>> extractItems(String body, Map<String, Object> cfg) {
      List<Map<String, Object>> out = new ArrayList<>();
      try {
         JsonNode root = this.objectMapper.readTree(body);
         if (root == null || root.isNull()) return out;
         String path = str(cfg.get("recordsPath"), str(cfg.get("listPath"), str(cfg.get("dataPath"), null)));
         JsonNode arr = path != null ? nodeByPath(root, path) : findDefaultArray(root);
         if (arr != null && arr.isArray()) {
            for (JsonNode n : arr) {
               if (n != null && n.isObject()) {
                  Map<String, Object> row = this.objectMapper.convertValue(n, new com.fasterxml.jackson.core.type.TypeReference<LinkedHashMap<String, Object>>() {});
                  out.add(row);
               }
            }
         } else if (arr != null && arr.isObject()) {
            out.add(this.objectMapper.convertValue(arr, new com.fasterxml.jackson.core.type.TypeReference<LinkedHashMap<String, Object>>() {}));
         }
      } catch (Exception e) {
         throw new ResponseStatusException((HttpStatusCode)HttpStatus.BAD_REQUEST, "响应 JSON 解析失败: " + e.getMessage());
      }
      return out;
   }

   private JsonNode findDefaultArray(JsonNode root) {
      if (root == null) return null;
      if (root.isArray()) return root;
      String[] keys = {"data", "results", "items", "records", "list", "rows"};
      for (String k : keys) {
         JsonNode n = root.get(k);
         if (n != null && n.isArray()) return n;
      }
      for (String k : keys) {
         JsonNode n = root.get(k);
         if (n != null && n.isObject()) {
            JsonNode inner = findDefaultArray(n);
            if (inner != null && inner.isArray()) return inner;
         }
      }
      return root.isObject() ? root : null;
   }

   private static JsonNode nodeByPath(JsonNode root, String path) {
      if (root == null || path == null || path.isBlank() || ".".equals(path.trim())) return root;
      JsonNode cur = root;
      for (String part : path.split("\\.")) {
         if (cur == null || cur.isNull()) return null;
         String p = part.trim();
         if (p.isEmpty()) continue;
         // 支持 items[0] 形式
         int bracket = p.indexOf('[');
         if (bracket >= 0) {
            String name = p.substring(0, bracket);
            if (!name.isEmpty()) cur = cur.get(name);
            String inside = p.substring(bracket + 1, p.endsWith("]") ? p.length() - 1 : p.length());
            try {
               cur = cur == null ? null : cur.get(Integer.parseInt(inside.trim()));
            } catch (Exception e) {
               return null;
            }
         } else {
            cur = cur.get(p);
         }
      }
      return cur;
   }

   private static String md5Hex(String s) {
      try {
         MessageDigest md = MessageDigest.getInstance("MD5");
         byte[] d = md.digest(s.getBytes(StandardCharsets.UTF_8));
         StringBuilder sb = new StringBuilder();
         for (byte b : d) sb.append(String.format("%02x", b));
         return sb.toString();
      } catch (Exception e) {
         return Integer.toHexString(s.hashCode());
      }
   }

   private static boolean isBlank(Object v) {
      return v == null || String.valueOf(v).isBlank();
   }

   private static Object firstNonNull(Object... vals) {
      for (Object v : vals) {
         if (v != null && !String.valueOf(v).isBlank()) return v;
      }
      return null;
   }

   private static String str(Object v, String def) {
      if (v == null) return def;
      String s = String.valueOf(v).trim();
      return s.isEmpty() ? def : s;
   }

   private static int intVal(Object v, int def) {
      if (v == null) return def;
      try { return Integer.parseInt(String.valueOf(v).trim()); } catch (Exception e) { return def; }
   }

   private static long longVal(Object v, long def) {
      if (v == null) return def;
      try { return Long.parseLong(String.valueOf(v).trim()); } catch (Exception e) { return def; }
   }

   private static boolean bool(Object v, boolean def) {
      if (v == null) return def;
      if (v instanceof Boolean b) return b;
      return "true".equalsIgnoreCase(String.valueOf(v).trim()) || "1".equals(String.valueOf(v).trim());
   }

   @SuppressWarnings("unchecked")
   private static Map<String, String> strMap(Object v) {
      if (!(v instanceof Map<?, ?> m)) return Map.of();
      Map<String, String> out = new LinkedHashMap<>();
      for (Map.Entry<?, ?> en : m.entrySet()) {
         if (en.getValue() != null) out.put(String.valueOf(en.getKey()), String.valueOf(en.getValue()));
      }
      return out;
   }
}
