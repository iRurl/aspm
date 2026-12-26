package com.vuln.platform.service;

import com.vuln.platform.domain.AppSubsystem;
import com.vuln.platform.domain.AppSystem;
import com.vuln.platform.domain.ProjectAsset;
import com.vuln.platform.domain.SysUser;
import com.vuln.platform.domain.Vulnerability;
import com.vuln.platform.repository.AppSubsystemRepository;
import com.vuln.platform.repository.AppSystemRepository;
import com.vuln.platform.repository.ProjectAssetRepository;
import com.vuln.platform.repository.SysUserRepository;
import com.vuln.platform.util.UserLabels;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Selection;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.Map.Entry;
import lombok.Generated;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class VulnRiskService {
   private static final int MAX_HITS = 20000;
   private static final int MAX_LINES = 50;
   private static final Collator ZH = Collator.getInstance(Locale.CHINA);
   private final EntityManager entityManager;
   private final DataScopeService dataScopeService;
   private final ProjectAssetRepository projectAssetRepository;
   private final AppSystemRepository appSystemRepository;
   private final AppSubsystemRepository appSubsystemRepository;
   private final SysUserRepository sysUserRepository;
   private final ExportReportService exportReportService;
   private static final int MAX_EXPORT = 2000;

   @Transactional(
      readOnly = true
   )
   public Map<String, Object> query(Map<String, Object> body, SysUser user) {
      List<VulnRiskService.Line> lines = this.parseLines(body.get("lines"));
      if (lines.isEmpty()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请填写编号或组件");
      } else {
         String view = viewOf(body.get("view"));
         VulnRiskService.KeyFilter project = readKey(body, "projectKey");
         VulnRiskService.KeyFilter system = readKey(body, "systemKey");
         VulnRiskService.KeyFilter module = readKey(body, "moduleKey");
         int page = pageOf(body.get("page"));
         int size = 20;
         DataScopeService.EffectiveScope scope = this.dataScopeService.resolveForUser(user.getId());
         List<VulnRiskService.Hit> hits = this.loadHits(lines, scope);
         Map<String, Object> summary = this.summarize(hits);
         List<VulnRiskService.Hit> drilled = this.drill(hits, view, project, system, module);
         String level = this.levelOf(view, project, system, module);
         List<Map<String, Object>> rows;
         int total;
         if ("VULN".equals(level)) {
            List<VulnRiskService.Hit> ordered = new ArrayList<>(drilled);
            ordered.sort(Comparator.<VulnRiskService.Hit>comparingInt(hit -> bucketOrder(hit.bucket)).thenComparingLong(hit -> hit.id));
            total = ordered.size();
            rows = ordered.subList(Math.min(page * size, total), Math.min((page + 1) * size, total)).stream().map(this::vulnRow).toList();
         } else {
            List<VulnRiskService.Group> groups = this.groupsOf(drilled, level);
            total = groups.size();
            int from = Math.min(page * size, total);
            int to = Math.min(from + size, total);
            rows = groups.subList(from, to).stream().map(this::groupRow).toList();
         }

         Map<String, Object> out = new LinkedHashMap<>();
         out.put("summary", summary);
         out.put("level", level);
         out.put("totalElements", total);
         out.put("rows", rows);
         return out;
      }
   }

   @Transactional
   public Map<String, Object> export(Map<String, Object> body, SysUser user) {
      List<VulnRiskService.Line> lines = this.parseLines(body.get("lines"));
      if (lines.isEmpty()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请填写编号或组件");
      } else {
         String view = viewOf(body.get("view"));
         VulnRiskService.KeyFilter project = readKey(body, "projectKey");
         VulnRiskService.KeyFilter system = readKey(body, "systemKey");
         VulnRiskService.KeyFilter module = readKey(body, "moduleKey");
         boolean drilled = project.set || system.set || module.set;
         DataScopeService.EffectiveScope scope = this.dataScopeService.resolveForUser(user.getId());
         List<VulnRiskService.Hit> hits = this.loadHits(lines, scope);
         List<VulnRiskService.Hit> scoped = drilled ? this.drill(hits, view, project, system, module) : hits;
         if (scoped.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "没有可导出的漏洞");
         } else if (scoped.size() > 2000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "单次最多导出 2000 条，请下钻后再导出");
         } else {
            String level = this.levelOf(view, project, system, module);
            String scopeLabel = this.scopeLabel(view, project, system, module);
            Map<String, Object> counts = this.summarize(scoped);
            List<ReportDocumentWriter.Table> tables = new ArrayList<>();
            if (!drilled) {
               tables.add(this.groupTable("应用系统", "APP", this.groupsOf(scoped, "APP")));
               tables.add(this.groupTable("项目", "PROJECT", this.groupsOf(scoped, "PROJECT")));
            } else if (!"VULN".equals(level)) {
               tables.add(this.groupTable(layerTitle(level), level, this.groupsOf(scoped, level)));
            }

            tables.add(this.vulnTable(scoped));
            String title = drilled ? "风险排查-" + scopeLabel : "风险排查";
            if (title.length() > 180) {
               title = title.substring(0, 180);
            }

            String sourceRef = scopeLabel.length() > 120 ? scopeLabel.substring(0, 120) : scopeLabel;
            ReportDocumentWriter.ReportDoc doc = new ReportDocumentWriter.ReportDoc(
               title,
               scopeLabel,
               List.of(new ReportDocumentWriter.Pair("查询条件", linesText(lines)), new ReportDocumentWriter.Pair("范围", scopeLabel)),
               List.of(
                  new ReportDocumentWriter.Pair("涉及系统", String.valueOf(counts.get("systems"))),
                  new ReportDocumentWriter.Pair("涉及项目", String.valueOf(counts.get("projects"))),
                  new ReportDocumentWriter.Pair("涉及模块", String.valueOf(counts.get("modules"))),
                  new ReportDocumentWriter.Pair("漏洞", String.valueOf(counts.get("total"))),
                  new ReportDocumentWriter.Pair("已关闭", String.valueOf(counts.get("closed"))),
                  new ReportDocumentWriter.Pair("进行中", String.valueOf(counts.get("open"))),
                  new ReportDocumentWriter.Pair("误报", String.valueOf(counts.get("falsePositive"))),
                  new ReportDocumentWriter.Pair("风险接受", String.valueOf(counts.get("accepted"))),
                  new ReportDocumentWriter.Pair("白名单", String.valueOf(counts.get("whitelist"))),
                  new ReportDocumentWriter.Pair("基线", String.valueOf(counts.get("baseline")))
               ),
               "一条漏洞只计入一个状态。误报和风险接受优先，已关闭单独计，未关闭的白名单和基线分开计。",
               tables
            );
            return this.exportReportService.createRiskReport(title, doc, body, scoped.size(), sourceRef, user);
         }
      }
   }

   private String scopeLabel(String view, VulnRiskService.KeyFilter project, VulnRiskService.KeyFilter system, VulnRiskService.KeyFilter module) {
      if (!project.set && !system.set && !module.set) {
         return "全部";
      } else {
         List<String> parts = new ArrayList<>();
         if ("PROJECT".equals(view) && project.set) {
            parts.add(groupName("PROJECT", project.id, this.namesOf("PROJECT", setOf(project.id))));
         }

         if (system.set) {
            parts.add(groupName("APP", system.id, this.namesOf("APP", setOf(system.id))));
         }

         if (module.set) {
            parts.add(groupName("MODULE", module.id, this.namesOf("MODULE", setOf(module.id))));
         }

         return parts.isEmpty() ? "全部" : String.join(" / ", parts);
      }
   }

   private static Set<Long> setOf(Long id) {
      Set<Long> ids = new HashSet<>();
      if (id != null) {
         ids.add(id);
      }

      return ids;
   }

   private static String layerTitle(String level) {
      return switch (level) {
         case "PROJECT" -> "项目";
         case "MODULE" -> "模块";
         case "SYSTEM" -> "系统";
         default -> "应用系统";
      };
   }

   private static String linesText(List<VulnRiskService.Line> lines) {
      List<String> parts = new ArrayList<>();

      for (VulnRiskService.Line line : lines) {
         if (line.idValue != null) {
            parts.add(line.idValue);
         } else if (line.version == null) {
            parts.add(line.name);
         } else {
            parts.add(line.name + " " + line.version);
         }
      }

      String text = String.join("、", parts);
      return text.length() > 500 ? text.substring(0, 500) + "…" : text;
   }

   private ReportDocumentWriter.Table groupTable(String name, String level, List<VulnRiskService.Group> groups) {
      boolean module = "MODULE".equals(level);
      boolean project = "PROJECT".equals(level);
      List<String> headers = new ArrayList<>();
      headers.add(project ? "项目" : (module ? "模块" : ("SYSTEM".equals(level) ? "系统" : "应用系统")));
      if (module) {
         headers.add("负责人");
      }

      headers.add(project ? "系统" : (module ? "漏洞" : "模块"));
      headers.addAll(List.of("已关闭", "进行中", "误报", "风险接受", "白名单", "基线"));
      List<String[]> rows = new ArrayList<>();
      int children = 0;
      int closed = 0;
      int open = 0;
      int falsePositive = 0;
      int accepted = 0;
      int whitelist = 0;
      int baseline = 0;

      for (VulnRiskService.Group group : groups) {
         List<String> cols = new ArrayList<>();
         cols.add(group.name);
         if (module) {
            cols.add(group.owner != null && !group.owner.isBlank() ? group.owner : "-");
         }

         cols.add(String.valueOf(group.childCount));
         cols.add(String.valueOf(group.closed));
         cols.add(String.valueOf(group.open));
         cols.add(String.valueOf(group.falsePositive));
         cols.add(String.valueOf(group.accepted));
         cols.add(String.valueOf(group.whitelist));
         cols.add(String.valueOf(group.baseline));
         rows.add(cols.toArray(String[]::new));
         children += group.childCount;
         closed += group.closed;
         open += group.open;
         falsePositive += group.falsePositive;
         accepted += group.accepted;
         whitelist += group.whitelist;
         baseline += group.baseline;
      }

      List<String> total = new ArrayList<>();
      total.add("合计");
      if (module) {
         total.add("");
      }

      total.add(String.valueOf(children));
      total.add(String.valueOf(closed));
      total.add(String.valueOf(open));
      total.add(String.valueOf(falsePositive));
      total.add(String.valueOf(accepted));
      total.add(String.valueOf(whitelist));
      total.add(String.valueOf(baseline));
      int[] widths = module ? new int[]{22, 14, 10, 10, 10, 10, 12, 10, 10} : new int[]{24, 10, 10, 10, 10, 12, 10, 10};
      return new ReportDocumentWriter.Table(name, "共 " + groups.size() + " 条", headers, rows, total.toArray(String[]::new), widths);
   }

   private ReportDocumentWriter.Table vulnTable(List<VulnRiskService.Hit> hits) {
      Set<Long> projectIds = new HashSet<>();
      Set<Long> systemIds = new HashSet<>();
      Set<Long> moduleIds = new HashSet<>();

      for (VulnRiskService.Hit hit : hits) {
         if (hit.projectId != null) {
            projectIds.add(hit.projectId);
         }

         if (hit.systemId != null) {
            systemIds.add(hit.systemId);
         }

         if (hit.moduleId != null) {
            moduleIds.add(hit.moduleId);
         }
      }

      Map<Long, String> projects = this.namesOf("PROJECT", projectIds);
      Map<Long, String> systems = this.namesOf("APP", systemIds);
      Map<Long, String> modules = this.namesOf("MODULE", moduleIds);
      List<VulnRiskService.Hit> ordered = new ArrayList<>(hits);
      ordered.sort(Comparator.<VulnRiskService.Hit>comparingInt(hitx -> bucketOrder(hitx.bucket)).thenComparingLong(hitx -> hitx.id));
      List<String[]> rows = new ArrayList<>();

      for (VulnRiskService.Hit hit : ordered) {
         rows.add(
            new String[]{
               hit.title == null ? "漏洞" : hit.title,
               hit.ref,
               groupName("PROJECT", hit.projectId, projects),
               groupName("APP", hit.systemId, systems),
               groupName("MODULE", hit.moduleId, modules),
               hit.asideLabel != null && !hit.asideLabel.isBlank() ? hit.asideLabel : "-"
            }
         );
      }

      return new ReportDocumentWriter.Table(
         "漏洞明细", "共 " + rows.size() + " 条", List.of("漏洞", "编号 / 组件", "项目", "系统", "模块", "状态"), rows, null, new int[]{28, 22, 16, 16, 16, 12}
      );
   }

   private List<VulnRiskService.Hit> loadHits(List<VulnRiskService.Line> lines, DataScopeService.EffectiveScope scope) {
      CriteriaBuilder cb = this.entityManager.getCriteriaBuilder();
      CriteriaQuery<Tuple> cq = cb.createTupleQuery();
      Root<Vulnerability> root = cq.from(Vulnerability.class);
      cq.multiselect(
         new Selection[]{
            root.get("id").alias("id"),
            root.get("projectAssetId").alias("projectId"),
            root.get("appSystemId").alias("systemId"),
            root.get("appSubsystemId").alias("moduleId"),
            root.get("dispositionStatus").alias("status"),
            root.get("falsePositiveMark").alias("fp"),
            root.get("riskAcceptedMark").alias("accepted"),
            root.get("whitelisted").alias("white"),
            root.get("inBaseline").alias("baseline"),
            root.get("title").alias("title"),
            root.get("cveId").alias("cveId"),
            root.get("cnvdId").alias("cnvdId"),
            root.get("cnnvdId").alias("cnnvdId"),
            root.get("ghsaId").alias("ghsaId"),
            root.get("vendorVulnId").alias("vendorVulnId"),
            root.get("componentName").alias("componentName"),
            root.get("affectedVersionRange").alias("version")
         }
      );
      List<Predicate> parts = new ArrayList<>();
      parts.add(cb.isNull(root.get("deletedAt")));
      parts.add(this.scopePredicate(scope, root, cb));
      List<Predicate> ors = new ArrayList<>();

      for (VulnRiskService.Line line : lines) {
         ors.add(this.linePredicate(line, root, cb));
      }

      parts.add(cb.or(ors.toArray(Predicate[]::new)));
      cq.where(parts.toArray(Predicate[]::new));
      List<Tuple> tuples = this.entityManager.createQuery(cq).setMaxResults(20001).getResultList();
      if (tuples.size() > 20000) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "命中过多，请把编号或组件写得更具体");
      } else {
         List<VulnRiskService.Hit> hits = new ArrayList<>(tuples.size());

         for (Tuple tuple : tuples) {
            String status = (String)tuple.get("status", String.class);
            boolean fp = truth(tuple.get("fp"));
            boolean accepted = truth(tuple.get("accepted"));
            boolean white = truth(tuple.get("white"));
            boolean baseline = truth(tuple.get("baseline"));
            String bucket = bucket(status, fp, accepted, white, baseline);
            hits.add(
               new VulnRiskService.Hit(
                  (Long)tuple.get("id", Long.class),
                  (Long)tuple.get("projectId", Long.class),
                  (Long)tuple.get("systemId", Long.class),
                  (Long)tuple.get("moduleId", Long.class),
                  bucket,
                  asideLabel(bucket),
                  blank((String)tuple.get("title", String.class)),
                  refOf(tuple)
               )
            );
         }

         return hits;
      }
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

   private Predicate linePredicate(VulnRiskService.Line line, Root<Vulnerability> root, CriteriaBuilder cb) {
      if (line.idField != null) {
         return equalFold(cb, root, line.idField, line.idValue);
      } else {
         Predicate name = cb.or(equalFold(cb, root, "componentName", line.name), equalFold(cb, root, "affectedComponent", line.name));
         Predicate matched;
         if (line.version != null) {
            matched = cb.and(name, cb.like(cb.lower(root.get("affectedVersionRange")), contains(line.version), '\\'));
         } else {
            matched = cb.or(
               new Predicate[]{
                  name,
                  equalFold(cb, root, "cveId", line.name),
                  equalFold(cb, root, "cnvdId", line.name),
                  equalFold(cb, root, "cnnvdId", line.name),
                  equalFold(cb, root, "ghsaId", line.name),
                  equalFold(cb, root, "vendorVulnId", line.name)
               }
            );
         }

         return matched;
      }
   }

   private static Predicate equalFold(CriteriaBuilder cb, Root<Vulnerability> root, String field, String value) {
      return cb.equal(cb.lower(root.get(field)), value.toLowerCase(Locale.ROOT));
   }

   private Map<String, Object> summarize(List<VulnRiskService.Hit> hits) {
      Map<String, Object> summary = new LinkedHashMap<>();
      summary.put("systems", hits.stream().map(hit -> hit.systemId).distinct().count());
      summary.put("projects", hits.stream().map(hit -> hit.projectId).distinct().count());
      summary.put("modules", hits.stream().map(hit -> hit.systemId + ":" + hit.moduleId).distinct().count());
      summary.put("total", hits.size());
      summary.put("closed", count(hits, "closed"));
      summary.put("open", count(hits, "open"));
      summary.put("falsePositive", count(hits, "falsePositive"));
      summary.put("accepted", count(hits, "accepted"));
      summary.put("whitelist", count(hits, "whitelist"));
      summary.put("baseline", count(hits, "baseline"));
      return summary;
   }

   private List<VulnRiskService.Hit> drill(
      List<VulnRiskService.Hit> hits, String view, VulnRiskService.KeyFilter project, VulnRiskService.KeyFilter system, VulnRiskService.KeyFilter module
   ) {
      return hits.stream().filter(hit -> {
         if ("PROJECT".equals(view) && project.set && !Objects.equals(hit.projectId, project.id)) {
            return false;
         } else {
            return system.set && !Objects.equals(hit.systemId, system.id) ? false : !module.set || Objects.equals(hit.moduleId, module.id);
         }
      }).toList();
   }

   private String levelOf(String view, VulnRiskService.KeyFilter project, VulnRiskService.KeyFilter system, VulnRiskService.KeyFilter module) {
      if (module.set) {
         return "VULN";
      } else if (system.set) {
         return "MODULE";
      } else if ("PROJECT".equals(view) && project.set) {
         return "SYSTEM";
      } else {
         return "PROJECT".equals(view) ? "PROJECT" : "APP";
      }
   }

   private List<VulnRiskService.Group> groupsOf(List<VulnRiskService.Hit> hits, String level) {
      Map<Long, List<VulnRiskService.Hit>> grouped = new LinkedHashMap<>();

      for (VulnRiskService.Hit hit : hits) {
         Long key = switch (level) {
            case "PROJECT" -> hit.projectId;
            case "MODULE" -> hit.moduleId;
            default -> hit.systemId;
         };
         grouped.computeIfAbsent(key, ignored -> new ArrayList<>()).add(hit);
      }

      Map<Long, String> names = this.namesOf(level, grouped.keySet());
      Map<Long, String> owners = "MODULE".equals(level) ? this.ownersOf(grouped.keySet()) : Map.of();
      List<VulnRiskService.Group> groups = new ArrayList<>();

      for (Entry<Long, List<VulnRiskService.Hit>> entry : grouped.entrySet()) {
         List<VulnRiskService.Hit> list = entry.getValue();
         VulnRiskService.Group group = new VulnRiskService.Group();
         group.id = entry.getKey();
         group.name = groupName(level, entry.getKey(), names);
         group.owner = owners.get(entry.getKey());
         group.childCount = this.childCount(level, list);
         group.closed = count(list, "closed");
         group.open = count(list, "open");
         group.falsePositive = count(list, "falsePositive");
         group.accepted = count(list, "accepted");
         group.whitelist = count(list, "whitelist");
         group.baseline = count(list, "baseline");
         groups.add(group);
      }

      groups.sort(
         Comparator.<VulnRiskService.Group>comparingInt(groupx -> groupx.open).reversed().thenComparing((left, right) -> ZH.compare(left.name, right.name))
      );
      return groups;
   }

   private int childCount(String level, List<VulnRiskService.Hit> hits) {
      if ("MODULE".equals(level)) {
         return hits.size();
      } else {
         return "PROJECT".equals(level)
            ? (int)hits.stream().map(hit -> hit.systemId).distinct().count()
            : (int)hits.stream().map(hit -> hit.moduleId).distinct().count();
      }
   }

   private Map<Long, String> namesOf(String level, Set<Long> ids) {
      List<Long> present = ids.stream().filter(Objects::nonNull).toList();
      if (present.isEmpty()) {
         return Map.of();
      } else {
         Map<Long, String> names = new HashMap<>();
         if ("PROJECT".equals(level)) {
            for (ProjectAsset asset : this.projectAssetRepository.findAllById(present)) {
               names.put(asset.getId(), asset.getName());
            }
         } else if ("MODULE".equals(level)) {
            for (AppSubsystem subsystem : this.appSubsystemRepository.findAllById(present)) {
               names.put(subsystem.getId(), subsystem.getName());
            }
         } else {
            for (AppSystem system : this.appSystemRepository.findAllById(present)) {
               names.put(system.getId(), system.getName());
            }
         }

         return names;
      }
   }

   private Map<Long, String> ownersOf(Set<Long> moduleIds) {
      List<Long> present = moduleIds.stream().filter(Objects::nonNull).toList();
      if (present.isEmpty()) {
         return Map.of();
      } else {
         List<AppSubsystem> modules = this.appSubsystemRepository.findAllById(present);
         Set<Long> userIds = new HashSet<>();

         for (AppSubsystem module : modules) {
            if (module.getOwnerUserId() != null) {
               userIds.add(module.getOwnerUserId());
            }
         }

         Map<Long, String> users = new HashMap<>();
         if (!userIds.isEmpty()) {
            for (SysUser user : this.sysUserRepository.findAllById(userIds)) {
               users.put(user.getId(), UserLabels.format(user));
            }
         }

         Map<Long, String> owners = new HashMap<>();

         for (AppSubsystem modulex : modules) {
            if (modulex.getOwnerUserId() != null) {
               owners.put(modulex.getId(), users.get(modulex.getOwnerUserId()));
            }
         }

         return owners;
      }
   }

   private static String groupName(String level, Long id, Map<Long, String> names) {
      if (id == null) {
         return switch (level) {
            case "PROJECT" -> "未挂项目";
            case "MODULE" -> "未挂模块";
            default -> "未挂系统";
         };
      } else {
         String name = names.get(id);
         if (name != null && !name.isBlank()) {
            return name;
         } else {
            String prefix = switch (level) {
               case "PROJECT" -> "项目 ";
               case "MODULE" -> "模块 ";
               default -> "系统 ";
            };
            return prefix + id;
         }
      }
   }

   private Map<String, Object> groupRow(VulnRiskService.Group group) {
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("key", group.id == null ? "none" : String.valueOf(group.id));
      row.put("name", group.name);
      row.put("owner", group.owner == null ? "" : group.owner);
      row.put("childCount", group.childCount);
      row.put("closed", group.closed);
      row.put("open", group.open);
      row.put("falsePositive", group.falsePositive);
      row.put("accepted", group.accepted);
      row.put("whitelist", group.whitelist);
      row.put("baseline", group.baseline);
      return row;
   }

   private Map<String, Object> vulnRow(VulnRiskService.Hit hit) {
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("id", hit.id);
      row.put("title", hit.title == null ? "漏洞" : hit.title);
      row.put("ref", hit.ref);
      row.put("bucket", hit.bucket);
      row.put("asideLabel", hit.asideLabel);
      return row;
   }

   private static boolean truth(Object value) {
      return Boolean.TRUE.equals(value);
   }

   private static int count(List<VulnRiskService.Hit> hits, String bucket) {
      return (int)hits.stream().filter(hit -> bucket.equals(hit.bucket)).count();
   }

   private static String bucket(String status, boolean fp, boolean accepted, boolean white, boolean baseline) {
      if (fp || "FALSE_POSITIVE".equals(status)) {
         return "falsePositive";
      } else if (accepted || "ACCEPTED".equals(status)) {
         return "accepted";
      } else if ("CLOSED".equals(status)) {
         return "closed";
      } else if (white) {
         return "whitelist";
      } else {
         return baseline ? "baseline" : "open";
      }
   }

   private static String asideLabel(String bucket) {
      return switch (bucket) {
         case "falsePositive" -> "误报";
         case "accepted" -> "风险接受";
         case "whitelist" -> "白名单";
         case "baseline" -> "基线";
         case "closed" -> "已关闭";
         default -> "进行中";
      };
   }

   private static int bucketOrder(String bucket) {
      return switch (bucket) {
         case "open" -> 0;
         case "falsePositive" -> 1;
         case "accepted" -> 2;
         case "whitelist" -> 3;
         case "baseline" -> 4;
         default -> 5;
      };
   }

   private static String refOf(Tuple tuple) {
      for (String field : List.of("cveId", "cnvdId", "cnnvdId", "ghsaId", "vendorVulnId")) {
         String value = blank((String)tuple.get(field, String.class));
         if (value != null) {
            return value;
         }
      }

      String component = blank((String)tuple.get("componentName", String.class));
      String version = blank((String)tuple.get("version", String.class));
      if (component == null) {
         return "-";
      } else {
         return version == null ? component : component + " " + version;
      }
   }

   private List<VulnRiskService.Line> parseLines(Object raw) {
      String text;
      if (raw instanceof List<?> list) {
         text = list.stream().map(String::valueOf).reduce((left, right) -> left + "\n" + right).orElse("");
      } else {
         text = raw == null ? "" : String.valueOf(raw);
      }

      List<VulnRiskService.Line> lines = new ArrayList<>();

      for (String piece : text.split("[\\n,，;；]+")) {
         String line = piece.trim();
         if (!line.isEmpty()) {
            if (line.length() > 256) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "单行条件过长");
            }

            lines.add(parseLine(line));
            if (lines.size() > 50) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "一次最多 50 行");
            }
         }
      }

      return lines;
   }

   private static VulnRiskService.Line parseLine(String line) {
      String upper = line.toUpperCase(Locale.ROOT);
      if (upper.startsWith("CNNVD-")) {
         return VulnRiskService.Line.id("cnnvdId", upper);
      } else if (upper.startsWith("CNVD-")) {
         return VulnRiskService.Line.id("cnvdId", upper);
      } else if (upper.startsWith("CVE-")) {
         return VulnRiskService.Line.id("cveId", upper);
      } else if (upper.startsWith("GHSA-")) {
         return VulnRiskService.Line.id("ghsaId", upper);
      } else {
         String name = line;
         String version = null;
         if (line.contains("@")) {
            int at = line.indexOf(64);
            name = line.substring(0, at).trim();
            version = blank(line.substring(at + 1));
         } else {
            String[] parts = line.split("\\s+");
            if (parts.length >= 2 && parts[parts.length - 1].chars().anyMatch(Character::isDigit)) {
               version = parts[parts.length - 1];
               name = String.join(" ", Arrays.copyOf(parts, parts.length - 1));
            }
         }

         if (name.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请填写组件名");
         } else {
            return VulnRiskService.Line.component(name, version);
         }
      }
   }

   private static String viewOf(Object raw) {
      String view = raw == null ? "APP" : String.valueOf(raw).trim().toUpperCase(Locale.ROOT);
      if (!"APP".equals(view) && !"PROJECT".equals(view)) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择应用系统或项目");
      } else {
         return view;
      }
   }

   private static VulnRiskService.KeyFilter readKey(Map<String, Object> body, String name) {
      if (body.containsKey(name) && body.get(name) != null && !String.valueOf(body.get(name)).isBlank()) {
         String text = String.valueOf(body.get(name)).trim();
         if ("none".equals(text)) {
            return new VulnRiskService.KeyFilter(true, null);
         } else {
            try {
               return new VulnRiskService.KeyFilter(true, Long.valueOf(text));
            } catch (NumberFormatException var4) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "层级参数不正确");
            }
         }
      } else {
         return new VulnRiskService.KeyFilter(false, null);
      }
   }

   private static int pageOf(Object raw) {
      if (raw instanceof Number number) {
         return Math.max(0, number.intValue());
      } else if (raw != null && !String.valueOf(raw).isBlank()) {
         try {
            return Math.max(0, Integer.parseInt(String.valueOf(raw).trim()));
         } catch (NumberFormatException var2) {
            return 0;
         }
      } else {
         return 0;
      }
   }

   private static Collection<Long> emptyIds(Set<Long> ids) {
      return (Collection<Long>)(ids != null && !ids.isEmpty() ? ids : List.of(-1L));
   }

   private static String contains(String value) {
      return "%" + value.toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
   }

   private static String blank(String value) {
      return value != null && !value.isBlank() ? value.trim() : null;
   }

   @Generated
   public VulnRiskService(
      final EntityManager entityManager,
      final DataScopeService dataScopeService,
      final ProjectAssetRepository projectAssetRepository,
      final AppSystemRepository appSystemRepository,
      final AppSubsystemRepository appSubsystemRepository,
      final SysUserRepository sysUserRepository,
      final ExportReportService exportReportService
   ) {
      this.entityManager = entityManager;
      this.dataScopeService = dataScopeService;
      this.projectAssetRepository = projectAssetRepository;
      this.appSystemRepository = appSystemRepository;
      this.appSubsystemRepository = appSubsystemRepository;
      this.sysUserRepository = sysUserRepository;
      this.exportReportService = exportReportService;
   }

   private static final class Group {
      private Long id;
      private String name;
      private String owner;
      private int childCount;
      private int closed;
      private int open;
      private int falsePositive;
      private int accepted;
      private int whitelist;
      private int baseline;
   }

   private record Hit(long id, Long projectId, Long systemId, Long moduleId, String bucket, String asideLabel, String title, String ref) {
   }

   private record KeyFilter(boolean set, Long id) {
   }

   private record Line(String idField, String idValue, String name, String version) {
      static VulnRiskService.Line id(String field, String value) {
         return new VulnRiskService.Line(field, value, null, null);
      }

      static VulnRiskService.Line component(String name, String version) {
         return new VulnRiskService.Line(null, null, name, version);
      }
   }
}
