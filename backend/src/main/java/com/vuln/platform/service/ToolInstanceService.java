package com.vuln.platform.service;

import com.vuln.platform.discovery.AdapterCapability;
import com.vuln.platform.discovery.AdapterRegistry;
import com.vuln.platform.discovery.SonarQubeAdapter;
import com.vuln.platform.discovery.ToolAdapter;
import com.vuln.platform.domain.ToolInstance;
import com.vuln.platform.domain.ToolType;
import com.vuln.platform.repository.ToolInstanceRepository;
import com.vuln.platform.repository.ToolTypeRepository;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import lombok.Generated;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ToolInstanceService {
   private static final Set<String> METHODS = Set.of("API_PULL", "FILE_IMPORT", "WEBHOOK", "CICD", "MANUAL");
   private final ToolInstanceRepository toolInstanceRepository;
   private final ToolTypeRepository toolTypeRepository;
   private final AdapterRegistry adapterRegistry;

   @Transactional(
      readOnly = true
   )
   public List<Map<String, Object>> listViews() {
      return this.toolInstanceRepository.findAll().stream().filter(ti -> this.isCatalogType(ti.getToolTypeId())).map(this::toView).toList();
   }

   @Transactional(
      readOnly = true
   )
   public Map<String, Object> getView(Long id) {
      return this.toView(this.require(id));
   }

   @Transactional
   public Map<String, Object> create(Map<String, Object> body) {
      String code = str(body.get("code"));
      String name = str(body.get("name"));
      Long toolTypeId = toLong(body.get("toolTypeId"));
      if (code == null || name == null || toolTypeId == null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "code/name/toolTypeId required");
      } else if (this.toolInstanceRepository.findByCode(code).isPresent()) {
         throw new ResponseStatusException(HttpStatus.CONFLICT, "工具实例编码已存在");
      } else {
         ToolType type = (ToolType)this.toolTypeRepository
            .findById(toolTypeId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "tool type not found"));
         if (!isCatalogType(type)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "工具类型无效或不存在");
         } else {
            OffsetDateTime now = OffsetDateTime.now();
            ToolInstance ti = new ToolInstance();
            ti.setCode(code);
            ti.setName(name);
            ti.setToolTypeId(toolTypeId);
            this.applyMutable(ti, body);
            ti.setCreatedAt(now);
            ti.setUpdatedAt(now);
            return this.toView((ToolInstance)this.toolInstanceRepository.save(ti));
         }
      }
   }

   @Transactional
   public Map<String, Object> update(Long id, Map<String, Object> body) {
      ToolInstance ti = this.require(id);
      if (body.containsKey("name") && str(body.get("name")) != null) {
         ti.setName(str(body.get("name")));
      }

      this.applyMutable(ti, body);
      ti.setUpdatedAt(OffsetDateTime.now());
      return this.toView((ToolInstance)this.toolInstanceRepository.save(ti));
   }

   @Transactional
   public void delete(Long id) {
      ToolInstance ti = this.require(id);
      ti.setStatus("DISABLED");
      ti.setUpdatedAt(OffsetDateTime.now());
      this.toolInstanceRepository.save(ti);
   }

   public Map<String, Object> testConnection(Long id) {
      ToolInstance ti = this.require(id);
      ToolType type = (ToolType)this.toolTypeRepository
         .findById(ti.getToolTypeId())
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "tool type missing"));
      ToolAdapter adapter = this.adapterRegistry.require(type.getAdapterCode());
      adapter.validateConnection(ti);
      Map<String, Object> out = new LinkedHashMap<>();
      out.put("ok", true);
      out.put("adapter", type.getAdapterCode());
      if ("sonarqube".equals(type.getAdapterCode()) && SonarQubeAdapter.isDemoConfig(ti)) {
         out.put("demo", true);
         out.put("message", "演示配置校验通过（未探测真实 SonarQube）。请编辑实例填写真实 baseUrl 与 Token 后再试连接。");
      } else {
         out.put("message", "连接正常");
      }

      return out;
   }

   @Transactional(
      readOnly = true
   )
   public List<Map<String, Object>> listRemoteProjects(Long id, String query) {
      ToolInstance ti = this.require(id);
      ToolType type = (ToolType)this.toolTypeRepository
         .findById(ti.getToolTypeId())
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "tool type missing"));
      ToolAdapter adapter = this.adapterRegistry.require(type.getAdapterCode());

      try {
         return adapter.listRemoteProjects(ti, query);
      } catch (UnsupportedOperationException var7) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, var7.getMessage());
      }
   }

   public List<Map<String, Object>> listRemoteProjectsDraft(Map<String, Object> body) {
      Long toolTypeId = toLong(body.get("toolTypeId"));
      if (toolTypeId == null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "toolTypeId required");
      } else {
         ToolType type = (ToolType)this.toolTypeRepository
            .findById(toolTypeId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "tool type not found"));
         ToolInstance draft = new ToolInstance();
         draft.setBaseUrl(str(body.get("baseUrl")));
         if (body.get("authConfig") instanceof Map<?, ?> map) {
            Map<String, Object> auth = new LinkedHashMap<>();
            map.forEach((k, v) -> auth.put(String.valueOf(k), v));
            draft.setAuthConfig(auth);
         }

         ToolAdapter adapter = this.adapterRegistry.require(type.getAdapterCode());

         try {
            return adapter.listRemoteProjects(draft, str(body.get("q")));
         } catch (UnsupportedOperationException var7) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, var7.getMessage());
         }
      }
   }

   @Transactional(
      readOnly = true
   )
   public List<AdapterCapability> listCapabilities(Long id) {
      ToolInstance ti = this.require(id);
      ToolType type = (ToolType)this.toolTypeRepository
         .findById(ti.getToolTypeId())
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "tool type missing"));
      return this.adapterRegistry.require(type.getAdapterCode()).listCapabilities();
   }

   @Transactional(
      readOnly = true
   )
   public List<AdapterCapability> listCapabilitiesByToolType(Long toolTypeId) {
      ToolType type = (ToolType)this.toolTypeRepository
         .findById(toolTypeId)
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "tool type not found"));
      return this.adapterRegistry.require(type.getAdapterCode()).listCapabilities();
   }

   public Map<String, Object> createRemoteProject(Long id, Map<String, Object> body) {
      ToolInstance ti = this.require(id);
      ToolType type = (ToolType)this.toolTypeRepository
         .findById(ti.getToolTypeId())
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "tool type missing"));
      ToolAdapter adapter = this.adapterRegistry.require(type.getAdapterCode());
      String projectKey = str(body.get("projectKey"));
      if (projectKey == null) {
         projectKey = str(body.get("project"));
      }

      String projectName = str(body.get("name"));

      try {
         return adapter.createRemoteProject(ti, projectKey, projectName);
      } catch (UnsupportedOperationException var9) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, var9.getMessage());
      }
   }

   private void applyMutable(ToolInstance ti, Map<String, Object> body) {
      if (body.containsKey("baseUrl")) {
         ti.setBaseUrl(str(body.get("baseUrl")));
      }

      if (body.containsKey("cleansingProfileId")) {
         ti.setCleansingProfileId(toLong(body.get("cleansingProfileId")));
      }

      if (body.containsKey("status") && str(body.get("status")) != null) {
         ti.setStatus(str(body.get("status")).toUpperCase(Locale.ROOT));
      }

      if (body.containsKey("integrationMethod")) {
         String m = str(body.get("integrationMethod"));
         if (m != null) {
            m = m.toUpperCase(Locale.ROOT);
            if (!METHODS.contains(m)) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "unsupported integrationMethod");
            }

            ti.setIntegrationMethod(m);
         }
      }

      if (body.containsKey("authConfig") && body.get("authConfig") instanceof Map<?, ?> map) {
         Map<String, Object> auth = new LinkedHashMap<>();
         Map<String, Object> old = ti.getAuthConfig() == null ? Map.of() : ti.getAuthConfig();
         map.forEach((k, v) -> {
            String key = String.valueOf(k);
            String lk = key.toLowerCase(Locale.ROOT);
            boolean secret = lk.contains("password") || lk.contains("secret") || lk.contains("token") || lk.contains("apikey");
            String val = v == null ? null : String.valueOf(v).trim();
            if (secret && (val == null || val.isEmpty() || "******".equals(val))) {
               if (old.containsKey(key)) {
                  auth.put(key, old.get(key));
               }
            } else {
               auth.put(key, v);
            }
         });
         ti.setAuthConfig(auth);
      }
   }

   public static boolean isSonarType(ToolType type) {
      return type != null && "SONARQUBE".equalsIgnoreCase(type.getCode());
   }

   public static boolean isCatalogType(ToolType type) {
      // 二开：允许自定义工具类型与工具实例（不再硬编码仅 SonarQube / Dependency-Track）
      return type != null && type.getCode() != null;
   }

   private boolean isCatalogType(Long toolTypeId) {
      return toolTypeId == null ? false : this.toolTypeRepository.findById(toolTypeId).filter(ToolInstanceService::isCatalogType).isPresent();
   }

   private ToolInstance require(Long id) {
      return (ToolInstance)this.toolInstanceRepository
         .findById(id)
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "tool instance not found"));
   }

   private Map<String, Object> toView(ToolInstance ti) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", ti.getId());
      m.put("code", ti.getCode());
      m.put("name", ti.getName());
      m.put("toolTypeId", ti.getToolTypeId());
      this.toolTypeRepository.findById(ti.getToolTypeId()).ifPresent(tt -> {
         m.put("toolTypeCode", tt.getCode());
         m.put("adapterCode", tt.getAdapterCode());
         m.put("sourceTypeId", tt.getSourceTypeId());
      });
      m.put("baseUrl", ti.getBaseUrl());
      m.put("authConfig", this.maskAuth(ti.getAuthConfig()));
      m.put("cleansingProfileId", ti.getCleansingProfileId());
      m.put("status", ti.getStatus());
      m.put("integrationMethod", ti.getIntegrationMethod());
      m.put("syncCursor", ti.getSyncCursor());
      m.put("lastSyncedAt", ti.getLastSyncedAt());
      m.put("createdAt", ti.getCreatedAt());
      m.put("updatedAt", ti.getUpdatedAt());
      return m;
   }

   private Map<String, Object> maskAuth(Map<String, Object> auth) {
      if (auth == null) {
         return Map.of();
      } else {
         Map<String, Object> out = new LinkedHashMap<>();

         for (Entry<String, Object> e : auth.entrySet()) {
            String k = e.getKey().toLowerCase(Locale.ROOT);
            if (!k.contains("password") && !k.contains("secret") && !k.contains("token") && !k.contains("apikey")) {
               out.put(e.getKey(), e.getValue());
            } else {
               out.put(e.getKey(), e.getValue() != null && !String.valueOf(e.getValue()).isBlank() ? "******" : "");
            }
         }

         return out;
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

   private static Long toLong(Object o) {
      if (o == null) {
         return null;
      } else if (o instanceof Number n) {
         return n.longValue();
      } else {
         try {
            return Long.parseLong(String.valueOf(o).trim());
         } catch (NumberFormatException var2) {
            return null;
         }
      }
   }

   @Generated
   public ToolInstanceService(
      final ToolInstanceRepository toolInstanceRepository, final ToolTypeRepository toolTypeRepository, final AdapterRegistry adapterRegistry
   ) {
      this.toolInstanceRepository = toolInstanceRepository;
      this.toolTypeRepository = toolTypeRepository;
      this.adapterRegistry = adapterRegistry;
   }
}
