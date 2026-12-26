package com.vuln.platform.service;

import com.vuln.platform.domain.SourceType;
import com.vuln.platform.domain.ToolType;
import com.vuln.platform.repository.SourceTypeRepository;
import com.vuln.platform.repository.ToolTypeRepository;
import com.vuln.platform.repository.VulnerabilityRepository;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import lombok.Generated;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SourceTypeService {
   private static final Pattern CODE_PATTERN = Pattern.compile("^[A-Z][A-Z0-9_]{0,31}$");
   private final SourceTypeRepository sourceTypeRepository;
   private final ToolTypeRepository toolTypeRepository;
   private final VulnerabilityRepository vulnerabilityRepository;

   public List<SourceType> listEnabled() {
      return this.sourceTypeRepository.findByEnabledTrueOrderBySortOrderAscIdAsc();
   }

   public Optional<SourceType> resolve(String raw) {
      return resolveIn(this.sourceTypeRepository.findAll(), raw, false);
   }

   public Optional<SourceType> resolveEnabled(String raw) {
      return resolveIn(this.sourceTypeRepository.findAll(), raw, true);
   }

   public Optional<Long> resolveEnabledId(String raw) {
      return this.resolveEnabled(raw).map(SourceType::getId);
   }

   public String importHint() {
      List<SourceType> enabled = this.listEnabled();
      if (enabled.isEmpty()) {
         return "当前没有启用的漏洞类型，请先在「漏洞信息配置」中维护。";
      } else {
         List<String> parts = new ArrayList<>();

         for (SourceType st : enabled) {
            if (st.getName() != null && st.getName().equalsIgnoreCase(st.getCode())) {
               parts.add(st.getCode());
            } else {
               parts.add(st.getName() + "（" + st.getCode() + "）");
            }
         }

         return "Excel「来源类型」填写已启用漏洞类型的编码或名称：" + String.join("、", parts) + "。留空默认渗透测试。";
      }
   }

   @Transactional(
      readOnly = true
   )
   public Map<String, Object> adminCatalog() {
      List<SourceType> types = this.sourceTypeRepository
         .findAll()
         .stream()
         .sorted(
            Comparator.<SourceType, Integer>comparing(s -> s.getSortOrder() == null ? 0 : s.getSortOrder())
               .thenComparing(s -> s.getId() == null ? 0L : s.getId())
         )
         .toList();
      List<Map<String, Object>> items = new ArrayList<>();

      for (SourceType st : types) {
         Map<String, Object> m = this.toView(st);
         m.put("usedByVulns", this.vulnerabilityRepository.countBySourceTypeId(st.getId()));
         m.put("usedByTools", this.toolTypeRepository.countBySourceTypeId(st.getId()));
         items.add(m);
      }

      List<Map<String, Object>> toolMaps = new ArrayList<>();

      for (ToolType tt : this.toolTypeRepository
         .findAll()
         .stream()
         .sorted(Comparator.comparing(ToolType::getName, Comparator.nullsLast(String::compareTo)))
         .toList()) {
         Map<String, Object> m = new LinkedHashMap<>();
         m.put("id", tt.getId());
         m.put("code", tt.getCode());
         m.put("name", tt.getName());
         m.put("adapterCode", tt.getAdapterCode());
         m.put("sourceTypeId", tt.getSourceTypeId());
         toolMaps.add(m);
      }

      Map<String, Object> out = new LinkedHashMap<>();
      out.put("items", items);
      out.put("toolMaps", toolMaps);
      out.put("importHint", this.importHint());
      return out;
   }

   @Transactional
   public Map<String, Object> saveCatalog(Map<String, Object> body) {
      List<Map<String, Object>> itemPayloads = asMapList(body.get("items"));
      if (itemPayloads.isEmpty()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "至少保留一种漏洞类型");
      } else {
         List<SourceType> existing = this.sourceTypeRepository.findAll();
         Map<Long, SourceType> byId = new HashMap<>();

         for (SourceType st : existing) {
            byId.put(st.getId(), st);
         }

         Set<Long> keepIds = new HashSet<>();
         Set<String> seenCodes = new HashSet<>();
         Set<String> seenKeys = new HashSet<>();
         int enabledCount = 0;
         OffsetDateTime now = OffsetDateTime.now();

         for (Map<String, Object> row : itemPayloads) {
            Long id = toLong(row.get("id"));
            SourceType st = id == null ? new SourceType() : byId.get(id);
            if (id != null && st == null) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "漏洞类型不存在：" + id);
            }

            boolean builtIn = id != null && Boolean.TRUE.equals(st.getBuiltIn());
            String code = upper(str(row.get("code")));
            if (code == null) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "漏洞类型编码不能为空");
            }

            if (!CODE_PATTERN.matcher(code).matches()) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "编码须为字母开头的大写字母/数字/下划线：" + code);
            }

            if (builtIn && !code.equalsIgnoreCase(st.getCode())) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "预置类型编码不可修改：" + st.getCode());
            }

            if (!seenCodes.add(code)) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "漏洞类型编码重复：" + code);
            }

            String name = str(row.get("name"));
            if (name == null) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "漏洞类型名称不能为空");
            }

            boolean enabled = row.get("enabled") == null || Boolean.parseBoolean(String.valueOf(row.get("enabled")));
            if (enabled) {
               enabledCount++;
            }

            Set<String> ownKeys = new HashSet<>();
            ownKeys.add(normalizeKey(code));
            ownKeys.add(normalizeKey(name));
            ownKeys.remove("");

            for (String k : ownKeys) {
               if (!seenKeys.add(k)) {
                  throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "漏洞类型「" + name + "」的编码或名称与其它类型重复");
               }
            }

            if (st.getCreatedAt() == null) {
               st.setCreatedAt(now);
               st.setBuiltIn(false);
            }

            st.setCode(code);
            st.setName(name);
            st.setEnabled(enabled);
            Integer sort = toInt(row.get("sortOrder"));
            st.setSortOrder(sort == null ? 0 : sort);
            this.sourceTypeRepository.save(st);
            if (st.getId() != null) {
               keepIds.add(st.getId());
            }
         }

         if (enabledCount == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "至少启用一种漏洞类型");
         } else {
            for (SourceType stx : existing) {
               if (!keepIds.contains(stx.getId())) {
                  if (Boolean.TRUE.equals(stx.getBuiltIn())) {
                     throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "预置漏洞类型不可删除：" + stx.getName());
                  }

                  long vulns = this.vulnerabilityRepository.countBySourceTypeId(stx.getId());
                  long tools = this.toolTypeRepository.countBySourceTypeId(stx.getId());
                  if (vulns > 0L || tools > 0L) {
                     throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "漏洞类型「" + stx.getName() + "」仍被 " + vulns + " 条漏洞 / " + tools + " 个工具类型引用，请先停用或改映射"
                     );
                  }

                  this.sourceTypeRepository.delete(stx);
               }
            }

            Object rawToolMaps = body.get("toolMaps");
            List<Map<String, Object>> toolMaps;
            if (rawToolMaps instanceof List<?> list) {
               toolMaps = list.stream().filter(x -> x instanceof Map).map(x -> (Map<String, Object>)x).toList();
            } else {
               toolMaps = List.of();
            }
            Set<Long> validTypeIds = new HashSet<>();

            for (SourceType stxx : this.sourceTypeRepository.findAll()) {
               validTypeIds.add(stxx.getId());
            }

            for (Map<String, Object> row : toolMaps) {
               Long toolTypeId = toLong(row.get("id"));
               Long sourceTypeId = toLong(row.get("sourceTypeId"));
               if (toolTypeId != null) {
                  ToolType tt = (ToolType)this.toolTypeRepository
                     .findById(toolTypeId)
                     .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "工具类型不存在：" + toolTypeId));
                  if (sourceTypeId != null && !validTypeIds.contains(sourceTypeId)) {
                     throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "工具「" + tt.getName() + "」映射的漏洞类型无效");
                  }

                  tt.setSourceTypeId(sourceTypeId);
                  this.toolTypeRepository.save(tt);
               }
            }

            return this.adminCatalog();
         }
      }
   }

   public static Optional<SourceType> resolveIn(List<SourceType> catalog, String raw, boolean enabledOnly) {
      String key = normalizeKey(raw);
      if (!key.isEmpty() && catalog != null && !catalog.isEmpty()) {
         SourceType byCode = null;
         SourceType byName = null;

         for (SourceType st : catalog) {
            if (st != null && (!enabledOnly || Boolean.TRUE.equals(st.getEnabled()))) {
               if (key.equals(normalizeKey(st.getCode()))) {
                  byCode = prefer(byCode, st);
               } else if (key.equals(normalizeKey(st.getName()))) {
                  byName = prefer(byName, st);
               }
            }
         }

         return byCode != null ? Optional.of(byCode) : Optional.ofNullable(byName);
      } else {
         return Optional.empty();
      }
   }

   public static String normalizeKey(String raw) {
      if (raw == null) {
         return "";
      } else {
         StringBuilder sb = new StringBuilder(raw.length());

         for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c != ' ' && c != '\t' && c != '\n' && c != '\r' && c != 12288 && c != '-' && c != '_' && c != '/') {
               sb.append(c);
            }
         }

         return sb.toString().toUpperCase(Locale.ROOT);
      }
   }

   private static SourceType prefer(SourceType a, SourceType b) {
      if (a == null) {
         return b;
      } else {
         int sa = a.getSortOrder() == null ? 0 : a.getSortOrder();
         int sb = b.getSortOrder() == null ? 0 : b.getSortOrder();
         if (sa != sb) {
            return sa < sb ? a : b;
         } else {
            long ia = a.getId() == null ? 0L : a.getId();
            long ib = b.getId() == null ? 0L : b.getId();
            return ia <= ib ? a : b;
         }
      }
   }

   private Map<String, Object> toView(SourceType st) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", st.getId());
      m.put("code", st.getCode());
      m.put("name", st.getName());
      m.put("sortOrder", st.getSortOrder());
      m.put("enabled", Boolean.TRUE.equals(st.getEnabled()));
      m.put("builtIn", Boolean.TRUE.equals(st.getBuiltIn()));
      return m;
   }

   private static List<Map<String, Object>> asMapList(Object raw) {
      if (raw instanceof List<?> list) {
         ArrayList out = new ArrayList();

         for (Object o : list) {
            if (o instanceof Map<?, ?> m) {
               out.add(m);
            }
         }

         return out;
      } else {
         return List.of();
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

   private static String upper(String s) {
      return s == null ? null : s.toUpperCase(Locale.ROOT);
   }

   private static Long toLong(Object o) {
      if (o == null || String.valueOf(o).isBlank()) {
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

   private static Integer toInt(Object o) {
      if (o == null || String.valueOf(o).isBlank()) {
         return null;
      } else if (o instanceof Number n) {
         return n.intValue();
      } else {
         try {
            return Integer.parseInt(String.valueOf(o).trim());
         } catch (NumberFormatException var2) {
            return null;
         }
      }
   }

   @Generated
   public SourceTypeService(
      final SourceTypeRepository sourceTypeRepository, final ToolTypeRepository toolTypeRepository, final VulnerabilityRepository vulnerabilityRepository
   ) {
      this.sourceTypeRepository = sourceTypeRepository;
      this.toolTypeRepository = toolTypeRepository;
      this.vulnerabilityRepository = vulnerabilityRepository;
   }
}
