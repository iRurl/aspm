package com.vuln.platform.service;

import com.vuln.platform.domain.IngestResult;
import com.vuln.platform.domain.RegulatoryVuln;
import com.vuln.platform.domain.RegulatoryVulnHit;
import com.vuln.platform.domain.ScanFinding;
import com.vuln.platform.domain.ScanTask;
import com.vuln.platform.domain.SyncJob;
import com.vuln.platform.domain.TaskGatePolicy;
import com.vuln.platform.domain.TaskGateTriggerLog;
import com.vuln.platform.domain.Vulnerability;
import com.vuln.platform.repository.RegulatoryVulnHitRepository;
import com.vuln.platform.repository.RegulatoryVulnRepository;
import com.vuln.platform.repository.ScanFindingRepository;
import com.vuln.platform.repository.ScanTaskRepository;
import com.vuln.platform.repository.SyncJobRepository;
import com.vuln.platform.repository.TaskGatePolicyRepository;
import com.vuln.platform.repository.TaskGateTriggerLogRepository;
import com.vuln.platform.repository.VulnerabilityRepository;
import com.vuln.platform.util.SeverityLevels;
import com.vuln.platform.util.VulnSourceIdentity;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TaskGateService {
   @Generated
   private static final Logger log = LoggerFactory.getLogger(TaskGateService.class);
   private final TaskGatePolicyRepository taskGatePolicyRepository;
   private final ScanTaskRepository scanTaskRepository;
   private final SyncJobRepository syncJobRepository;
   private final ScanFindingRepository scanFindingRepository;
   private final VulnerabilityRepository vulnerabilityRepository;
   private final TaskGateTriggerLogRepository taskGateTriggerLogRepository;
   private final RegulatoryVulnHitRepository regulatoryVulnHitRepository;
   private final RegulatoryVulnRepository regulatoryVulnRepository;

   @Transactional
   public void evaluateAfterIngest(ScanTask task, SyncJob job) {
      if (task != null && job != null) {
         OffsetDateTime now = OffsetDateTime.now();
         if (task.getStatus() != null && "FAILED".equalsIgnoreCase(task.getStatus().trim())) {
            this.clearGate(task, job, now);
         } else {
            OffsetDateTime at = task.getFinishedAt() != null ? task.getFinishedAt() : now;
            List<TaskGatePolicy> matched = this.matchingPolicies(task, at);
            if (matched.isEmpty()) {
               this.writeGate(task, job, "PASS", null, List.of(), "检测任务门禁策略通过", 0, now);
            } else {
               List<String> failReasons = new ArrayList<>();
               List<Long> failIds = new ArrayList<>();
               int hit = 0;

               for (TaskGatePolicy policy : matched) {
                  List<Vulnerability> counted = this.collectCounted(task, job, policy);
                  TaskGateService.FailOutcome outcome = this.applyFailRules(policy, counted);
                  if (outcome.fail) {
                     failIds.add(policy.getId());
                     failReasons.add(withPolicyName(policy, outcome.reason));
                     hit += outcome.hitCount;
                     this.recordTrigger(policy, task, job, outcome, now);
                  }
               }

               if (failIds.isEmpty()) {
                  this.writeGate(task, job, "PASS", null, List.of(), "检测任务门禁策略通过", 0, now);
               } else {
                  this.writeGate(task, job, "FAIL", failIds.get(0), failIds, joinReasons(failReasons), hit, now);
               }
            }
         }
      }
   }

   private void writeGate(ScanTask task, SyncJob job, String result, Long policyId, List<Long> policyIds, String reason, int hit, OffsetDateTime now) {
      List<Long> ids = policyIds == null ? List.of() : List.copyOf(policyIds);
      task.setGateResult(result);
      task.setGatePolicyId(policyId);
      task.setGatePolicyIds(ids.isEmpty() ? null : ids);
      task.setGateReason(reason);
      task.setGateHitCount(hit);
      task.setGateEvaluatedAt(now);
      job.setGateResult(result);
      job.setGatePolicyId(policyId);
      job.setGatePolicyIds(ids.isEmpty() ? null : ids);
      job.setGateReason(reason);
      job.setGateHitCount(hit);
      job.setGateEvaluatedAt(now);
      this.scanTaskRepository.save(task);
      this.syncJobRepository.save(job);
      log.info("scanTask {} gate {} policies={} hits={} reason={}", new Object[]{task.getId(), result, ids, hit, reason});
   }

   List<TaskGatePolicy> matchingPolicies(ScanTask task, OffsetDateTime at) {
      List<TaskGatePolicy> out = new ArrayList<>();

      for (TaskGatePolicy p : this.taskGatePolicyRepository.findByEnabledTrueOrderByIdAsc()) {
         if (inEffectiveWindow(p, at) && scopeMatches(p, task) && repoBranchMatches(p, task)) {
            out.add(p);
         }
      }

      return out;
   }

   static String joinReasons(List<String> reasons) {
      String joined = String.join("；", reasons);
      return joined.length() <= 2048 ? joined : joined.substring(0, 2048);
   }

   private void recordTrigger(TaskGatePolicy policy, ScanTask task, SyncJob job, TaskGateService.FailOutcome outcome, OffsetDateTime at) {
      TaskGateTriggerLog row = new TaskGateTriggerLog();
      row.setPolicyId(policy.getId());
      row.setScanTaskId(task.getId());
      row.setSyncJobId(job.getId());
      row.setTaskName(task.getName());
      row.setTriggeredAt(at);
      row.setResult("FAIL");
      String reason = outcome.reason() == null ? "" : outcome.reason().trim();
      row.setReason(reason.length() <= 2048 ? reason : reason.substring(0, 2048));
      row.setHitCount(outcome.hitCount());
      row.setCountScope(policy.getCountScope());
      this.taskGateTriggerLogRepository.save(row);
   }

   private List<Vulnerability> collectCounted(ScanTask task, SyncJob job, TaskGatePolicy policy) {
      String scope = normalizeCountScope(policy.getCountScope());
      List<ScanFinding> findings;
      if ("THIS_JOB".equals(scope)) {
         findings = this.scanFindingRepository.findBySyncJobId(job.getId());
      } else {
         findings = this.scanFindingRepository.findByScanTaskId(task.getId());
      }

      Set<Long> ids = new LinkedHashSet<>();

      for (ScanFinding f : findings) {
         if (f.getVulnerabilityId() != null) {
            if ("THIS_JOB".equals(scope)) {
               IngestResult r = f.getIngestResult();
               if (r != IngestResult.INSERTED && r != IngestResult.UPDATED) {
                  continue;
               }
            }

            ids.add(f.getVulnerabilityId());
         }
      }

      if (ids.isEmpty()) {
         return List.of();
      } else {
         List<Vulnerability> out = new ArrayList<>();

         for (Vulnerability v : this.vulnerabilityRepository.findAllById(ids)) {
            if (v.getDeletedAt() == null
               && statusInScope(v, scope)
               && (!policy.isHonorBaseline() || !v.isInBaseline())
               && (!policy.isHonorWhitelist() || !VulnTrackExemption.isWhitelistedEffective(v))) {
               out.add(v);
            }
         }

         return out;
      }
   }

   private static boolean statusInScope(Vulnerability v, String countScope) {
      String st = v.getDispositionStatus() == null ? "" : v.getDispositionStatus().trim().toUpperCase(Locale.ROOT);

      return switch (countScope) {
         case "THIS_JOB" -> true;
         case "OPEN" -> !VulnDuplicateGuard.isClosedLike(v);
         default -> "PENDING".equals(st);
      };
   }

   private TaskGateService.FailOutcome applyFailRules(TaskGatePolicy policy, List<Vulnerability> counted) {
      List<Map<String, Object>> rules = policy.getFailRules();
      if (rules != null && !rules.isEmpty()) {
         boolean and = "AND".equalsIgnoreCase(policy.getFailCombine());
         List<String> reasons = new ArrayList<>();
         int hit = 0;
         int evaluated = 0;
         int tripped = 0;

         for (Map<String, Object> rule : rules) {
            if (rule != null) {
               TaskGateService.RuleEval ev = this.evalRule(rule, counted, policy.getCountScope());
               if (ev != null) {
                  evaluated++;
                  if (ev.tripped) {
                     tripped++;
                     hit += ev.count;
                     reasons.add(ev.reason);
                  }
               }
            }
         }

         if (evaluated == 0) {
            return new TaskGateService.FailOutcome(false, "通过（未配置有效失败条件）", 0);
         } else {
            boolean fail = and ? tripped == evaluated : tripped > 0;
            if (!fail) {
               String how = and ? "未同时满足全部条件" : "未触发失败条件";
               return new TaskGateService.FailOutcome(false, "通过（" + scopeLabel(policy.getCountScope()) + how + "）", 0);
            } else {
               String joiner = and ? " 且 " : "；";
               return new TaskGateService.FailOutcome(true, String.join(joiner, reasons), hit);
            }
         }
      } else {
         return new TaskGateService.FailOutcome(false, "通过（未配置失败条件）", 0);
      }
   }

   static String withPolicyName(TaskGatePolicy policy, String reason) {
      String name = policy.getName() != null && !policy.getName().isBlank() ? policy.getName().trim() : "#" + policy.getId();
      String body = reason == null ? "" : reason.trim();
      String full = "策略「" + name + "」：" + body;
      return full.length() <= 512 ? full : full.substring(0, 512);
   }

   private TaskGateService.RuleEval evalRule(Map<String, Object> rule, List<Vulnerability> counted, String countScope) {
      String type = normalizeRuleType(rule);
      int gt = parseGt(rule.get("gt"));
      String scope = scopeLabel(countScope);

      return switch (type) {
         case "SEVERITY_COUNT" -> {
            List<String> sevs = parseSeverities(rule.get("severities"));
            if (sevs.isEmpty()) {
               yield null;
            } else {
               int sum = 0;

               for (Vulnerability v : counted) {
                  String sev = SeverityLevels.normalize(v.getSeverityLevel());
                  if (sev != null && sevs.contains(sev)) {
                     sum++;
                  }
               }

               String labels = sevs.stream().map(TaskGateService::severityLabel).reduce((a, b) -> a + "/" + b).orElse("");
               yield new TaskGateService.RuleEval(sum > gt, scope + " " + labels + " " + sum + " 条，超过阈值 " + gt, sum);
            }
         }
         case "REGULATORY_COUNT" -> {
            int sum = 0;

            for (Vulnerability v : counted) {
               if (v.isRegulatory()) {
                  sum++;
               }
            }

            yield new TaskGateService.RuleEval(sum > gt, scope + " 监管漏洞 " + sum + " 条，超过阈值 " + gt, sum);
         }
         case "TITLE_CONTAINS" -> containsEval(counted, "title", strVal(rule.get("value")), gt, scope, "名称包含");
         case "VENDOR_CONTAINS" -> containsEval(counted, "vendor", strVal(rule.get("value")), gt, scope, "编号包含");
         case "CVE_CONTAINS" -> containsEval(counted, "cve", strVal(rule.get("value")), gt, scope, "CVE包含");
         case "LOCATION_CONTAINS" -> containsEval(counted, "location", strVal(rule.get("value")), gt, scope, "位置包含");
         case "CWE_CONTAINS" -> containsEval(counted, "cwe", strVal(rule.get("value")), gt, scope, "CWE包含");
         case "CNVD_CONTAINS" -> containsEval(counted, "cnvd", strVal(rule.get("value")), gt, scope, "CNVD包含");
         case "CNNVD_CONTAINS" -> containsEval(counted, "cnnvd", strVal(rule.get("value")), gt, scope, "CNNVD包含");
         case "GHSA_CONTAINS" -> containsEval(counted, "ghsa", strVal(rule.get("value")), gt, scope, "GHSA包含");
         case "TYPE_CONTAINS" -> containsEval(counted, "type", strVal(rule.get("value")), gt, scope, "类型包含");
         case "COMPONENT_CONTAINS" -> containsEval(counted, "component", strVal(rule.get("value")), gt, scope, "组件包含");
         case "DESC_CONTAINS" -> containsEval(counted, "desc", strVal(rule.get("value")), gt, scope, "描述包含");
         case "FINGERPRINT_CONTAINS" -> containsEval(counted, "fingerprint", strVal(rule.get("value")), gt, scope, "指纹包含");
         case "REGULATORY_SOURCE_CONTAINS" -> containsEval(counted, "regSource", strVal(rule.get("value")), gt, scope, "监管来源包含");
         case "REGULATORY_NO_CONTAINS" -> this.regulatoryNoContains(counted, strVal(rule.get("value")), gt, scope);
         default -> null;
      };
   }

   private TaskGateService.RuleEval regulatoryNoContains(List<Vulnerability> counted, String keyword, int gt, String scope) {
      if (keyword == null) {
         return null;
      } else {
         String needle = keyword.toLowerCase(Locale.ROOT);
         Map<Long, StringBuilder> hay = new HashMap<>();
         if (!counted.isEmpty()) {
            List<Long> ids = new ArrayList<>();

            for (Vulnerability v : counted) {
               if (v.getId() != null) {
                  ids.add(v.getId());
               }
            }

            if (!ids.isEmpty()) {
               List<RegulatoryVulnHit> hits = this.regulatoryVulnHitRepository.findByVulnerabilityIdIn(ids);
               Set<Long> catIds = new LinkedHashSet<>();

               for (RegulatoryVulnHit h : hits) {
                  if (h.getRegulatoryId() != null) {
                     catIds.add(h.getRegulatoryId());
                  }
               }

               Map<Long, RegulatoryVuln> cats = new HashMap<>();
               if (!catIds.isEmpty()) {
                  for (RegulatoryVuln r : this.regulatoryVulnRepository.findAllById(catIds)) {
                     cats.put(r.getId(), r);
                  }
               }

               for (RegulatoryVulnHit hx : hits) {
                  RegulatoryVuln c = cats.get(hx.getRegulatoryId());
                  if (c != null) {
                     StringBuilder sb = hay.computeIfAbsent(hx.getVulnerabilityId(), k -> new StringBuilder());
                     appendHay(sb, c.getRegNo());
                     appendHay(sb, c.getVendorVulnId());
                     appendHay(sb, c.getCveId());
                     appendHay(sb, c.getCnvdId());
                     appendHay(sb, c.getCnnvdId());
                  }
               }
            }
         }

         int sum = 0;

         for (Vulnerability vx : counted) {
            StringBuilder sb = hay.computeIfAbsent(vx.getId(), k -> new StringBuilder());
            appendHay(sb, vx.getRegulatorySource());
            if (sb.toString().toLowerCase(Locale.ROOT).contains(needle)) {
               sum++;
            }
         }

         return new TaskGateService.RuleEval(sum > gt, scope + " 监管编号包含「" + keyword + "」" + sum + " 条，超过阈值 " + gt, sum);
      }
   }

   private static void appendHay(StringBuilder sb, String part) {
      if (part != null && !part.isBlank()) {
         sb.append(' ').append(part.trim());
      }
   }

   private static TaskGateService.RuleEval containsEval(List<Vulnerability> counted, String field, String keyword, int gt, String scope, String label) {
      if (keyword == null) {
         return null;
      } else {
         String needle = keyword.toLowerCase(Locale.ROOT);
         int sum = 0;

         for (Vulnerability v : counted) {
            String hay = switch (field) {
               case "vendor" -> v.getVendorVulnId();
               case "cve" -> v.getCveId();
               case "location" -> v.getLocation();
               case "cwe" -> v.getCweId();
               case "cnvd" -> v.getCnvdId();
               case "cnnvd" -> v.getCnnvdId();
               case "ghsa" -> v.getGhsaId();
               case "type" -> v.getVulnType();
               case "component" -> joinHay(v.getComponentName(), v.getAffectedComponent());
               case "desc" -> v.getDescription();
               case "fingerprint" -> v.getFingerprint();
               case "regSource" -> v.getRegulatorySource();
               default -> v.getTitle();
            };
            if (hay != null && hay.toLowerCase(Locale.ROOT).contains(needle)) {
               sum++;
            }
         }

         return new TaskGateService.RuleEval(sum > gt, scope + " " + label + "「" + keyword + "」" + sum + " 条，超过阈值 " + gt, sum);
      }
   }

   static String normalizeRuleType(Map<String, Object> rule) {
      String t = strVal(rule.get("type"));
      if (t == null) {
         return parseSeverities(rule.get("severities")).isEmpty() ? "TITLE_CONTAINS" : "SEVERITY_COUNT";
      } else {
         String var2 = t.toUpperCase(Locale.ROOT);

         return switch (var2) {
            case "SEVERITY", "SEVERITY_COUNT", "LEVEL" -> "SEVERITY_COUNT";
            case "REGULATORY", "REGULATORY_COUNT", "IS_REGULATORY" -> "REGULATORY_COUNT";
            case "TITLE", "TITLE_CONTAINS", "NAME" -> "TITLE_CONTAINS";
            case "VENDOR", "VENDOR_CONTAINS", "VENDOR_VULN_ID" -> "VENDOR_CONTAINS";
            case "CVE", "CVE_CONTAINS" -> "CVE_CONTAINS";
            case "LOCATION", "LOCATION_CONTAINS" -> "LOCATION_CONTAINS";
            case "CWE", "CWE_CONTAINS" -> "CWE_CONTAINS";
            case "CNVD", "CNVD_CONTAINS" -> "CNVD_CONTAINS";
            case "CNNVD", "CNNVD_CONTAINS" -> "CNNVD_CONTAINS";
            case "GHSA", "GHSA_CONTAINS" -> "GHSA_CONTAINS";
            case "TYPE", "TYPE_CONTAINS", "VULN_TYPE" -> "TYPE_CONTAINS";
            case "COMPONENT", "COMPONENT_CONTAINS" -> "COMPONENT_CONTAINS";
            case "DESC", "DESC_CONTAINS", "DESCRIPTION", "DESCRIPTION_CONTAINS" -> "DESC_CONTAINS";
            case "FINGERPRINT", "FINGERPRINT_CONTAINS" -> "FINGERPRINT_CONTAINS";
            case "REGULATORY_SOURCE", "REGULATORY_SOURCE_CONTAINS" -> "REGULATORY_SOURCE_CONTAINS";
            case "REGULATORY_NO", "REGULATORY_NO_CONTAINS", "REG_NO" -> "REGULATORY_NO_CONTAINS";
            default -> t.toUpperCase(Locale.ROOT);
         };
      }
   }

   static boolean isCountOnlyRule(String type) {
      return "SEVERITY_COUNT".equals(type) || "REGULATORY_COUNT".equals(type);
   }

   static String normalizeFailCombine(String raw) {
      return raw != null && "AND".equalsIgnoreCase(raw.trim()) ? "AND" : "OR";
   }

   private static String strVal(Object v) {
      if (v == null) {
         return null;
      } else {
         String s = String.valueOf(v).trim();
         return !s.isEmpty() && !"null".equalsIgnoreCase(s) ? s : null;
      }
   }

   private static String joinHay(String a, String b) {
      if (a == null || a.isBlank()) {
         return b;
      } else {
         return b != null && !b.isBlank() ? a + " " + b : a;
      }
   }

   static boolean inEffectiveWindow(TaskGatePolicy p, OffsetDateTime at) {
      if (at == null) {
         at = OffsetDateTime.now();
      }

      return p.getEffectiveFrom() != null && at.isBefore(p.getEffectiveFrom()) ? false : p.getEffectiveTo() == null || !at.isAfter(p.getEffectiveTo());
   }

   static boolean scopeMatches(TaskGatePolicy p, ScanTask task) {
      if (p.getScopeType() == null) {
         return true;
      } else {
         Long sid = p.getScopeId();
         if (sid == null) {
            return false;
         } else {
            return switch (p.getScopeType()) {
               case PROJECT -> sid.equals(task.getProjectAssetId());
               case APP_SYSTEM -> sid.equals(task.getAppSystemId());
               case APP_SUBSYSTEM -> sid.equals(task.getAppSubsystemId());
            };
         }
      }
   }

   static boolean repoBranchMatches(TaskGatePolicy p, ScanTask task) {
      String wantUrl = VulnSourceIdentity.blankToNull(p.getRepoUrl());
      String wantBranch = VulnSourceIdentity.blankToNull(p.getRepoBranch());
      if (wantUrl != null) {
         String taskUrl = VulnSourceIdentity.normalizeRepoUrl(task.getRepoUrl());
         if (!VulnSourceIdentity.normalizeRepoUrl(wantUrl).equals(taskUrl)) {
            return false;
         }
      }

      if (wantBranch != null) {
         String taskBranch = VulnSourceIdentity.normalizeBranch(task.getRepoBranch());
         if (!VulnSourceIdentity.normalizeBranch(wantBranch).equals(taskBranch)) {
            return false;
         }
      }

      return true;
   }

   private void clearGate(ScanTask task, SyncJob job, OffsetDateTime now) {
      task.setGateResult(null);
      task.setGatePolicyId(null);
      task.setGatePolicyIds(null);
      task.setGateReason(null);
      task.setGateHitCount(null);
      task.setGateEvaluatedAt(now);
      job.setGateResult(null);
      job.setGatePolicyId(null);
      job.setGatePolicyIds(null);
      job.setGateReason(null);
      job.setGateHitCount(null);
      job.setGateEvaluatedAt(now);
      this.scanTaskRepository.save(task);
      this.syncJobRepository.save(job);
   }

   static String normalizeCountScope(String raw) {
      if (raw != null && !raw.isBlank()) {
         String n = raw.trim().toUpperCase(Locale.ROOT);

         return switch (n) {
            case "OPEN", "UNCLOSED" -> "OPEN";
            case "THIS_JOB", "THISJOB", "CURRENT_JOB" -> "THIS_JOB";
            default -> "PENDING";
         };
      } else {
         return "THIS_JOB";
      }
   }

   private static String scopeLabel(String countScope) {
      String var1 = normalizeCountScope(countScope);

      return switch (var1) {
         case "OPEN" -> "未关闭";
         case "THIS_JOB" -> "本次入库";
         default -> "未处置";
      };
   }

   private static String severityLabel(String code) {
      return switch (code) {
         case "CRITICAL" -> "严重";
         case "HIGH" -> "高危";
         case "MEDIUM" -> "中危";
         case "LOW" -> "低危";
         default -> code;
      };
   }

   private static List<String> parseSeverities(Object raw) {
      List<String> out = new ArrayList<>();
      if (raw instanceof List) {
         for (Object o : (List)raw) {
            String n = SeverityLevels.normalize(String.valueOf(o));
            if (n != null && List.of("CRITICAL", "HIGH", "MEDIUM", "LOW").contains(n) && !out.contains(n)) {
               out.add(n);
            }
         }

         return out;
      } else {
         return out;
      }
   }

   private static int parseGt(Object raw) {
      if (raw instanceof Number n) {
         return n.intValue();
      } else if (raw == null) {
         return 0;
      } else {
         try {
            return Integer.parseInt(String.valueOf(raw).trim());
         } catch (NumberFormatException var2) {
            return 0;
         }
      }
   }

   @Generated
   public TaskGateService(
      final TaskGatePolicyRepository taskGatePolicyRepository,
      final ScanTaskRepository scanTaskRepository,
      final SyncJobRepository syncJobRepository,
      final ScanFindingRepository scanFindingRepository,
      final VulnerabilityRepository vulnerabilityRepository,
      final TaskGateTriggerLogRepository taskGateTriggerLogRepository,
      final RegulatoryVulnHitRepository regulatoryVulnHitRepository,
      final RegulatoryVulnRepository regulatoryVulnRepository
   ) {
      this.taskGatePolicyRepository = taskGatePolicyRepository;
      this.scanTaskRepository = scanTaskRepository;
      this.syncJobRepository = syncJobRepository;
      this.scanFindingRepository = scanFindingRepository;
      this.vulnerabilityRepository = vulnerabilityRepository;
      this.taskGateTriggerLogRepository = taskGateTriggerLogRepository;
      this.regulatoryVulnHitRepository = regulatoryVulnHitRepository;
      this.regulatoryVulnRepository = regulatoryVulnRepository;
   }

   private record FailOutcome(boolean fail, String reason, int hitCount) {
   }

   private record RuleEval(boolean tripped, String reason, int count) {
   }
}
