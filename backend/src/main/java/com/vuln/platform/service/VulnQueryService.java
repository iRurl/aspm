package com.vuln.platform.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vuln.platform.domain.VulnTagRel;
import com.vuln.platform.domain.Vulnerability;
import com.vuln.platform.repository.VulnerabilityRepository;
import com.vuln.platform.util.SeverityLevels;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import lombok.Generated;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class VulnQueryService {
   private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
   private final VulnerabilityRepository vulnerabilityRepository;
   private final VptModelService vptModelService;
   private final ObjectMapper objectMapper;

   public Page<Vulnerability> search(DataScopeService.EffectiveScope scope, String keyword, List<VulnQueryService.Cond> conditions, Pageable pageable) {
      return this.vulnerabilityRepository.findAll(this.specification(scope, keyword, conditions), pageable);
   }

   public List<VulnQueryService.Cond> parse(Object raw) {
      if (raw == null) {
         return List.of();
      } else {
         try {
            if (raw instanceof String text) {
               return text.isBlank() ? List.of() : (List)this.objectMapper.readValue(text, new TypeReference<List<VulnQueryService.Cond>>() {});
            } else {
               return (List<VulnQueryService.Cond>)this.objectMapper.convertValue(raw, new TypeReference<List<VulnQueryService.Cond>>() {});
            }
         } catch (Exception var3) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "筛选条件格式无效");
         }
      }
   }

   public Specification<Vulnerability> specification(DataScopeService.EffectiveScope scope, String keyword, List<VulnQueryService.Cond> conditions) {
      String kw = keyword == null ? "" : keyword.trim();
      List<VulnQueryService.Cond> active = conditions == null ? List.of() : conditions;
      OffsetDateTime now = OffsetDateTime.now();
      return (root, query, cb) -> {
         List<Predicate> parts = new ArrayList<>();
         parts.add(cb.isNull(root.get("deletedAt")));
         parts.add(this.scopePredicate(scope, root, cb));
         if (!kw.isEmpty()) {
            String pattern = likePattern(kw);
            parts.add(
               cb.or(
                  new Predicate[]{
                     cb.like(cb.lower(root.get("title")), pattern, '\\'),
                     cb.like(cb.lower(cb.coalesce(root.get("vendorVulnId"), "")), pattern, '\\'),
                     cb.like(cb.lower(cb.coalesce(root.get("vulnNo"), "")), pattern, '\\'),
                     cb.like(cb.lower(cb.coalesce(root.get("cveId"), "")), pattern, '\\')
                  }
               )
            );
         }

         boolean stockExempt = false;
         boolean excludeExempt = false;

         for (VulnQueryService.Cond cond : active) {
            if (cond != null && cond.field != null && !cond.field.isBlank()) {
               if ("stockExempt".equals(cond.field.trim())) {
                  stockExempt = true;
               } else {
                  Predicate predicate = this.conditionPredicate(root, query, cb, cond, now);
                  if (predicate != null) {
                     parts.add(predicate);
                  }

                  if (shouldExcludeExempt(cond)) {
                     excludeExempt = true;
                  }
               }
            }
         }

         if (stockExempt) {
            parts.add(cb.isFalse(root.get("inBaseline")));
            parts.add(cb.not(this.effectiveWhitelist(root, cb, now)));
         } else if (excludeExempt && !explicitlyIncludesExempt(active)) {
            parts.add(cb.and(cb.isFalse(root.get("inBaseline")), cb.not(this.stableWhitelist(root, cb, now))));
         }

         return cb.and(parts.toArray(Predicate[]::new));
      };
   }

   private Predicate scopePredicate(DataScopeService.EffectiveScope scope, Root<Vulnerability> root, CriteriaBuilder cb) {
      if (scope.all()) {
         return cb.conjunction();
      } else {
         Predicate assets = cb.or(
            new Predicate[]{
               root.get("projectAssetId").in(emptyIds(scope.projectIds())),
               root.get("appSystemId").in(emptyIds(scope.appSystemIds())),
               root.get("appSubsystemId").in(emptyIds(scope.appSubsystemIds())),
               root.get("orgUnitId").in(emptyIds(scope.orgUnitIds()))
            }
         );
         return scope.sourceTypeIds() != null && !scope.sourceTypeIds().isEmpty() ? cb.and(assets, root.get("sourceTypeId").in(scope.sourceTypeIds())) : assets;
      }
   }

   private Predicate conditionPredicate(Root<Vulnerability> root, CriteriaQuery<?> query, CriteriaBuilder cb, VulnQueryService.Cond cond, OffsetDateTime now) {
      String field = cond.field.trim();
      String op = cond.op == null ? "" : cond.op.trim().toLowerCase(Locale.ROOT);

      return switch (field) {
         case "severity" -> this.enumPredicate(cb, texts(cond.value), op, code -> this.severityOne(root, cb, code));
         case "vptLevel" -> this.enumPredicate(cb, texts(cond.value), op, code -> this.vptLevelOne(root, cb, code));
         case "dispositionStatus" -> this.enumPredicate(cb, texts(cond.value), op, code -> this.dispositionOne(root, cb, code));
         case "inBaseline" -> this.booleanPredicate(root, cb, "inBaseline", texts(cond.value), op);
         case "whitelisted" -> this.whitelistPredicate(root, cb, texts(cond.value), op, now);
         case "regulatory" -> this.booleanPredicate(root, cb, "regulatory", texts(cond.value), op);
         case "regulatorySource" -> this.stringSetPredicate(root, cb, "regulatorySource", texts(cond.value), op);
         case "appSystemId" -> this.longSetPredicate(root, cb, "appSystemId", texts(cond.value), op);
         case "projectAssetId" -> this.longSetPredicate(root, cb, "projectAssetId", texts(cond.value), op);
         case "appSubsystemId" -> this.longSetPredicate(root, cb, "appSubsystemId", texts(cond.value), op);
         case "toolInstanceId" -> this.stringSetPredicate(root, cb, "toolInstanceId", texts(cond.value), op);
         case "updatedAt" -> this.timePredicate(root, cb, "updatedAt", op, firstText(cond.value));
         case "createdAt" -> this.timePredicate(root, cb, "createdAt", op, firstText(cond.value));
         case "title" -> this.titlePredicate(root, cb, op, firstText(cond.value));
         case "cveId", "vulnType", "location" -> this.textPredicate(root, cb, field, op, firstText(cond.value));
         case "tagId" -> this.tagPredicate(root, query, cb, texts(cond.value), op);
         default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不支持的筛选字段");
      };
   }

   private Predicate tagPredicate(Root<Vulnerability> root, CriteriaQuery<?> query, CriteriaBuilder cb, List<String> values, String op) {
      if (values.isEmpty()) {
         return null;
      } else if (!"in".equals(op) && !"not_in".equals(op)) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "标签筛选只支持属于或不属于");
      } else {
         List<Long> ids = new ArrayList<>();

         for (String value : values) {
            try {
               ids.add(Long.valueOf(value));
            } catch (NumberFormatException var10) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "标签筛选值无效");
            }
         }

         Subquery<Long> sq = query.subquery(Long.class);
         Root<VulnTagRel> rel = sq.from(VulnTagRel.class);
         sq.select(rel.get("vulnId")).where(rel.get("tagId").in(ids));
         Predicate hit = root.get("id").in(new Expression[]{sq});
         return "not_in".equals(op) ? cb.not(hit) : hit;
      }
   }

   private Predicate vptLevelOne(Root<Vulnerability> root, CriteriaBuilder cb, String code) {
      return "NONE".equalsIgnoreCase(code)
         ? cb.or(cb.isNull(root.get("vptLevel")), cb.equal(root.get("vptLevel"), ""))
         : cb.equal(root.get("vptLevel"), code.toUpperCase(Locale.ROOT));
   }

   private Predicate severityOne(Root<Vulnerability> root, CriteriaBuilder cb, String code) {
      List<String> forms = "HIGH_PLUS".equalsIgnoreCase(code) ? SeverityLevels.highPlusForms() : SeverityLevels.storedForms(code);
      return forms.isEmpty() ? cb.disjunction() : cb.upper(root.get("severityLevel")).in(forms);
   }

   private Predicate dispositionOne(Root<Vulnerability> root, CriteriaBuilder cb, String code) {
      String c = code.toLowerCase(Locale.ROOT);
      Expression<String> status = cb.lower(root.get("dispositionStatus"));
      if ("false_positive".equals(c)) {
         return cb.or(cb.isTrue(root.get("falsePositiveMark")), cb.equal(status, "false_positive"));
      } else if ("accepted".equals(c)) {
         return cb.or(cb.isTrue(root.get("riskAcceptedMark")), cb.equal(status, "accepted"));
      } else {
         return "open".equals(c) ? cb.not(status.in(new Object[]{"closed", "false_positive", "accepted"})) : cb.equal(status, c);
      }
   }

   private Predicate enumPredicate(CriteriaBuilder cb, List<String> values, String op, Function<String, Predicate> one) {
      if (values.isEmpty()) {
         return null;
      } else if (!"in".equals(op) && !"not_in".equals(op)) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "枚举筛选只支持属于或不属于");
      } else {
         Predicate combined = one.apply(values.get(0));

         for (int i = 1; i < values.size(); i++) {
            combined = cb.or(combined, (Expression)one.apply(values.get(i)));
         }

         return "not_in".equals(op) ? cb.not(combined) : combined;
      }
   }

   private Predicate booleanPredicate(Root<Vulnerability> root, CriteriaBuilder cb, String attr, List<String> values, String op) {
      if (values.isEmpty()) {
         return null;
      } else if (!"in".equals(op) && !"not_in".equals(op)) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "枚举筛选只支持属于或不属于");
      } else {
         boolean wantTrue = values.stream().anyMatch(v -> "true".equalsIgnoreCase(v) || "是".equals(v));
         boolean wantFalse = values.stream().anyMatch(v -> "false".equalsIgnoreCase(v) || "否".equals(v));
         if ("not_in".equals(op)) {
            boolean t = wantTrue;
            wantTrue = wantFalse;
            wantFalse = t;
            if (values.stream().anyMatch(v -> "true".equalsIgnoreCase(v) || "是".equals(v))
               && values.stream().anyMatch(v -> "false".equalsIgnoreCase(v) || "否".equals(v))) {
               return cb.disjunction();
            }
         }

         if (wantTrue && wantFalse) {
            return cb.conjunction();
         } else if (wantTrue) {
            return cb.isTrue(root.get(attr));
         } else if (wantFalse) {
            return cb.isFalse(root.get(attr));
         } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "枚举值无效");
         }
      }
   }

   private Predicate whitelistPredicate(Root<Vulnerability> root, CriteriaBuilder cb, List<String> values, String op, OffsetDateTime now) {
      if (values.isEmpty()) {
         return null;
      } else {
         Predicate effective = this.effectiveWhitelist(root, cb, now);
         boolean wantTrue = values.stream().anyMatch(v -> "true".equalsIgnoreCase(v));
         boolean wantFalse = values.stream().anyMatch(v -> "false".equalsIgnoreCase(v));
         if ("not_in".equals(op)) {
            if (wantTrue && wantFalse) {
               return cb.disjunction();
            }

            if (wantTrue) {
               return cb.not(effective);
            }

            if (wantFalse) {
               return effective;
            }
         } else {
            if (!"in".equals(op)) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "枚举筛选只支持属于或不属于");
            }

            if (wantTrue && wantFalse) {
               return cb.conjunction();
            }

            if (wantTrue) {
               return effective;
            }

            if (wantFalse) {
               return cb.not(effective);
            }
         }

         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "枚举值无效");
      }
   }

   private Predicate effectiveWhitelist(Root<Vulnerability> root, CriteriaBuilder cb, OffsetDateTime now) {
      return cb.and(cb.isTrue(root.get("whitelisted")), cb.or(cb.isNull(root.get("whitelistExpiresAt")), cb.greaterThan(root.get("whitelistExpiresAt"), now)));
   }

   private Predicate stableWhitelist(Root<Vulnerability> root, CriteriaBuilder cb, OffsetDateTime now) {
      int days = Math.max(0, this.vptModelService.current().getWhitelistSoonDays());
      OffsetDateTime until = now.plusDays(days);
      return cb.and(cb.isTrue(root.get("whitelisted")), cb.or(cb.isNull(root.get("whitelistExpiresAt")), cb.greaterThan(root.get("whitelistExpiresAt"), until)));
   }

   private Predicate stringSetPredicate(Root<Vulnerability> root, CriteriaBuilder cb, String attr, List<String> values, String op) {
      if (values.isEmpty()) {
         return null;
      } else if ("in".equals(op)) {
         return root.get(attr).in(values);
      } else if ("not_in".equals(op)) {
         return cb.or(cb.isNull(root.get(attr)), cb.not(root.get(attr).in(values)));
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "枚举筛选只支持属于或不属于");
      }
   }

   private Predicate longSetPredicate(Root<Vulnerability> root, CriteriaBuilder cb, String attr, List<String> values, String op) {
      if (values.isEmpty()) {
         return null;
      } else {
         List<Long> ids = new ArrayList<>();

         for (String value : values) {
            try {
               ids.add(Long.valueOf(value));
            } catch (NumberFormatException var10) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "筛选值不是有效编号");
            }
         }

         if ("in".equals(op)) {
            return root.get(attr).in(ids);
         } else if ("not_in".equals(op)) {
            return cb.or(cb.isNull(root.get(attr)), cb.not(root.get(attr).in(ids)));
         } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "枚举筛选只支持属于或不属于");
         }
      }
   }

   private Predicate textPredicate(Root<Vulnerability> root, CriteriaBuilder cb, String attr, String op, String text) {
      if (text == null || text.isBlank()) {
         return null;
      } else if (!"contains".equals(op) && !"not_contains".equals(op)) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "文本筛选只支持包含或不包含");
      } else {
         Predicate like = cb.like(cb.lower(cb.coalesce(root.get(attr), "")), likePattern(text), '\\');
         return "contains".equals(op) ? like : cb.not(like);
      }
   }

   private Predicate titlePredicate(Root<Vulnerability> root, CriteriaBuilder cb, String op, String text) {
      if (text == null || text.isBlank()) {
         return null;
      } else if (!"eq".equals(op)) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "标题筛选只支持等于");
      } else {
         return cb.equal(root.get("title"), text);
      }
   }

   private Predicate timePredicate(Root<Vulnerability> root, CriteriaBuilder cb, String field, String op, String text) {
      if (text != null && !text.isBlank()) {
         LocalDate day;
         try {
            day = LocalDate.parse(text.length() > 10 ? text.substring(0, 10) : text);
         } catch (DateTimeParseException var8) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "时间请用 yyyy-MM-dd");
         }

         if ("gt".equals(op) || "gte".equals(op)) {
            OffsetDateTime bound = ("gt".equals(op) ? day.plusDays(1L) : day).atStartOfDay(ZONE).toOffsetDateTime();
            return cb.greaterThanOrEqualTo(root.get(field), bound);
         } else if ("lt".equals(op)) {
            return cb.lessThan(root.get(field), day.atStartOfDay(ZONE).toOffsetDateTime());
         } else if ("lte".equals(op)) {
            return cb.lessThan(root.get(field), day.plusDays(1L).atStartOfDay(ZONE).toOffsetDateTime());
         } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "时间筛选只支持大于或小于");
         }
      } else {
         return null;
      }
   }

   private static boolean shouldExcludeExempt(VulnQueryService.Cond cond) {
      if (cond == null || !"dispositionStatus".equals(cond.field)) {
         return false;
      } else if (cond.op != null && "in".equalsIgnoreCase(cond.op.trim())) {
         for (String value : texts(cond.value)) {
            String c = value.toLowerCase(Locale.ROOT);
            if ("pending".equals(c) || "open".equals(c)) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   private static boolean explicitlyIncludesExempt(List<VulnQueryService.Cond> conditions) {
      for (VulnQueryService.Cond cond : conditions) {
         if (cond != null && cond.op != null && "in".equalsIgnoreCase(cond.op.trim()) && ("inBaseline".equals(cond.field) || "whitelisted".equals(cond.field))) {
            for (String value : texts(cond.value)) {
               if ("true".equalsIgnoreCase(value)) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   private static List<String> texts(JsonNode value) {
      if (value != null && !value.isNull()) {
         List<String> out = new ArrayList<>();
         if (value.isArray()) {
            value.forEach(node -> addText(out, node));
         } else {
            addText(out, value);
         }

         return out;
      } else {
         return List.of();
      }
   }

   private static void addText(List<String> out, JsonNode node) {
      if (node != null && !node.isNull()) {
         String text = node.asText("").trim();
         if (!text.isEmpty()) {
            out.add(text);
         }
      }
   }

   private static String firstText(JsonNode value) {
      List<String> texts = texts(value);
      return texts.isEmpty() ? null : texts.get(0);
   }

   private static Collection<Long> emptyIds(Set<Long> ids) {
      return (Collection<Long>)(ids != null && !ids.isEmpty() ? ids : List.of(-1L));
   }

   private static String likePattern(String raw) {
      String escaped = raw.toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
      return "%" + escaped + "%";
   }

   @Generated
   public VulnQueryService(final VulnerabilityRepository vulnerabilityRepository, final VptModelService vptModelService, final ObjectMapper objectMapper) {
      this.vulnerabilityRepository = vulnerabilityRepository;
      this.vptModelService = vptModelService;
      this.objectMapper = objectMapper;
   }

   @JsonIgnoreProperties(
      ignoreUnknown = true
   )
   public static class Cond {
      public String field;
      public String op;
      public JsonNode value;
   }
}
