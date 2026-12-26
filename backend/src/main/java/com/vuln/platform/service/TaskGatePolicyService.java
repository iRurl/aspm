package com.vuln.platform.service;

import com.vuln.platform.domain.ScopeType;
import com.vuln.platform.domain.TaskGatePolicy;
import com.vuln.platform.domain.TaskGateTriggerLog;
import com.vuln.platform.repository.AppSubsystemRepository;
import com.vuln.platform.repository.AppSystemRepository;
import com.vuln.platform.repository.ProjectAssetRepository;
import com.vuln.platform.repository.TaskGatePolicyRepository;
import com.vuln.platform.repository.TaskGateTriggerLogRepository;
import com.vuln.platform.util.SeverityLevels;
import com.vuln.platform.util.VulnSourceIdentity;
import jakarta.persistence.criteria.Predicate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.Generated;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TaskGatePolicyService {
   private final TaskGatePolicyRepository taskGatePolicyRepository;
   private final TaskGateTriggerLogRepository taskGateTriggerLogRepository;
   private final ProjectAssetRepository projectAssetRepository;
   private final AppSystemRepository appSystemRepository;
   private final AppSubsystemRepository appSubsystemRepository;

   @Transactional(
      readOnly = true
   )
   public List<Map<String, Object>> list() {
      Map<Long, Long> counts = this.triggerCounts();
      return this.taskGatePolicyRepository.findAllByOrderByIdDesc().stream().map(p -> this.toView(p, counts.getOrDefault(p.getId(), 0L))).toList();
   }

   @Transactional(
      readOnly = true
   )
   public Map<String, Object> get(Long id) {
      return this.toView(this.require(id), this.taskGateTriggerLogRepository.countByPolicyId(id));
   }

   @Transactional(
      readOnly = true
   )
   public Page<Map<String, Object>> listTriggers(Long policyId, String keyword, String from, String to, int page, int size) {
      this.require(policyId);
      int safeSize = Math.min(Math.max(size, 1), 100);
      int safePage = Math.max(page, 0);
      String kw = str(keyword);
      OffsetDateTime fromAt = blankToNull(from) == null ? null : parseTime(from);
      OffsetDateTime toAt = blankToNull(to) == null ? null : parseTime(to);
      Specification<TaskGateTriggerLog> spec = (root, query, cb) -> {
         List<Predicate> preds = new ArrayList<>();
         preds.add(cb.equal(root.get("policyId"), policyId));
         if (kw != null) {
            String pattern = "%" + kw.toLowerCase(Locale.ROOT) + "%";
            List<Predicate> or = new ArrayList<>();
            or.add(cb.like(cb.lower(cb.coalesce(root.get("taskName"), "")), pattern));
            or.add(cb.like(cb.lower(cb.coalesce(root.get("reason"), "")), pattern));
            Long idKw = longVal(kw);
            if (idKw != null) {
               or.add(cb.equal(root.get("scanTaskId"), idKw));
               or.add(cb.equal(root.get("syncJobId"), idKw));
            }

            preds.add(cb.or(or.toArray(Predicate[]::new)));
         }

         if (fromAt != null) {
            preds.add(cb.greaterThanOrEqualTo(root.get("triggeredAt"), fromAt));
         }

         if (toAt != null) {
            preds.add(cb.lessThanOrEqualTo(root.get("triggeredAt"), toAt));
         }

         return cb.and(preds.toArray(Predicate[]::new));
      };
      return this.taskGateTriggerLogRepository
         .findAll(spec, PageRequest.of(safePage, safeSize, Sort.by(Direction.DESC, new String[]{"triggeredAt"})))
         .map(this::toTriggerView);
   }

   @Transactional
   public Map<String, Object> create(Map<String, Object> body, Long userId) {
      TaskGatePolicy p = new TaskGatePolicy();
      OffsetDateTime now = OffsetDateTime.now();
      p.setCreatedAt(now);
      p.setCreatedBy(userId);
      this.apply(p, body);
      p.setUpdatedAt(now);
      return this.toView((TaskGatePolicy)this.taskGatePolicyRepository.save(p), 0L);
   }

   @Transactional
   public Map<String, Object> update(Long id, Map<String, Object> body) {
      TaskGatePolicy p = this.require(id);
      this.apply(p, body);
      p.setUpdatedAt(OffsetDateTime.now());
      TaskGatePolicy saved = (TaskGatePolicy)this.taskGatePolicyRepository.save(p);
      return this.toView(saved, this.taskGateTriggerLogRepository.countByPolicyId(saved.getId()));
   }

   @Transactional
   public void delete(Long id) {
      this.taskGatePolicyRepository.delete(this.require(id));
   }

   private TaskGatePolicy require(Long id) {
      return (TaskGatePolicy)this.taskGatePolicyRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "门禁策略不存在"));
   }

   private void apply(TaskGatePolicy p, Map<String, Object> body) {
      String name = str(body.get("name"));
      if (name == null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请填写策略名称");
      } else {
         p.setName(name);
         p.setEnabled(body.get("enabled") == null || bool(body.get("enabled")));
         ScopeType st = parseScopeType(str(body.get("scopeType")));
         Long scopeId = longVal(body.get("scopeId"));
         if (st != null && scopeId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择生效范围");
         } else {
            p.setScopeType(st);
            p.setScopeId(st == null ? null : scopeId);
            p.setRepoUrl(VulnSourceIdentity.blankToNull(str(body.get("repoUrl"))));
            p.setRepoBranch(VulnSourceIdentity.blankToNull(str(body.get("repoBranch"))));
            p.setEffectiveFrom(parseTime(body.get("effectiveFrom")));
            p.setEffectiveTo(parseTime(body.get("effectiveTo")));
            if (p.getEffectiveFrom() != null && p.getEffectiveTo() != null && p.getEffectiveTo().isBefore(p.getEffectiveFrom())) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "结束时间不能早于开始时间");
            } else {
               p.setCountScope(TaskGateService.normalizeCountScope(str(body.get("countScope"))));
               p.setHonorBaseline(body.get("honorBaseline") == null || bool(body.get("honorBaseline")));
               p.setHonorWhitelist(body.get("honorWhitelist") == null || bool(body.get("honorWhitelist")));
               p.setFailCombine(TaskGateService.normalizeFailCombine(str(body.get("failCombine"))));
               List<Map<String, Object>> rules = parseFailRules(body.get("failRules"));
               if (rules.isEmpty()) {
                  throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请至少配置一条失败条件");
               } else {
                  p.setFailRules(rules);
               }
            }
         }
      }
   }

   static List<Map<String, Object>> parseFailRules(Object raw) {
      List<Map<String, Object>> out = new ArrayList<>();
      if (!(raw instanceof List<?> list)) {
         return out;
      } else {
         Iterator var3 = list.iterator();

         while (true) {
            Map<String, Object> row;
            while (true) {
               if (!var3.hasNext()) {
                  return out;
               }

               if (var3.next() instanceof Map<?, ?> m) {
                  String type = TaskGateService.normalizeRuleType((Map<String, Object>)m);
                  int gt = 0;
                  Object gtRaw = m.get("gt");
                  if (gtRaw instanceof Number n) {
                     gt = Math.max(0, n.intValue());
                  } else if (gtRaw != null) {
                     try {
                        gt = Math.max(0, Integer.parseInt(String.valueOf(gtRaw).trim()));
                     } catch (NumberFormatException var16) {
                        gt = 0;
                     }
                  }

                  row = new LinkedHashMap<>();
                  row.put("type", type);
                  row.put("gt", gt);
                  if (!"SEVERITY_COUNT".equals(type)) {
                     if ("REGULATORY_COUNT".equals(type)) {
                        break;
                     }

                     String value = str(m.get("value"));
                     if (value != null) {
                        row.put("value", value);
                        break;
                     }
                  } else {
                     List<String> sevs = new ArrayList<>();
                     Object var13 = m.get("severities");
                     if (var13 instanceof List) {
                        for (Object o : (List)var13) {
                           String n = SeverityLevels.normalize(String.valueOf(o));
                           if (n != null && List.of("CRITICAL", "HIGH", "MEDIUM", "LOW").contains(n) && !sevs.contains(n)) {
                              sevs.add(n);
                           }
                        }
                     }

                     if (!sevs.isEmpty()) {
                        row.put("severities", sevs);
                        break;
                     }
                  }
               }
            }

            out.add(row);
         }
      }
   }

   public Map<String, Object> toView(TaskGatePolicy p) {
      return this.toView(p, this.taskGateTriggerLogRepository.countByPolicyId(p.getId()));
   }

   private Map<String, Object> toView(TaskGatePolicy p, long triggerCount) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", p.getId());
      m.put("name", p.getName());
      m.put("enabled", p.isEnabled());
      m.put("scopeType", p.getScopeType() == null ? null : p.getScopeType().name());
      m.put("scopeId", p.getScopeId());
      m.put("scopeName", this.resolveScopeName(p.getScopeType(), p.getScopeId()));
      m.put("repoUrl", p.getRepoUrl());
      m.put("repoBranch", p.getRepoBranch());
      m.put("effectiveFrom", p.getEffectiveFrom());
      m.put("effectiveTo", p.getEffectiveTo());
      m.put("countScope", p.getCountScope());
      m.put("honorBaseline", p.isHonorBaseline());
      m.put("honorWhitelist", p.isHonorWhitelist());
      m.put("failCombine", p.getFailCombine() == null ? "OR" : p.getFailCombine());
      m.put("failRules", p.getFailRules() == null ? List.of() : p.getFailRules());
      m.put("triggerCount", triggerCount);
      m.put("createdBy", p.getCreatedBy());
      m.put("createdAt", p.getCreatedAt());
      m.put("updatedAt", p.getUpdatedAt());
      return m;
   }

   private Map<String, Object> toTriggerView(TaskGateTriggerLog l) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", l.getId());
      m.put("policyId", l.getPolicyId());
      m.put("scanTaskId", l.getScanTaskId());
      m.put("syncJobId", l.getSyncJobId());
      m.put("taskName", l.getTaskName());
      m.put("triggeredAt", l.getTriggeredAt());
      m.put("result", l.getResult());
      m.put("reason", l.getReason());
      m.put("hitCount", l.getHitCount());
      m.put("countScope", l.getCountScope());
      return m;
   }

   private Map<Long, Long> triggerCounts() {
      Map<Long, Long> out = new HashMap<>();

      for (Object[] row : this.taskGateTriggerLogRepository.countGroupedByPolicyId()) {
         if (row[0] instanceof Number id && row[1] instanceof Number n) {
            out.put(id.longValue(), n.longValue());
         }
      }

      return out;
   }

   private String resolveScopeName(ScopeType scopeType, Long scopeId) {
      if (scopeType != null && scopeId != null) {
         return switch (scopeType) {
            case PROJECT -> (String)this.projectAssetRepository.findById(scopeId).map(a -> a.getName()).orElse("#" + scopeId);
            case APP_SYSTEM -> (String)this.appSystemRepository.findById(scopeId).map(a -> a.getName()).orElse("#" + scopeId);
            case APP_SUBSYSTEM -> (String)this.appSubsystemRepository.findById(scopeId).map(a -> a.getName()).orElse("#" + scopeId);
         };
      } else {
         return "全平台";
      }
   }

   private static ScopeType parseScopeType(String raw) {
      if (raw != null && !raw.isBlank() && !"ALL".equalsIgnoreCase(raw) && !"PLATFORM".equalsIgnoreCase(raw)) {
         try {
            return ScopeType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
         } catch (IllegalArgumentException var2) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "无效的范围类型");
         }
      } else {
         return null;
      }
   }

   private static String blankToNull(String raw) {
      return str(raw);
   }

   private static OffsetDateTime parseTime(Object raw) {
      if (raw == null) {
         return null;
      } else {
         String s = String.valueOf(raw).trim();
         if (!s.isEmpty() && !"null".equalsIgnoreCase(s)) {
            try {
               return OffsetDateTime.parse(s);
            } catch (Exception var5) {
               try {
                  return LocalDateTime.parse(s.replace(' ', 'T')).atOffset(ZoneOffset.ofHours(8));
               } catch (Exception var4) {
                  throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "时间格式无效");
               }
            }
         } else {
            return null;
         }
      }
   }

   private static String str(Object v) {
      if (v == null) {
         return null;
      } else {
         String s = String.valueOf(v).trim();
         return !s.isEmpty() && !"null".equalsIgnoreCase(s) ? s : null;
      }
   }

   private static Long longVal(Object v) {
      if (v == null || v instanceof String s && s.isBlank()) {
         return null;
      } else if (v instanceof Number n) {
         return n.longValue();
      } else {
         try {
            return Long.parseLong(String.valueOf(v).trim());
         } catch (NumberFormatException var2) {
            return null;
         }
      }
   }

   private static boolean bool(Object v) {
      return v instanceof Boolean b ? b : Boolean.parseBoolean(String.valueOf(v));
   }

   @Generated
   public TaskGatePolicyService(
      final TaskGatePolicyRepository taskGatePolicyRepository,
      final TaskGateTriggerLogRepository taskGateTriggerLogRepository,
      final ProjectAssetRepository projectAssetRepository,
      final AppSystemRepository appSystemRepository,
      final AppSubsystemRepository appSubsystemRepository
   ) {
      this.taskGatePolicyRepository = taskGatePolicyRepository;
      this.taskGateTriggerLogRepository = taskGateTriggerLogRepository;
      this.projectAssetRepository = projectAssetRepository;
      this.appSystemRepository = appSystemRepository;
      this.appSubsystemRepository = appSubsystemRepository;
   }
}
