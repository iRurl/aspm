package com.vuln.platform.web;

import com.vuln.platform.domain.AdapterScript;
import com.vuln.platform.domain.SysUser;
import com.vuln.platform.repository.AdapterScriptRepository;
import com.vuln.platform.service.MenuPermissionService;
import com.vuln.platform.util.PythonScriptExecutor;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/adapter-scripts")
public class AdapterScriptController {
   private final AdapterScriptRepository scriptRepository;
   private final MenuPermissionService menuPermissionService;
   private final PythonScriptExecutor executor;
   private final com.vuln.platform.web.CurrentUserResolver currentUserResolver;

   public AdapterScriptController(AdapterScriptRepository scriptRepository, MenuPermissionService menuPermissionService,
                                  PythonScriptExecutor executor, com.vuln.platform.web.CurrentUserResolver currentUserResolver) {
      this.scriptRepository = scriptRepository;
      this.menuPermissionService = menuPermissionService;
      this.executor = executor;
      this.currentUserResolver = currentUserResolver;
   }

   private void requireRead(SysUser user) {
      this.menuPermissionService.requireAny(user, "discovery.tools", "discovery.tools.edit", "discovery.sync.run", "discovery.tasks.sync");
   }

   @GetMapping
   public List<AdapterScript> list(HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      requireRead(user);
      return this.scriptRepository.findAll().stream()
         .sorted(Comparator.comparing((AdapterScript s) -> !Boolean.TRUE.equals(s.getBuiltIn()))
            .thenComparing(AdapterScript::getId, Comparator.nullsLast(Comparator.naturalOrder())))
         .toList();
   }

   @GetMapping("/{id}")
   public AdapterScript get(@PathVariable Long id, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      requireRead(user);
      return this.scriptRepository.findById(id)
         .orElseThrow(() -> new ResponseStatusException((HttpStatusCode)HttpStatus.NOT_FOUND, "脚本不存在"));
   }

   @PostMapping
   public AdapterScript create(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(user, "discovery.tools.edit");
      String code = str(body.get("code"));
      String name = str(body.get("name"));
      String content = body.get("content") == null ? str(body.get("script")) : String.valueOf(body.get("content"));
      if (code == null || name == null || content == null || content.isBlank()) {
         throw new ResponseStatusException((HttpStatusCode)HttpStatus.BAD_REQUEST, "code、name、脚本内容（content）不能为空");
      }
      if (!code.matches("[A-Za-z0-9_.-]{2,64}")) {
         throw new ResponseStatusException((HttpStatusCode)HttpStatus.BAD_REQUEST, "code 只能包含字母、数字、点、下划线、短横线（2-64位）");
      }
      if (this.scriptRepository.findByCode(code).isPresent()) {
         throw new ResponseStatusException((HttpStatusCode)HttpStatus.CONFLICT, "脚本编码已存在: " + code);
      }
      AdapterScript s = new AdapterScript();
      s.setCode(code);
      s.setName(name);
      s.setLanguage(body.get("language") == null ? "python" : String.valueOf(body.get("language")));
      s.setDescription(body.get("description") == null ? "" : String.valueOf(body.get("description")));
      s.setContent(content);
      s.setBuiltIn(false);
      OffsetDateTime now = OffsetDateTime.now();
      s.setCreatedAt(now);
      s.setUpdatedAt(now);
      return this.scriptRepository.save(s);
   }

   @PutMapping("/{id}")
   public AdapterScript update(@PathVariable Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(user, "discovery.tools.edit");
      AdapterScript s = this.scriptRepository.findById(id)
         .orElseThrow(() -> new ResponseStatusException((HttpStatusCode)HttpStatus.NOT_FOUND, "脚本不存在"));
      if (str(body.get("name")) != null) s.setName(str(body.get("name")));
      if (body.containsKey("description")) s.setDescription(body.get("description") == null ? "" : String.valueOf(body.get("description")));
      if (body.get("content") != null || body.get("script") != null) {
         String c = body.get("content") != null ? String.valueOf(body.get("content")) : String.valueOf(body.get("script"));
         if (c.isBlank()) throw new ResponseStatusException((HttpStatusCode)HttpStatus.BAD_REQUEST, "脚本内容不能为空");
         s.setContent(c);
      }
      s.setUpdatedAt(OffsetDateTime.now());
      return this.scriptRepository.save(s);
   }

   @DeleteMapping("/{id}")
   public Map<String, Object> delete(@PathVariable Long id, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(user, "discovery.tools.edit");
      this.scriptRepository.deleteById(id);
      return Map.of("ok", true);
   }

   /** 在线测试 Python 脚本（不入库），返回拉取样本与 print 调试日志，便于调试第三方工具接口 */
   @PostMapping("/test")
   public Map<String, Object> test(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(user, "discovery.tools.edit", "discovery.sync.run");
      String content = body.get("content") != null ? String.valueOf(body.get("content")) : null;
      if (content == null && body.get("scriptId") != null) {
         content = this.scriptRepository.findById(Long.valueOf(String.valueOf(body.get("scriptId")))).map(AdapterScript::getContent).orElse(null);
      }
      Map<String, Object> config = new LinkedHashMap<>();
      if (body.get("config") instanceof Map<?, ?> m) {
         for (Map.Entry<?, ?> en : m.entrySet()) config.put(String.valueOf(en.getKey()), en.getValue());
      }
      if (body.get("baseUrl") != null) config.put("baseUrl", body.get("baseUrl"));
      long timeoutMs = body.get("timeoutMs") instanceof Number n ? n.longValue() : 60000L;
      PythonScriptExecutor.PyResult res = this.executor.execute(content, "pull", config, timeoutMs);
      List<Object> items = new java.util.ArrayList<>();
      Object d = res.data();
      if (d instanceof List<?> list) items.addAll(list);
      else if (d instanceof Map<?, ?> map) items.add(map);
      List<Object> sample = items.size() > 50 ? new java.util.ArrayList<>(items.subList(0, 50)) : items;
      Map<String, Object> out = new LinkedHashMap<>();
      out.put("ok", true);
      out.put("totalCount", items.size());
      out.put("items", sample);
      out.put("logs", res.logs());
      return out;
   }

   private static String str(Object o) {
      if (o == null) return null;
      String s = String.valueOf(o).trim();
      return s.isEmpty() ? null : s;
   }
}
