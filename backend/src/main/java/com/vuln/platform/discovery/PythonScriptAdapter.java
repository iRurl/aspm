package com.vuln.platform.discovery;

import com.vuln.platform.domain.AdapterScript;
import com.vuln.platform.domain.ToolInstance;
import com.vuln.platform.repository.AdapterScriptRepository;
import com.vuln.platform.util.PythonScriptExecutor;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * Python 脚本适配器（adapterCode = "python-script"）。
 * 用用户编写的 Python 代码对接任意第三方安全工具（如默安 IAST、自研 SCA、DAST 等）拉取并加工漏洞数据。
 *
 * authConfig 配置：
 * - script：直接内联的 Python 代码（优先）
 * - scriptId：引用「适配器脚本」库中的脚本 ID（库更新后实例自动使用最新代码）
 * - scriptCode：按编码引用脚本库脚本
 * - pythonTimeoutMs：超时毫秒，默认 60000
 * - payloadMapping：可选字段重命名 {原字段名: 目标字段名}
 * - 其余 authConfig 键原样作为 config 字典传给 Python 脚本（自动附带 baseUrl 默认值）
 */
@Component
public class PythonScriptAdapter implements ToolAdapter {
   private final AdapterScriptRepository scriptRepository;
   private final PythonScriptExecutor executor;

   public PythonScriptAdapter(AdapterScriptRepository scriptRepository, PythonScriptExecutor executor) {
      this.scriptRepository = scriptRepository;
      this.executor = executor;
   }

   @Override
   public String adapterCode() {
      return "python-script";
   }

   @Override
   public String supportedSourceType() {
      return "IAST";
   }

   @Override
   public void validateConnection(ToolInstance instance) {
      String code = resolveScriptCode(instance);
      Map<String, Object> config = buildConfig(instance);
      long timeout = longVal(instance.getAuthConfig() == null ? null : instance.getAuthConfig().get("pythonTimeoutMs"), 60000L);
      PythonScriptExecutor.PyResult res = this.executor.execute(code, "validate", config, timeout);
      // 若返回 False 明确表示连接失败
      if (Boolean.FALSE.equals(res.data())) {
         throw new ResponseStatusException((HttpStatusCode)HttpStatus.BAD_GATEWAY, "Python 脚本连接测试返回 False。\n" + tail(res.logs()));
      }
   }

   @Override
   public ToolAdapter.PullResult pull(ToolInstance instance, List<Map<String, Object>> suppliedPayloads) {
      Map<String, Object> cfg = instance.getAuthConfig() == null ? Map.of() : instance.getAuthConfig();
      List<Map<String, Object>> rows = new ArrayList<>();

      if (suppliedPayloads != null && !suppliedPayloads.isEmpty()) {
         for (Map<String, Object> m : suppliedPayloads) rows.add(new LinkedHashMap<>(m));
      } else {
         String code = resolveScriptCode(instance);
         long timeout = longVal(cfg.get("pythonTimeoutMs"), 60000L);
         PythonScriptExecutor.PyResult res = this.executor.execute(code, "pull", buildConfig(instance), timeout);
         Object data = res.data();
         if (data instanceof List<?> list) {
            for (Object el : list) {
               if (el instanceof Map<?, ?> m) rows.add(toStringMap(m));
            }
         } else if (data instanceof Map<?, ?> map) {
            Object items = map.get("items");
            if (items == null) items = map.get("data");
            if (items instanceof List<?> list) {
               for (Object el : list) {
                  if (el instanceof Map<?, ?> m) rows.add(toStringMap(m));
               }
            } else {
               rows.add(toStringMap(map));
            }
         }
      }

      Map<String, String> rename = strMap(cfg.get("payloadMapping"));
      List<Map<String, Object>> normalized = new ArrayList<>();
      for (Map<String, Object> raw : rows) {
         Map<String, Object> row = new LinkedHashMap<>(raw);
         if (!rename.isEmpty()) {
            Map<String, Object> mapped = new LinkedHashMap<>();
            for (Map.Entry<String, Object> en : row.entrySet()) {
               String target = rename.get(en.getKey());
               mapped.put(target != null ? target : en.getKey(), en.getValue());
            }
            row = mapped;
         }
         if (isBlank(row.get("key"))) {
            Object fallback = firstNonNull(row.get("externalId"), row.get("id"), row.get("uuid"));
            row.put("key", fallback != null ? fallback : "py-" + System.nanoTime() + "-" + normalized.size());
         }
         if (isBlank(row.get("message"))) {
            Object t = firstNonNull(row.get("title"), row.get("name"), row.get("vulnName"));
            if (t != null) row.put("message", t);
         }
         if (isBlank(row.get("severity"))) {
            Object s = firstNonNull(row.get("level"), row.get("severityLevel"));
            if (s != null) row.put("severity", s);
         }
         normalized.add(row);
      }
      return new ToolAdapter.PullResult(normalized, null);
   }

   private String resolveScriptCode(ToolInstance instance) {
      Map<String, Object> cfg = instance.getAuthConfig();
      if (cfg != null) {
         Object script = cfg.get("script");
         if (script instanceof String s && !s.isBlank()) return s;
         Object scriptId = cfg.get("scriptId");
         if (scriptId != null && !String.valueOf(scriptId).isBlank()) {
            try {
               Long id = Long.valueOf(String.valueOf(scriptId));
               AdapterScript s = this.scriptRepository.findById(id)
                  .orElseThrow(() -> new ResponseStatusException((HttpStatusCode)HttpStatus.BAD_REQUEST, "适配器脚本不存在，ID=" + id));
               return s.getContent();
            } catch (NumberFormatException ignored) {
               // ignore
            }
         }
         Object code = cfg.get("scriptCode");
         if (code != null && !String.valueOf(code).isBlank()) {
            return this.scriptRepository.findByCode(String.valueOf(code))
               .map(AdapterScript::getContent)
               .orElseThrow(() -> new ResponseStatusException((HttpStatusCode)HttpStatus.BAD_REQUEST, "适配器脚本不存在: " + code));
         }
      }
      throw new ResponseStatusException((HttpStatusCode)HttpStatus.BAD_REQUEST, "Python 适配器未配置脚本：请在 authConfig 中设置 script（内联代码）或 scriptId（脚本库 ID）");
   }

   private Map<String, Object> buildConfig(ToolInstance instance) {
      Map<String, Object> config = new LinkedHashMap<>();
      if (instance.getAuthConfig() != null) config.putAll(instance.getAuthConfig());
      if (!config.containsKey("baseUrl") || config.get("baseUrl") == null || String.valueOf(config.get("baseUrl")).isBlank()) {
         config.put("baseUrl", instance.getBaseUrl() == null ? "" : instance.getBaseUrl());
      }
      return config;
   }

   private static Map<String, Object> toStringMap(Map<?, ?> m) {
      Map<String, Object> row = new LinkedHashMap<>();
      for (Map.Entry<?, ?> en : m.entrySet()) row.put(String.valueOf(en.getKey()), en.getValue());
      return row;
   }

   private static Map<String, String> strMap(Object v) {
      if (!(v instanceof Map<?, ?> m)) return Map.of();
      Map<String, String> out = new LinkedHashMap<>();
      for (Map.Entry<?, ?> en : m.entrySet()) if (en.getValue() != null) out.put(String.valueOf(en.getKey()), String.valueOf(en.getValue()));
      return out;
   }

   private static boolean isBlank(Object v) { return v == null || String.valueOf(v).isBlank(); }
   private static Object firstNonNull(Object... vals) {
      for (Object v : vals) if (v != null && !String.valueOf(v).isBlank()) return v;
      return null;
   }
   private static long longVal(Object v, long def) {
      if (v == null) return def;
      try { return Long.parseLong(String.valueOf(v).trim()); } catch (Exception e) { return def; }
   }
   private static String tail(String s) {
      if (s == null || s.isBlank()) return "";
      return s.length() > 800 ? s.substring(s.length() - 800) : s;
   }
}
