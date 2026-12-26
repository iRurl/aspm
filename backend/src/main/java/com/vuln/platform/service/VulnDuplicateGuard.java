package com.vuln.platform.service;

import com.vuln.platform.domain.IngestSkipRule;
import com.vuln.platform.domain.ScopeType;
import com.vuln.platform.domain.Vulnerability;
import com.vuln.platform.repository.IngestSkipRuleRepository;
import com.vuln.platform.repository.VulnerabilityRepository;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.Map.Entry;
import lombok.Generated;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class VulnDuplicateGuard {
   public static final List<String> FIELD_CODES = List.of("tool_instance_id", "external_id", "vendor_vuln_id", "cve_id", "title", "fingerprint", "repo_branch");
   public static final Set<String> SUPPORTED_FIELDS = Set.copyOf(FIELD_CODES);
   private final IngestSkipRuleRepository ingestSkipRuleRepository;
   private final VulnerabilityRepository vulnerabilityRepository;

   public Optional<VulnDuplicateGuard.Hit> findHit(
      ScopeType preferredScopeHint, Long appSubsystemId, Long appSystemId, Long projectAssetId, VulnDuplicateGuard.FieldSnapshot fields, Long excludeVulnId
   ) {
      for (IngestSkipRule rule : this.ingestSkipRuleRepository.findByEnabledTrueOrderByPriorityAsc()) {
         Optional<Vulnerability> matched = this.matchRule(rule, appSubsystemId, appSystemId, projectAssetId, fields, excludeVulnId);
         if (matched.isPresent()) {
            return Optional.of(new VulnDuplicateGuard.Hit(rule, matched.get()));
         }
      }

      return Optional.empty();
   }

   public void requireNoDuplicate(Long appSubsystemId, Long appSystemId, Long projectAssetId, VulnDuplicateGuard.FieldSnapshot fields, Long excludeVulnId) {
      this.findHit(ScopeType.APP_SUBSYSTEM, appSubsystemId, appSystemId, projectAssetId, fields, excludeVulnId).ifPresent(hit -> {
         throw new ResponseStatusException(HttpStatus.CONFLICT, buildConflictMessage(hit.rule(), hit.existing()));
      });
   }

   public static boolean isClosedLike(Vulnerability vuln) {
      if (vuln != null && vuln.getDispositionStatus() != null) {
         String s = vuln.getDispositionStatus().trim().toUpperCase(Locale.ROOT);
         return "CLOSED".equals(s) || "FALSE_POSITIVE".equals(s) || "ACCEPTED".equals(s);
      } else {
         return false;
      }
   }

   public Optional<Vulnerability> matchRule(
      IngestSkipRule rule, Long appSubsystemId, Long appSystemId, Long projectAssetId, VulnDuplicateGuard.FieldSnapshot fields, Long excludeVulnId
   ) {
      if (rule != null && rule.isEnabled()) {
         List<String> matchFields = rule.getMatchFields();
         if (matchFields != null && !matchFields.isEmpty()) {
            Map<String, String> values = this.resolveValues(matchFields, fields);
            List<String> blankFields = new ArrayList<>();

            for (String f : matchFields) {
               String key = normalizeField(f);
               if (key != null && !values.containsKey(key)) {
                  blankFields.add(key);
               }
            }

            if (values.isEmpty()) {
               return Optional.empty();
            } else {
               Long scopeId = resolveScopeId(rule.getScopeType(), appSubsystemId, appSystemId, projectAssetId);
               if (scopeId == null && appSubsystemId == null) {
                  return Optional.empty();
               } else {
                  Specification<Vulnerability> spec = this.buildSpec(rule.getScopeType(), scopeId, appSubsystemId, values, blankFields, excludeVulnId, fields);
                  return this.vulnerabilityRepository.findAll(spec).stream().findFirst();
               }
            }
         } else {
            return Optional.empty();
         }
      } else {
         return Optional.empty();
      }
   }

   public Optional<Vulnerability> findSameBusinessKey(Long appSubsystemId, String appSubsystemVersion, String externalId, String cveId, Long excludeVulnId) {
      String external = blankToNull(externalId);
      String cve = blankToNull(cveId);
      if (appSubsystemId != null && (external != null || cve != null)) {
         String version = blankToNull(appSubsystemVersion);
         Specification<Vulnerability> spec = (root, query, cb) -> {
            List<Predicate> preds = new ArrayList<>();
            preds.add(cb.isNull(root.get("deletedAt")));
            preds.add(cb.equal(root.get("appSubsystemId"), appSubsystemId));
            if (version == null) {
               preds.add(cb.or(cb.isNull(root.get("appSubsystemVersion")), cb.equal(cb.trim(root.get("appSubsystemVersion")), "")));
            } else {
               preds.add(cb.equal(cb.lower(cb.trim(root.get("appSubsystemVersion"))), version.toLowerCase(Locale.ROOT)));
            }

            if (excludeVulnId != null) {
               preds.add(cb.notEqual(root.get("id"), excludeVulnId));
            }

            List<Predicate> keys = new ArrayList<>();
            if (external != null) {
               keys.add(cb.equal(cb.lower(root.get("externalId")), external.toLowerCase(Locale.ROOT)));
            }

            if (cve != null) {
               keys.add(cb.equal(cb.lower(root.get("cveId")), cve.toLowerCase(Locale.ROOT)));
            }

            preds.add(cb.or(keys.toArray(Predicate[]::new)));
            return cb.and(preds.toArray(Predicate[]::new));
         };
         return this.vulnerabilityRepository.findAll(spec).stream().findFirst();
      } else {
         return Optional.empty();
      }
   }

   private Specification<Vulnerability> buildSpec(
      ScopeType scopeType,
      Long scopeId,
      Long appSubsystemId,
      Map<String, String> values,
      List<String> blankFields,
      Long excludeVulnId,
      VulnDuplicateGuard.FieldSnapshot fields
   ) {
      return (root, query, cb) -> {
         List<Predicate> preds = new ArrayList<>();
         preds.add(cb.isNull(root.get("deletedAt")));
         if (appSubsystemId != null) {
            preds.add(cb.equal(root.get("appSubsystemId"), appSubsystemId));
         } else if (scopeType != null && scopeId != null) {
            switch (scopeType) {
               case APP_SUBSYSTEM:
                  preds.add(cb.equal(root.get("appSubsystemId"), scopeId));
                  break;
               case APP_SYSTEM:
                  preds.add(cb.equal(root.get("appSystemId"), scopeId));
                  break;
               case PROJECT:
                  preds.add(cb.equal(root.get("projectAssetId"), scopeId));
            }
         }

         String version = fields == null ? null : blankToNull(fields.appSubsystemVersion());
         if (version == null) {
            preds.add(cb.or(cb.isNull(root.get("appSubsystemVersion")), cb.equal(cb.trim(root.get("appSubsystemVersion")), "")));
         } else {
            preds.add(cb.equal(cb.lower(cb.trim(root.get("appSubsystemVersion"))), version.toLowerCase(Locale.ROOT)));
         }

         if (excludeVulnId != null) {
            preds.add(cb.notEqual(root.get("id"), excludeVulnId));
         }

         List<Predicate> fieldPreds = new ArrayList<>();

         for (Entry<String, String> e : values.entrySet()) {
            String attr = entityAttr(e.getKey());
            if (attr != null) {
               fieldPreds.add(cb.equal(cb.lower(root.get(attr)), e.getValue().toLowerCase(Locale.ROOT)));
            }
         }

         if (values.containsKey("repo_branch") && fields != null) {
            String url = blankToNull(fields.sourceRepoUrl());
            if (url != null) {
               fieldPreds.add(cb.equal(cb.lower(cb.trim(root.get("sourceRepoUrl"))), url.toLowerCase(Locale.ROOT)));
            }
         }

         if (blankFields != null) {
            for (String key : blankFields) {
               String attr = entityAttr(key);
               if (attr != null) {
                  fieldPreds.add(cb.or(cb.isNull(root.get(attr)), cb.equal(cb.trim(root.get(attr)), "")));
               }
            }
         }

         if (fieldPreds.isEmpty()) {
            preds.add(cb.disjunction());
         } else {
            preds.addAll(fieldPreds);
         }

         return cb.and(preds.toArray(Predicate[]::new));
      };
   }

   private Map<String, String> resolveValues(List<String> matchFields, VulnDuplicateGuard.FieldSnapshot fields) {
      Map<String, String> out = new LinkedHashMap<>();
      if (fields == null) {
         return out;
      } else {
         for (String raw : matchFields) {
            String key = normalizeField(raw);
            if (key != null) {
               String val = switch (key) {
                  case "tool_instance_id" -> blankToNull(fields.toolInstanceId());
                  case "external_id" -> blankToNull(fields.externalId());
                  case "vendor_vuln_id" -> blankToNull(fields.vendorVulnId());
                  case "cve_id" -> blankToNull(fields.cveId());
                  case "title" -> blankToNull(fields.title());
                  case "fingerprint" -> blankToNull(fields.fingerprint());
                  case "repo_branch" -> blankToNull(fields.sourceRepoBranch());
                  default -> null;
               };
               if (val != null) {
                  out.put(key, val);
               }
            }
         }

         return out;
      }
   }

   private static Long resolveScopeId(ScopeType scopeType, Long subsystemId, Long systemId, Long projectId) {
      if (scopeType == null) {
         return null;
      } else {
         return switch (scopeType) {
            case APP_SUBSYSTEM -> subsystemId;
            case APP_SYSTEM -> systemId;
            case PROJECT -> projectId;
         };
      }
   }

   public static String normalizeField(String raw) {
      if (raw != null && !raw.isBlank()) {
         String f = raw.trim().toLowerCase(Locale.ROOT).replace('-', '_');

         return switch (f) {
            case "external_id", "externalid", "ext_id" -> "external_id";
            case "vendor_vuln_id", "vendorvulnid", "vendor_id" -> "vendor_vuln_id";
            case "cve_id", "cveid", "cve" -> "cve_id";
            case "title" -> "title";
            case "fingerprint", "fp" -> "fingerprint";
            case "repo_branch", "repobranch", "branch", "source_repo_branch", "repo" -> "repo_branch";
            case "tool_instance_id", "toolinstanceid", "tool_instance", "toolinstance", "instance" -> "tool_instance_id";
            default -> SUPPORTED_FIELDS.contains(f) ? f : null;
         };
      } else {
         return null;
      }
   }

   private static String entityAttr(String fieldKey) {
      return switch (fieldKey) {
         case "external_id" -> "externalId";
         case "vendor_vuln_id" -> "vendorVulnId";
         case "cve_id" -> "cveId";
         case "title" -> "title";
         case "fingerprint" -> "fingerprint";
         case "repo_branch" -> "sourceRepoBranch";
         case "tool_instance_id" -> "toolInstanceId";
         default -> null;
      };
   }

   public static String fieldLabel(String fieldKey) {
      String var1 = normalizeField(fieldKey) == null ? fieldKey : normalizeField(fieldKey);

      return switch (var1) {
         case "external_id" -> "外部ID";
         case "vendor_vuln_id" -> "第三方漏洞编号";
         case "cve_id" -> "CVE";
         case "title" -> "标题";
         case "fingerprint" -> "指纹";
         case "repo_branch" -> "代码分支";
         case "tool_instance_id" -> "同一工具实例";
         default -> fieldKey;
      };
   }

   private static String buildConflictMessage(IngestSkipRule rule, Vulnerability existing) {
      List<String> labels = new ArrayList<>();
      if (rule.getMatchFields() != null) {
         for (String f : rule.getMatchFields()) {
            labels.add(fieldLabel(f));
         }
      }

      String fields = labels.isEmpty() ? "业务键" : String.join("、", labels);

      String scope = switch (rule.getScopeType()) {
         case APP_SUBSYSTEM -> "同系统模块";
         case APP_SYSTEM -> "同应用系统";
         case PROJECT -> "同项目";
      };
      return scope + "且同版本下" + fields + "均已存在，不允许重复添加（漏洞 #" + existing.getId() + "）";
   }

   private static String blankToNull(String s) {
      if (s == null) {
         return null;
      } else {
         String t = s.trim();
         return t.isEmpty() ? null : t;
      }
   }

   @Generated
   public VulnDuplicateGuard(final IngestSkipRuleRepository ingestSkipRuleRepository, final VulnerabilityRepository vulnerabilityRepository) {
      this.ingestSkipRuleRepository = ingestSkipRuleRepository;
      this.vulnerabilityRepository = vulnerabilityRepository;
   }

   public record FieldSnapshot(
      String externalId,
      String vendorVulnId,
      String cveId,
      String title,
      String fingerprint,
      String sourceRepoUrl,
      String sourceRepoBranch,
      String appSubsystemVersion,
      String toolInstanceId
   ) {
      public static VulnDuplicateGuard.FieldSnapshot of(Vulnerability v) {
         return v == null
            ? new VulnDuplicateGuard.FieldSnapshot(null, null, null, null, null, null, null, null, null)
            : new VulnDuplicateGuard.FieldSnapshot(
               v.getExternalId(),
               v.getVendorVulnId(),
               v.getCveId(),
               v.getTitle(),
               v.getFingerprint(),
               v.getSourceRepoUrl(),
               v.getSourceRepoBranch(),
               v.getAppSubsystemVersion(),
               v.getToolInstanceId()
            );
      }

      public static VulnDuplicateGuard.FieldSnapshot of(String vendorVulnId, String cveId, String title, String fingerprint) {
         return new VulnDuplicateGuard.FieldSnapshot(null, vendorVulnId, cveId, title, fingerprint, null, null, null, null);
      }

      public static VulnDuplicateGuard.FieldSnapshot of(
         String externalId, String vendorVulnId, String cveId, String title, String fingerprint, String sourceRepoUrl, String sourceRepoBranch
      ) {
         return of(externalId, vendorVulnId, cveId, title, fingerprint, sourceRepoUrl, sourceRepoBranch, null, null);
      }

      public static VulnDuplicateGuard.FieldSnapshot of(
         String externalId,
         String vendorVulnId,
         String cveId,
         String title,
         String fingerprint,
         String sourceRepoUrl,
         String sourceRepoBranch,
         String appSubsystemVersion
      ) {
         return of(externalId, vendorVulnId, cveId, title, fingerprint, sourceRepoUrl, sourceRepoBranch, appSubsystemVersion, null);
      }

      public static VulnDuplicateGuard.FieldSnapshot of(
         String externalId,
         String vendorVulnId,
         String cveId,
         String title,
         String fingerprint,
         String sourceRepoUrl,
         String sourceRepoBranch,
         String appSubsystemVersion,
         String toolInstanceId
      ) {
         return new VulnDuplicateGuard.FieldSnapshot(
            externalId, vendorVulnId, cveId, title, fingerprint, sourceRepoUrl, sourceRepoBranch, appSubsystemVersion, toolInstanceId
         );
      }
   }

   public record Hit(IngestSkipRule rule, Vulnerability existing) {
   }
}
