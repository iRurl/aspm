package com.vuln.platform.service;

import com.vuln.platform.domain.ExportReport;
import com.vuln.platform.domain.IngestResult;
import com.vuln.platform.domain.RegulatoryVuln;
import com.vuln.platform.domain.RegulatoryVulnHit;
import com.vuln.platform.domain.ScanFinding;
import com.vuln.platform.domain.ScanTask;
import com.vuln.platform.domain.SyncJob;
import com.vuln.platform.domain.SysUser;
import com.vuln.platform.domain.VulnFieldDef;
import com.vuln.platform.domain.Vulnerability;
import com.vuln.platform.domain.WorkOrder;
import com.vuln.platform.excel.ExcelTheme;
import com.vuln.platform.repository.AppSubsystemRepository;
import com.vuln.platform.repository.AppSystemRepository;
import com.vuln.platform.repository.ExportReportRepository;
import com.vuln.platform.repository.ProjectAssetRepository;
import com.vuln.platform.repository.RegulatoryVulnHitRepository;
import com.vuln.platform.repository.RegulatoryVulnRepository;
import com.vuln.platform.repository.ScanFindingRepository;
import com.vuln.platform.repository.ScanTaskRepository;
import com.vuln.platform.repository.SyncJobRepository;
import com.vuln.platform.repository.SysUserRepository;
import com.vuln.platform.repository.VulnerabilityRepository;
import com.vuln.platform.util.SeverityLevels;
import com.vuln.platform.util.UserLabels;
import jakarta.persistence.criteria.Predicate;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.Generated;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ExportReportService {
   private static final List<String> DEFAULT_REG_CATALOG_KEYS = List.of(
      "seq", "regNo", "title", "agency", "sourceType", "severity", "cveId", "issuedAt", "hitCount", "status"
   );
   private static final List<String> DEFAULT_REG_HIT_KEYS = List.of(
      "seq", "regNo", "vulnerabilityId", "vulnTitle", "vulnSeverity", "dispositionStatus", "matchType", "location"
   );
   private static final Set<String> REG_CATALOG_ALLOWED = Set.of(
      "seq",
      "regNo",
      "title",
      "agency",
      "sourceType",
      "severity",
      "cveId",
      "cnvdId",
      "cnnvdId",
      "vendorVulnId",
      "docNo",
      "noticeName",
      "issuedAt",
      "investigateDeadline",
      "fixDeadline",
      "applyYear",
      "batchLabel",
      "status",
      "hitCount",
      "vulnType",
      "affectedComponent",
      "affectedVersionRange"
   );
   private static final Set<String> REG_HIT_ALLOWED = Set.of(
      "seq",
      "regNo",
      "catalogTitle",
      "vulnerabilityId",
      "vulnTitle",
      "vulnSeverity",
      "dispositionStatus",
      "matchType",
      "cveId",
      "vendorVulnId",
      "location",
      "project",
      "appSystem",
      "appSubsystem"
   );
   public static final String TYPE_VULN_LIST = "VULN_LIST";
   public static final String TYPE_WORK_ORDER = "WORK_ORDER";
   public static final String TYPE_SCAN_TASK = "SCAN_TASK";
   public static final String TYPE_REGULATORY = "REGULATORY";
   public static final String TYPE_RISK = "RISK";
   private static final int MAX_VULN_EXPORT = 2000;
   private static final int MAX_CELL_CHARS = 32000;
   private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
   private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
   private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
   private static final DateTimeFormatter FILE_TS = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
   private static final DateTimeFormatter TITLE_TS = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");
   private final ExportReportRepository repository;
   private final RegulatoryVulnRepository regulatoryVulnRepository;
   private final RegulatoryVulnHitRepository regulatoryVulnHitRepository;
   private final AppSystemRepository appSystemRepository;
   private final AppSubsystemRepository appSubsystemRepository;
   private final ProjectAssetRepository projectAssetRepository;
   private final VulnerabilityRepository vulnerabilityRepository;
   private final VulnListLabelService vulnListLabelService;
   private final VulnQueryService vulnQueryService;
   private final VptModelService vptModelService;
   private final ScanFindingRepository scanFindingRepository;
   private final ScanTaskRepository scanTaskRepository;
   private final SyncJobRepository syncJobRepository;
   private final SysUserRepository sysUserRepository;
   private final DataScopeService dataScopeService;
   private final ScanTaskService scanTaskService;
   private final UserPrefService userPrefService;
   private final VulnFieldDefService vulnFieldDefService;
   @Value("${vuln.storage.dir:./data}")
   private String storageDir;
   private static final List<String> EXPORT_FORMATS = List.of("xlsx", "docx", "pdf", "md");
   private static final List<String> ASSOC_LIST_COLS = List.of("appSystemName", "appSubsystemName", "scanRepoUrl", "scanRepoBranch", "projectName");

   @Transactional(
      readOnly = true
   )
   public Page<Map<String, Object>> list(String reportType, String keyword, Long createdBy, String createdFrom, String createdTo, int page, int size) {
      int safeSize = Math.min(Math.max(size, 1), 100);
      int safePage = Math.max(page, 0);
      Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Direction.DESC, new String[]{"createdAt"}));
      String type = blankToNull(reportType);
      String kw = blankToNull(keyword);
      OffsetDateTime from = parseDay(createdFrom, true);
      OffsetDateTime to = parseDay(createdTo, false);
      Specification<ExportReport> spec = (root, q, cb) -> {
         List<Predicate> ps = new ArrayList<>();
         if (type != null) {
            ps.add(cb.equal(root.get("reportType"), type));
         }

         if (kw != null) {
            String like = "%" + kw.toLowerCase(Locale.ROOT) + "%";
            ps.add(
               cb.or(
                  new Predicate[]{
                     cb.like(cb.lower(root.get("title")), like),
                     cb.like(cb.lower(root.get("reportNo")), like),
                     cb.like(cb.lower(cb.coalesce(root.get("sourceRef"), "")), like)
                  }
               )
            );
         }

         if (createdBy != null) {
            ps.add(cb.equal(root.get("createdBy"), createdBy));
         }

         if (from != null) {
            ps.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from));
         }

         if (to != null) {
            ps.add(cb.lessThanOrEqualTo(root.get("createdAt"), to));
         }

         return cb.and(ps.toArray(Predicate[]::new));
      };
      return this.repository.findAll(spec, pageable).map(this::toView);
   }

   @Transactional(
      readOnly = true
   )
   public byte[] readFile(Long id) {
      ExportReport report = this.require(id);
      Path path = this.resolveStored(report.getFileRelPath());
      if (!Files.isRegularFile(path)) {
         throw new ResponseStatusException(HttpStatus.NOT_FOUND, "报告文件不存在或已被清理");
      } else {
         try {
            return Files.readAllBytes(path);
         } catch (IOException var5) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "读取报告失败");
         }
      }
   }

   public String downloadName(Long id) {
      ExportReport r = this.require(id);
      String name = r.getDownloadName();
      if (name == null || name.isBlank()) {
         name = r.getTitle();
      }

      return sanitizeDownload(withTimestamp(name));
   }

   @Transactional
   public Map<String, Object> createVulnListReport(Map<String, Object> body, SysUser actor) {
      if (body == null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请求体不能为空");
      } else {
         String mode = str(body.get("mode"));
         if (mode == null) {
            mode = "SELECTION";
         }

         mode = mode.toUpperCase(Locale.ROOT);
         List<Vulnerability> vulns;
         if ("FILTER".equals(mode)) {
            vulns = this.loadByFilter(body, actor);
         } else {
            vulns = this.loadByIds(longList(body.get("ids")), actor);
            mode = "SELECTION";
         }

         if (vulns.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "没有可导出的漏洞");
         } else if (vulns.size() > 2000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "单次最多导出 2000 条，请缩小范围");
         } else {
            String rawTitle = str(body.get("title"));
            String title = withTimestamp(rawTitle == null ? "漏洞报告" : rawTitle);

            try {
               ReportDocumentWriter.ReportDoc doc = this.vulnDoc(title, vulns, actor, mode);
               List<String> formats = this.parseFormats(body);
               return this.storeReport("VULN_LIST", title, "vuln", this.renderFiles(title, doc, formats), vulns.size(), mode, null, null, actor);
            } catch (ResponseStatusException var9) {
               throw var9;
            } catch (Exception var10) {
               throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "生成漏洞报告失败：" + var10.getMessage());
            }
         }
      }
   }

   @Transactional
   public Map<String, Object> createScanTaskReport(Long taskId, Map<String, Object> body, SysUser actor) {
      ScanTask task = this.scanTaskService.requireAccessible(taskId, actor.getId());
      List<ScanFinding> findings = this.loadCurrentScanFindings(taskId);
      Map<Long, Vulnerability> vulns = this.loadFindingVulns(findings);
      String title = withTimestamp("本次扫描发现-" + (task.getName() == null ? "#" + taskId : task.getName()));

      try {
         ReportDocumentWriter.ReportDoc doc = this.scanDoc(title, task, findings, vulns, actor);
         List<String> formats = this.parseFormats(body);
         return this.storeReport(
            "SCAN_TASK", title, "scan-" + taskId, this.renderFiles(title, doc, formats), findings.size(), "SCAN_TASK", taskId, scanTaskLabel(task), actor
         );
      } catch (ResponseStatusException var10) {
         throw var10;
      } catch (Exception var11) {
         throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "生成扫描报告失败：" + var11.getMessage());
      }
   }

   @Transactional
   public Map<String, Object> createRiskReport(
      String title, ReportDocumentWriter.ReportDoc doc, Map<String, Object> body, int count, String sourceRef, SysUser actor
   ) {
      try {
         List<String> formats = this.parseFormats(body);
         String stamped = withTimestamp(title);
         ReportDocumentWriter.ReportDoc stampedDoc = new ReportDocumentWriter.ReportDoc(
            stamped, doc.subtitle(), doc.meta(), doc.metrics(), doc.footer(), doc.tables()
         );
         return this.storeReport("RISK", stamped, "risk", this.renderFiles(stamped, stampedDoc, formats), count, "RISK", null, sourceRef, actor);
      } catch (ResponseStatusException var10) {
         throw var10;
      } catch (Exception var11) {
         throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "生成风险排查报告失败：" + var11.getMessage());
      }
   }

   @Transactional
   public Map<String, Object> createRegulatoryReport(Map<String, Object> body, SysUser actor) {
      if (body == null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请求体不能为空");
      } else {
         String mode = str(body.get("mode"));
         mode = mode == null ? "FILTER" : mode.toUpperCase(Locale.ROOT);
         List<RegulatoryVuln> items;
         if ("SELECTION".equals(mode)) {
            items = this.loadRegulatoryByIds(longList(body.get("ids")));
         } else {
            items = this.loadRegulatoryByFilter(body);
            mode = "FILTER";
         }

         if (items.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "没有可导出的监管漏洞");
         } else if (items.size() > 2000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "单次最多导出 2000 条，请缩小范围");
         } else {
            List<String> catalogKeys = this.resolveRegExportKeys(body, actor, "catalogKeys", DEFAULT_REG_CATALOG_KEYS);
            List<String> hitKeys = this.resolveRegExportKeys(body, actor, "hitKeys", DEFAULT_REG_HIT_KEYS);
            this.persistRegulatoryExportPref(actor, catalogKeys, hitKeys);
            String rawTitle = str(body.get("title"));
            String title = withTimestamp(rawTitle == null ? "监管漏洞报告" : rawTitle);

            try {
               ReportDocumentWriter.ReportDoc doc = this.regulatoryDoc(title, items, catalogKeys, hitKeys, actor, mode);
               List<String> formats = this.parseFormats(body);
               int hits = items.stream().mapToInt(r -> (int)this.regulatoryVulnHitRepository.countByRegulatoryId(r.getId())).sum();
               return this.storeReport(
                  "REGULATORY",
                  title,
                  "reg",
                  this.renderFiles(title, doc, formats),
                  items.size(),
                  mode,
                  null,
                  ("FILTER".equals(mode) ? "筛选导出" : "勾选导出") + " · 命中 " + hits,
                  actor
               );
            } catch (ResponseStatusException var12) {
               throw var12;
            } catch (Exception var13) {
               throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "生成监管报告失败：" + var13.getMessage());
            }
         }
      }
   }

   private List<ScanFinding> loadCurrentScanFindings(Long taskId) {
      List<SyncJob> jobs = this.syncJobRepository.findByScanTaskIdOrderByIdDesc(taskId);
      return jobs.isEmpty() ? List.of() : this.scanFindingRepository.findBySyncJobId(jobs.get(0).getId());
   }

   private Map<Long, Vulnerability> loadFindingVulns(List<ScanFinding> findings) {
      LinkedHashSet<Long> ids = new LinkedHashSet<>();

      for (ScanFinding f : findings) {
         if (f.getVulnerabilityId() != null) {
            ids.add(f.getVulnerabilityId());
         }
      }

      if (ids.isEmpty()) {
         return Map.of();
      } else {
         Map<Long, Vulnerability> out = new LinkedHashMap<>();

         for (Vulnerability v : this.vulnerabilityRepository.findAllById(ids)) {
            out.put(v.getId(), v);
         }

         return out;
      }
   }

   @Transactional
   public void registerWorkOrderIfAbsent(WorkOrder wo, int itemCount, SysUser actor) {
      if (wo != null && wo.getId() != null && wo.getChecklistFileName() != null && !wo.getChecklistFileName().isBlank()) {
         if (!this.repository.findByReportTypeAndSourceId("WORK_ORDER", wo.getId()).isPresent()) {
            String ticket = wo.getTicketNo() == null ? String.valueOf(wo.getId()) : wo.getTicketNo();
            String titleBase = wo.getTitle() != null && !wo.getTitle().isBlank() ? wo.getTitle() : "漏洞整改清单";
            OffsetDateTime generatedAt = wo.getChecklistGeneratedAt() == null ? OffsetDateTime.now() : wo.getChecklistGeneratedAt();
            String stamped = withTimestamp(titleBase + "（整改清单）", generatedAt);
            ExportReport r = new ExportReport();
            r.setReportNo(this.nextReportNo("WOCL-" + ticket));
            r.setReportType("WORK_ORDER");
            r.setTitle(stamped);
            r.setStatus("READY");
            r.setFileRelPath("work-order-checklists/" + wo.getChecklistFileName());
            r.setDownloadName(stamped + ".xlsx");
            r.setItemCount(Math.max(itemCount, 0));
            r.setSourceMode("WORK_ORDER");
            r.setSourceId(wo.getId());
            r.setSourceRef(ticket);
            r.setCreatedBy(actor == null ? wo.getCreatedBy() : actor.getId());
            r.setCreatedAt(generatedAt);
            this.repository.save(r);
         }
      }
   }

   private Map<String, Object> storeReport(
      String type,
      String title,
      String prefix,
      List<ReportDocumentWriter.NamedFile> files,
      int count,
      String mode,
      Long sourceId,
      String sourceRef,
      SysUser actor
   ) throws IOException {
      String ext;
      byte[] bytes;
      if (files.size() == 1) {
         ext = extensionOf(files.get(0).name());
         bytes = files.get(0).bytes();
      } else {
         ext = "zip";
         bytes = ReportDocumentWriter.zip(files);
      }

      String stored = prefix
         + "-"
         + FILE_TS.format(OffsetDateTime.now().atZoneSameInstant(ZONE))
         + "-"
         + UUID.randomUUID().toString().substring(0, 8)
         + "."
         + ext;
      Path rel = Path.of("export-reports").resolve(stored);
      this.writeBytes(rel, bytes);
      ExportReport saved = this.persist(type, title, rel.toString().replace('\\', '/'), title + "." + ext, count, mode, sourceId, sourceRef, actor);
      return this.toView(saved);
   }

   private List<ReportDocumentWriter.NamedFile> renderFiles(String title, ReportDocumentWriter.ReportDoc doc, List<String> formats) throws Exception {
      String base = fileBase(title);
      List<ReportDocumentWriter.NamedFile> files = new ArrayList<>();

      for (String format : formats) {
         byte[] bytes = switch (format) {
            case "xlsx" -> this.toXlsx(doc);
            case "docx" -> ReportDocumentWriter.docx(doc);
            case "pdf" -> ReportDocumentWriter.pdf(doc);
            case "md" -> ReportDocumentWriter.markdown(doc);
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不支持的导出格式：" + format);
         };
         files.add(new ReportDocumentWriter.NamedFile(base + "." + format, bytes));
      }

      return files;
   }

   private byte[] toXlsx(ReportDocumentWriter.ReportDoc doc) throws IOException {
      XSSFWorkbook wb = new XSSFWorkbook();

      byte[] var12;
      try {
         ExcelTheme theme = ExcelTheme.of(wb);
         XSSFSheet cover = wb.createSheet("封面");
         theme.writeCover(
            cover,
            doc.title(),
            doc.subtitle(),
            doc.meta().stream().map(p -> new ExcelTheme.Kv(p.label(), p.value())).toList(),
            doc.metrics().stream().map(p -> new ExcelTheme.Metric(p.label(), p.value())).toList(),
            doc.footer()
         );
         int index = 1;

         for (ReportDocumentWriter.Table table : doc.tables()) {
            XSSFSheet sheet = wb.createSheet(excelSheetName(table.name(), index++));
            theme.writeTable(sheet, table.name(), table.summary(), table.headers(), table.rows(), table.total(), table.widths());
         }

         ByteArrayOutputStream bos = new ByteArrayOutputStream();
         wb.write(bos);
         var12 = bos.toByteArray();
      } catch (Throwable var10) {
         try {
            wb.close();
         } catch (Throwable var9) {
            var10.addSuppressed(var9);
         }

         throw var10;
      }

      wb.close();
      return var12;
   }

   private List<String> parseFormats(Map<String, Object> body) {
      if (body != null && body.containsKey("formats") && body.get("formats") != null) {
         Object raw = body.get("formats");
         LinkedHashSet<String> wanted = new LinkedHashSet<>();
         if (raw instanceof String text) {
            for (String part : text.split("[,，]")) {
               if (!part.isBlank()) {
                  wanted.add(part.trim().toLowerCase(Locale.ROOT));
               }
            }
         } else {
            if (!(raw instanceof Collection)) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "导出格式无效");
            }

            for (Object item : (Collection)raw) {
               if (item != null) {
                  String partx = String.valueOf(item).trim().toLowerCase(Locale.ROOT);
                  if (!partx.isEmpty()) {
                     wanted.add(partx);
                  }
               }
            }
         }

         if (wanted.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请至少选择一种导出格式");
         } else {
            List<String> unknown = wanted.stream().filter(f -> !EXPORT_FORMATS.contains(f)).toList();
            if (!unknown.isEmpty()) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不支持的导出格式：" + String.join("、", unknown));
            } else {
               return EXPORT_FORMATS.stream().filter(wanted::contains).toList();
            }
         }
      } else {
         return List.of("xlsx");
      }
   }

   public String contentType(Long id) {
      String name = this.downloadName(id).toLowerCase(Locale.ROOT);
      if (name.endsWith(".docx")) {
         return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
      } else if (name.endsWith(".pdf")) {
         return "application/pdf";
      } else if (name.endsWith(".md")) {
         return "text/markdown;charset=UTF-8";
      } else {
         return name.endsWith(".zip") ? "application/zip" : "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
      }
   }

   private static String excelSheetName(String name, int index) {
      String n = name != null && !name.isBlank() ? name : "明细" + index;
      n = n.replaceAll("[\\\\/*?:\\[\\]]", " ").trim();
      if (n.isEmpty()) {
         n = "明细" + index;
      }

      return n.length() <= 31 ? n : n.substring(0, 31);
   }

   private static String fileBase(String title) {
      String n = title == null ? "报告" : title.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
      if (n.length() > 60) {
         n = n.substring(0, 60).trim();
      }

      return n.isEmpty() ? "报告" : n;
   }

   private static String extensionOf(String name) {
      int dot = name == null ? -1 : name.lastIndexOf(46);
      return dot >= 0 && dot != name.length() - 1 ? name.substring(dot + 1).toLowerCase(Locale.ROOT) : "xlsx";
   }

   private ExportReport persist(
      String type, String title, String relPath, String downloadName, int count, String mode, Long sourceId, String sourceRef, SysUser actor
   ) {
      ExportReport r = new ExportReport();
      r.setReportNo(this.nextReportNo("RPT-" + DAY.format(LocalDate.now(ZONE))));
      r.setReportType(type);
      r.setTitle(clip(title, 512));
      r.setStatus("READY");
      r.setFileRelPath(relPath);
      r.setDownloadName(sanitizeDownload(downloadName));
      r.setItemCount(count);
      r.setSourceMode(mode);
      r.setSourceId(sourceId);
      r.setSourceRef(clip(sourceRef, 128));
      r.setCreatedBy(actor == null ? null : actor.getId());
      r.setCreatedAt(OffsetDateTime.now());
      return (ExportReport)this.repository.save(r);
   }

   private static String clip(String s, int max) {
      if (s == null) {
         return null;
      } else {
         String t = s.trim();
         if (t.isEmpty()) {
            return null;
         } else {
            return t.length() <= max ? t : t.substring(0, max);
         }
      }
   }

   private String nextReportNo(String prefix) {
      String base = prefix.length() > 48 ? prefix.substring(0, 48) : prefix;
      long n = this.repository.countByReportNoStartingWith(base) + 1L;
      if (base.startsWith("WOCL-")) {
         return n <= 1L ? base : base + "-" + n;
      } else {
         return base + "-" + String.format("%04d", n);
      }
   }

   private List<Vulnerability> loadByIds(List<Long> ids, SysUser actor) {
      if (ids.isEmpty()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请先勾选漏洞");
      } else {
         DataScopeService.EffectiveScope scope = this.dataScopeService.resolveForUser(actor.getId());
         List<Vulnerability> out = new ArrayList<>();

         for (Long id : ids) {
            this.vulnerabilityRepository.findById(id).ifPresent(v -> {
               if (v.getDeletedAt() == null && this.dataScopeService.isVisible(v, scope)) {
                  out.add(v);
               }
            });
         }

         return out;
      }
   }

   private List<Vulnerability> loadByFilter(Map<String, Object> body, SysUser actor) {
      Map<String, Object> filters = (Map<String, Object>)(body.get("filters") instanceof Map<?, ?> m ? m : body);
      DataScopeService.EffectiveScope scope = this.dataScopeService.resolveForUser(actor.getId());
      String sev = SeverityLevels.normalizeFilter(str(filters.get("severity")));
      String disp = str(filters.get("dispositionStatus"));
      String kw = str(filters.get("keyword"));
      Sort sort = Sort.by(Direction.DESC, new String[]{"updatedAt"}).and(Sort.by(Direction.DESC, new String[]{"id"}));
      PageRequest pageable = PageRequest.of(0, 2001, sort);
      if (filters.containsKey("conditions")) {
         Page<Vulnerability> matched = this.vulnQueryService.search(scope, kw, this.vulnQueryService.parse(filters.get("conditions")), pageable);
         return matched.getContent();
      } else {
         String tool = str(filters.get("toolInstanceId"));
         OffsetDateTime from = parseDay(str(filters.get("updatedFrom")), true);
         OffsetDateTime to = parseDay(str(filters.get("updatedTo")), false);
         Long appSystemId = longVal(filters.get("appSystemId"));
         Long appSubsystemId = longVal(filters.get("appSubsystemId"));
         Boolean inBaseline = boolVal(filters.get("inBaseline"));
         Boolean whitelisted = boolVal(filters.get("whitelisted"));
         Boolean regulatory = boolVal(filters.get("regulatory"));
         String regulatorySource = str(filters.get("regulatorySource"));
         boolean excludeExempt = disp != null && "PENDING".equalsIgnoreCase(disp);
         if (Boolean.TRUE.equals(inBaseline) || Boolean.TRUE.equals(whitelisted)) {
            excludeExempt = false;
         }

         Page<Vulnerability> page = this.vulnerabilityRepository
            .searchVisible(
               scope.all(),
               emptySafe(scope.projectIds()),
               emptySafe(scope.appSystemIds()),
               emptySafe(scope.appSubsystemIds()),
               emptySafe(scope.orgUnitIds()),
               scope.sourceTypeIds() == null || scope.sourceTypeIds().isEmpty(),
               emptySafe(scope.sourceTypeIds()),
               sev,
               disp,
               kw,
               from != null,
               from != null ? from : OffsetDateTime.parse("1970-01-01T00:00:00Z"),
               to != null,
               to != null ? to : OffsetDateTime.parse("1970-01-01T00:00:00Z"),
               appSystemId != null,
               appSystemId != null ? appSystemId : -1L,
               appSubsystemId != null,
               appSubsystemId != null ? appSubsystemId : -1L,
               tool != null,
               tool != null ? tool : "",
               inBaseline != null,
               Boolean.TRUE.equals(inBaseline),
               whitelisted != null,
               Boolean.TRUE.equals(whitelisted),
               regulatory != null,
               Boolean.TRUE.equals(regulatory),
               regulatorySource != null,
               regulatorySource != null ? regulatorySource : "",
               excludeExempt,
               this.vptModelService.whitelistSoonUntil(),
               pageable
            );
         return page.getContent();
      }
   }

   private ReportDocumentWriter.ReportDoc vulnDoc(String title, List<Vulnerability> vulns, SysUser actor, String mode) {
      this.vulnListLabelService.attach(vulns);
      int critical = 0;
      int high = 0;
      int medium = 0;
      int low = 0;

      for (Vulnerability v : vulns) {
         String sev = v.getSeverityLevel() == null ? "" : v.getSeverityLevel().toUpperCase(Locale.ROOT);
         switch (sev) {
            case "CRITICAL":
               critical++;
               break;
            case "HIGH":
               high++;
               break;
            case "MEDIUM":
               medium++;
               break;
            case "LOW":
            case "INFO":
               low++;
         }
      }

      String scope = "FILTER".equals(mode) ? "当前筛选" : "勾选条目";
      List<ExportReportService.ExportCol> cols = this.allVulnExportColumns(actor);
      List<String> headers = cols.stream().map(ExportReportService.ExportCol::label).toList();
      List<String[]> rows = new ArrayList<>();
      int seq = 1;

      for (Vulnerability v : vulns) {
         int n = seq++;
         String[] vals = new String[cols.size()];

         for (int i = 0; i < cols.size(); i++) {
            vals[i] = this.vulnCell(cols.get(i), v, n);
         }

         rows.add(vals);
      }

      int[] widths = cols.stream().mapToInt(ExportReportService.ExportCol::width).toArray();
      String[] total = new String[cols.size()];
      total[0] = "合计";
      if (cols.size() > 1) {
         total[1] = String.valueOf(vulns.size());
      }

      return new ReportDocumentWriter.ReportDoc(
         "漏洞列表报告",
         null,
         List.of(
            new ReportDocumentWriter.Pair("报告名称", title),
            new ReportDocumentWriter.Pair("类型", "漏洞列表"),
            new ReportDocumentWriter.Pair("范围", scope),
            new ReportDocumentWriter.Pair("条数", String.valueOf(vulns.size())),
            new ReportDocumentWriter.Pair("生成人", actor == null ? "—" : UserLabels.format(actor)),
            new ReportDocumentWriter.Pair("生成时间", DT.format(OffsetDateTime.now().atZoneSameInstant(ZONE)))
         ),
         List.of(
            new ReportDocumentWriter.Pair("漏洞条数", String.valueOf(vulns.size())),
            new ReportDocumentWriter.Pair("超危", String.valueOf(critical)),
            new ReportDocumentWriter.Pair("高危", String.valueOf(high)),
            new ReportDocumentWriter.Pair("中危 / 低危", medium + " / " + low)
         ),
         "内部资料 · 仅供工作使用",
         List.of(new ReportDocumentWriter.Table("漏洞明细", scope + " · 共 " + vulns.size() + " 条", headers, rows, total, widths))
      );
   }

   private List<ExportReportService.ExportCol> resolveVulnExportColumns(SysUser actor) {
      List<VulnFieldDef> enabled = this.vulnFieldDefService.enabledDefs();
      LinkedHashMap<String, ExportReportService.ExportCol> pool = new LinkedHashMap<>();
      pool.put("id", new ExportReportService.ExportCol("id", "ID", 2800));
      pool.put("title", new ExportReportService.ExportCol("title", "标题", 9000));
      pool.put("appSystemName", new ExportReportService.ExportCol("appSystemName", "应用系统", 4200));
      pool.put("appSubsystemName", new ExportReportService.ExportCol("appSubsystemName", "所属模块", 4200));
      pool.put("scanRepoUrl", new ExportReportService.ExportCol("scanRepoUrl", "扫描地址", 8000));
      pool.put("scanRepoBranch", new ExportReportService.ExportCol("scanRepoBranch", "分支", 3200));
      pool.put("projectName", new ExportReportService.ExportCol("projectName", "所属项目", 4200));
      pool.put("severityLevel", new ExportReportService.ExportCol("severityLevel", "级别", 2400));
      pool.put("dispositionStatus", new ExportReportService.ExportCol("dispositionStatus", "处置状态", 3600));
      pool.put("vendorVulnId", new ExportReportService.ExportCol("vendorVulnId", "第三方编号", 4000));
      pool.put("updatedAt", new ExportReportService.ExportCol("updatedAt", "更新时间", 4200));

      for (VulnFieldDef def : enabled) {
         if (def.getFieldKey() != null && !def.getFieldKey().isBlank() && def.isListVisible()) {
            String key = "ext." + def.getFieldKey();
            pool.put(key, new ExportReportService.ExportCol(key, def.getLabel(), catalogWidth(def)));
         }
      }

      List<String> saved = this.loadVulnListColumnKeys(actor);
      List<String> ordered = new ArrayList<>();
      if (saved == null) {
         ordered.addAll(
            List.of(
               "id",
               "title",
               "appSystemName",
               "appSubsystemName",
               "scanRepoUrl",
               "scanRepoBranch",
               "projectName",
               "severityLevel",
               "dispositionStatus",
               "vendorVulnId"
            )
         );

         for (String key : pool.keySet()) {
            if (key.startsWith("ext.")) {
               ordered.add(key);
            }
         }

         ordered.add("updatedAt");
      } else {
         for (String keyx : saved) {
            if (pool.containsKey(keyx) && !ordered.contains(keyx)) {
               ordered.add(keyx);
            }
         }
      }

      if (!ordered.contains("title") && pool.containsKey("title")) {
         int idIdx = ordered.indexOf("id");
         ordered.add(idIdx >= 0 ? idIdx + 1 : 0, "title");
      }

      LinkedHashSet<String> seen = new LinkedHashSet<>();
      List<ExportReportService.ExportCol> cols = new ArrayList<>();
      cols.add(new ExportReportService.ExportCol("seq", "序号", 1800));

      for (String keyxx : ordered) {
         ExportReportService.ExportCol col = pool.get(keyxx);
         if (col != null && seen.add(keyxx)) {
            cols.add(col);
         }
      }

      for (VulnFieldDef defx : enabled) {
         if (defx.getFieldKey() != null && !defx.getFieldKey().isBlank() && !defx.isListVisible()) {
            String keyxxx = "ext." + defx.getFieldKey();
            if (seen.add(keyxxx)) {
               cols.add(new ExportReportService.ExportCol(keyxxx, defx.getLabel(), catalogWidth(defx)));
            }
         }
      }

      return cols;
   }

   private List<String> loadVulnListColumnKeys(SysUser actor) {
      if (actor != null && actor.getId() != null) {
         Map<String, Object> wrap = this.userPrefService.get(actor.getId(), "vuln.list.columns");
         if (wrap.get("value") instanceof Map<?, ?> m) {
            if (m.get("keys") instanceof List<?> list) {
               ArrayList out = new ArrayList();

               for (Object item : list) {
                  if (item != null) {
                     String s = String.valueOf(item).trim();
                     if (!s.isEmpty()) {
                        out.add(s);
                     }
                  }
               }

               int version = 0;
               if (m.get("layoutVersion") instanceof Number number) {
                  version = number.intValue();
               }

               return (List<String>)(version < 1 ? insertAssocListCols(out) : out);
            } else {
               return null;
            }
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   private static List<String> insertAssocListCols(List<String> keys) {
      List<String> missing = new ArrayList<>();

      for (String key : ASSOC_LIST_COLS) {
         if (!keys.contains(key)) {
            missing.add(key);
         }
      }

      if (missing.isEmpty()) {
         return keys;
      } else {
         List<String> out = new ArrayList<>(keys);
         int titleAt = out.indexOf("title");
         int idAt = out.indexOf("id");
         int at = titleAt >= 0 ? titleAt + 1 : (idAt >= 0 ? idAt + 1 : 0);
         out.addAll(at, missing);
         return out;
      }
   }

   private static int catalogWidth(VulnFieldDef def) {
      String type = def.getFieldType() == null ? "" : def.getFieldType().toUpperCase(Locale.ROOT);

      return switch (type) {
         case "TEXTAREA" -> 9000;
         case "URL" -> 7000;
         default -> 4200;
      };
   }

   private List<ExportReportService.ExportCol> allVulnExportColumns(SysUser actor) {
      List<ExportReportService.ExportCol> cols = new ArrayList<>();
      cols.add(new ExportReportService.ExportCol("seq", "序号", 1600));
      cols.add(new ExportReportService.ExportCol("id", "ID", 2200));
      cols.add(new ExportReportService.ExportCol("title", "漏洞名称", 9000));
      cols.add(new ExportReportService.ExportCol("severityLevel", "级别", 2200));
      cols.add(new ExportReportService.ExportCol("dispositionStatus", "处置状态", 4200));
      cols.add(new ExportReportService.ExportCol("falsePositiveMark", "误报", 1800));
      cols.add(new ExportReportService.ExportCol("riskAcceptedMark", "风险接受", 2200));
      cols.add(new ExportReportService.ExportCol("inBaseline", "基线", 1800));
      cols.add(new ExportReportService.ExportCol("whitelisted", "白名单", 1800));
      cols.add(new ExportReportService.ExportCol("whitelistExpiresAt", "白名单到期", 4200));
      cols.add(new ExportReportService.ExportCol("regulatory", "监管", 1800));
      cols.add(new ExportReportService.ExportCol("regulatorySource", "监管来源", 3600));
      cols.add(new ExportReportService.ExportCol("appSystemName", "应用系统", 4200));
      cols.add(new ExportReportService.ExportCol("appSubsystemName", "所属模块", 4200));
      cols.add(new ExportReportService.ExportCol("appSubsystemVersion", "模块版本", 2800));
      cols.add(new ExportReportService.ExportCol("projectName", "所属项目", 4200));
      cols.add(new ExportReportService.ExportCol("orgUnitName", "组织", 3600));
      cols.add(new ExportReportService.ExportCol("scanRepoUrl", "扫描地址", 8000));
      cols.add(new ExportReportService.ExportCol("scanRepoBranch", "分支", 2800));
      cols.add(new ExportReportService.ExportCol("cveId", "CVE", 3600));
      cols.add(new ExportReportService.ExportCol("cnvdId", "CNVD", 3600));
      cols.add(new ExportReportService.ExportCol("cnnvdId", "CNNVD", 3600));
      cols.add(new ExportReportService.ExportCol("ghsaId", "GHSA", 3600));
      cols.add(new ExportReportService.ExportCol("osvId", "OSV", 3600));
      cols.add(new ExportReportService.ExportCol("cweId", "CWE", 2400));
      cols.add(new ExportReportService.ExportCol("vendorVulnId", "第三方编号", 4000));
      cols.add(new ExportReportService.ExportCol("externalId", "外部编号", 4200));
      cols.add(new ExportReportService.ExportCol("fingerprint", "指纹", 5200));
      cols.add(new ExportReportService.ExportCol("vulnType", "漏洞类型", 3600));
      cols.add(new ExportReportService.ExportCol("location", "发现位置", 8000));
      cols.add(new ExportReportService.ExportCol("affectedComponent", "受影响组件", 5200));
      cols.add(new ExportReportService.ExportCol("componentName", "组件名称", 4200));
      cols.add(new ExportReportService.ExportCol("affectedVersionRange", "受影响版本", 4200));
      cols.add(new ExportReportService.ExportCol("fixedVersion", "修复版本", 3200));
      cols.add(new ExportReportService.ExportCol("cpe", "CPE", 6400));
      cols.add(new ExportReportService.ExportCol("protocol", "协议", 1800));
      cols.add(new ExportReportService.ExportCol("requestMethod", "请求方法", 2200));
      cols.add(new ExportReportService.ExportCol("port", "端口", 1600));
      cols.add(new ExportReportService.ExportCol("cvssScore", "CVSS", 1800));
      cols.add(new ExportReportService.ExportCol("cvssVector", "CVSS向量", 6400));
      cols.add(new ExportReportService.ExportCol("attackVector", "攻击向量", 2400));
      cols.add(new ExportReportService.ExportCol("dependencyScope", "依赖层级", 2400));
      cols.add(new ExportReportService.ExportCol("vulnIntelStatus", "情报状态", 2800));
      cols.add(new ExportReportService.ExportCol("description", "描述", 12000));
      cols.add(new ExportReportService.ExportCol("impact", "影响", 10000));
      cols.add(new ExportReportService.ExportCol("remediation", "修复建议", 10000));
      cols.add(new ExportReportService.ExportCol("evidence", "证据", 10000));
      cols.add(new ExportReportService.ExportCol("referencesText", "参考", 8000));
      cols.add(new ExportReportService.ExportCol("toolInstanceId", "发现工具", 3600));
      cols.add(new ExportReportService.ExportCol("discoveredAt", "发现时间", 4200));
      cols.add(new ExportReportService.ExportCol("publishedAt", "披露时间", 4200));
      cols.add(new ExportReportService.ExportCol("createdAt", "创建时间", 4200));
      cols.add(new ExportReportService.ExportCol("updatedAt", "更新时间", 4200));
      cols.add(new ExportReportService.ExportCol("closedAt", "关闭时间", 4200));
      cols.add(new ExportReportService.ExportCol("tags", "标签", 5200));

      for (VulnFieldDef def : this.vulnFieldDefService.enabledDefs()) {
         if (def.getFieldKey() != null && !def.getFieldKey().isBlank()) {
            cols.add(new ExportReportService.ExportCol("ext." + def.getFieldKey(), def.getLabel(), catalogWidth(def)));
         }
      }

      return cols;
   }

   private String vulnCell(ExportReportService.ExportCol col, Vulnerability v, int seq) {
      String key = col.key();

      String raw = switch (key) {
         case "seq" -> String.valueOf(seq);
         case "id" -> v.getId() == null ? "" : String.valueOf(v.getId());
         case "title" -> nullToEmpty(v.getTitle());
         case "appSystemName" -> nullToEmpty(v.getAppSystemName());
         case "appSubsystemName" -> nullToEmpty(v.getAppSubsystemName());
         case "appSubsystemVersion" -> nullToEmpty(v.getAppSubsystemVersion());
         case "scanRepoUrl" -> nullToEmpty(v.getScanRepoUrl());
         case "scanRepoBranch" -> nullToEmpty(v.getScanRepoBranch());
         case "projectName" -> nullToEmpty(v.getProjectName());
         case "orgUnitName" -> nullToEmpty(v.getOrgUnitName());
         case "severityLevel" -> severityLabel(v.getSeverityLevel());
         case "dispositionStatus" -> dispositionLabel(v.getDispositionStatus());
         case "falsePositiveMark" -> yesNo(v.isFalsePositiveMark());
         case "riskAcceptedMark" -> yesNo(v.isRiskAcceptedMark());
         case "inBaseline" -> yesNo(v.isInBaseline());
         case "whitelisted" -> yesNo(v.isWhitelisted());
         case "whitelistExpiresAt" -> formatDt(v.getWhitelistExpiresAt());
         case "regulatory" -> yesNo(v.isRegulatory());
         case "regulatorySource" -> nullToEmpty(v.getRegulatorySource());
         case "cveId" -> nullToEmpty(v.getCveId());
         case "cnvdId" -> nullToEmpty(v.getCnvdId());
         case "cnnvdId" -> nullToEmpty(v.getCnnvdId());
         case "ghsaId" -> nullToEmpty(v.getGhsaId());
         case "osvId" -> nullToEmpty(v.getOsvId());
         case "cweId" -> nullToEmpty(v.getCweId());
         case "vendorVulnId" -> nullToEmpty(v.getVendorVulnId());
         case "externalId" -> nullToEmpty(v.getExternalId());
         case "fingerprint" -> nullToEmpty(v.getFingerprint());
         case "vulnType" -> nullToEmpty(v.getVulnType());
         case "location" -> nullToEmpty(v.getLocation());
         case "affectedComponent" -> nullToEmpty(v.getAffectedComponent());
         case "componentName" -> nullToEmpty(v.getComponentName());
         case "affectedVersionRange" -> nullToEmpty(v.getAffectedVersionRange());
         case "fixedVersion" -> nullToEmpty(v.getFixedVersion());
         case "cpe" -> nullToEmpty(v.getCpe());
         case "protocol" -> nullToEmpty(v.getProtocol());
         case "requestMethod" -> nullToEmpty(v.getRequestMethod());
         case "port" -> v.getPort() == null ? "" : String.valueOf(v.getPort());
         case "cvssScore" -> v.getCvssScore() == null ? "" : v.getCvssScore().stripTrailingZeros().toPlainString();
         case "cvssVector" -> nullToEmpty(v.getCvssVector());
         case "attackVector" -> attackVectorLabel(v.getAttackVector());
         case "dependencyScope" -> dependencyScopeLabel(v.getDependencyScope());
         case "vulnIntelStatus" -> intelStatusLabel(v.getVulnIntelStatus());
         case "description" -> nullToEmpty(v.getDescription());
         case "impact" -> nullToEmpty(v.getImpact());
         case "remediation" -> nullToEmpty(v.getRemediation());
         case "evidence" -> nullToEmpty(v.getEvidence());
         case "referencesText" -> nullToEmpty(v.getReferencesText());
         case "toolInstanceId" -> nullToEmpty(v.getToolInstanceId());
         case "discoveredAt" -> formatDt(v.getDiscoveredAt());
         case "publishedAt" -> formatDt(v.getPublishedAt());
         case "createdAt" -> formatDt(v.getCreatedAt());
         case "updatedAt" -> formatDt(v.getUpdatedAt());
         case "closedAt" -> formatDt(v.getClosedAt());
         case "tags" -> v.getTags() == null ? "" : (String)v.getTags().stream().map(Vulnerability.TagView::name).reduce((a, b) -> a + "、" + b).orElse("");
         default -> key.startsWith("ext.") ? formatCustom(v, key.substring(4)) : "";
      };
      String shown = raw == null ? "" : raw.trim();
      return clipCell(shown.isEmpty() ? "—" : shown);
   }

   private static String attackVectorLabel(String code) {
      if (code != null && !code.isBlank()) {
         String var1 = code.trim().toUpperCase(Locale.ROOT);

         return switch (var1) {
            case "N" -> "网络";
            case "A" -> "相邻";
            case "L" -> "本地";
            case "P" -> "物理";
            default -> code;
         };
      } else {
         return "";
      }
   }

   private static String dependencyScopeLabel(String code) {
      if (code != null && !code.isBlank()) {
         String var1 = code.trim().toUpperCase(Locale.ROOT);

         return switch (var1) {
            case "DIRECT" -> "直接依赖";
            case "TRANSITIVE" -> "间接依赖";
            default -> code;
         };
      } else {
         return "";
      }
   }

   private static String intelStatusLabel(String code) {
      if (code != null && !code.isBlank()) {
         String var1 = code.trim().toUpperCase(Locale.ROOT);

         return switch (var1) {
            case "PUBLIC" -> "已公开";
            case "FIXED" -> "已修复";
            case "HAS_POC" -> "有验证代码";
            case "IN_THE_WILD" -> "在野利用";
            default -> code;
         };
      } else {
         return "";
      }
   }

   private static String dispositionCell(Vulnerability v) {
      StringBuilder sb = new StringBuilder(dispositionLabel(v.getDispositionStatus()));
      if (v.isFalsePositiveMark()) {
         sb.append("；误报");
      }

      if (v.isRiskAcceptedMark()) {
         sb.append("；风险接受");
      }

      if (v.isInBaseline()) {
         sb.append("；基线");
      }

      if (v.isWhitelisted()) {
         sb.append("；已加白");
      }

      return sb.toString();
   }

   private static String formatCustom(Vulnerability v, String fieldKey) {
      Map<String, Object> cf = v.getCustomFields();
      return cf != null && fieldKey != null && !fieldKey.isBlank() ? formatCustomValue(cf.get(fieldKey)) : "";
   }

   private static String formatCustomValue(Object raw) {
      if (raw == null) {
         return "";
      } else if (raw instanceof String s) {
         return s;
      } else if (raw instanceof Collection<?> c) {
         List<String> parts = new ArrayList<>();

         for (Object item : c) {
            String p = formatCustomValue(item);
            if (!p.isEmpty()) {
               parts.add(p);
            }
         }

         return String.join("、", parts);
      } else if (raw instanceof Map<?, ?> m) {
         if (m.isEmpty()) {
            return "";
         } else {
            List<String> parts = new ArrayList<>();
            m.forEach((k, val) -> {
               String px = formatCustomValue(val);
               if (!px.isEmpty()) {
                  parts.add(k + "=" + px);
               }
            });
            return String.join("；", parts);
         }
      } else {
         return String.valueOf(raw);
      }
   }

   private static String clipCell(String s) {
      if (s == null) {
         return "";
      } else {
         return s.length() <= 32000 ? s : s.substring(0, 31999) + "…";
      }
   }

   private ReportDocumentWriter.ReportDoc scanDoc(String reportTitle, ScanTask task, List<ScanFinding> findings, Map<Long, Vulnerability> vulns, SysUser actor) {
      this.vulnListLabelService.attach(new ArrayList<>(vulns.values()));
      int baselineCount = 0;
      int whitelistCount = 0;
      int pendingCount = 0;

      for (ScanFinding f : findings) {
         Vulnerability v = f.getVulnerabilityId() == null ? null : vulns.get(f.getVulnerabilityId());
         if (v != null) {
            if (v.isInBaseline()) {
               baselineCount++;
            }

            if (VulnTrackExemption.isWhitelistedEffective(v)) {
               whitelistCount++;
            }

            if (VulnTrackExemption.isPendingTrack(v)) {
               pendingCount++;
            }
         }
      }

      List<ExportReportService.ExportCol> cols = new ArrayList<>(this.allVulnExportColumns(actor));
      int insertAt = 0;

      for (int i = 0; i < cols.size(); i++) {
         if ("dispositionStatus".equals(cols.get(i).key())) {
            insertAt = i + 1;
            break;
         }
      }

      cols.add(insertAt, new ExportReportService.ExportCol("needTrack", "是否需要处置", 2800));
      cols.add(insertAt, new ExportReportService.ExportCol("ingestResult", "入库结果", 3200));
      List<String> headers = cols.stream().map(ExportReportService.ExportCol::label).toList();
      List<String[]> rows = new ArrayList<>();
      int[] widths = cols.stream().mapToInt(ExportReportService.ExportCol::width).toArray();
      int seq = 1;

      for (ScanFinding fx : findings) {
         Vulnerability v = fx.getVulnerabilityId() == null ? null : vulns.get(fx.getVulnerabilityId());
         String[] vals = new String[cols.size()];
         int n = seq++;

         for (int ix = 0; ix < cols.size(); ix++) {
            vals[ix] = this.scanCell(cols.get(ix), fx, v, n);
         }

         rows.add(vals);
      }

      String[] total = new String[cols.size()];
      total[0] = "合计";
      total[1] = String.valueOf(findings.size());
      return new ReportDocumentWriter.ReportDoc(
         "扫描任务报告",
         null,
         this.taskMeta(task, reportTitle, actor),
         List.of(
            new ReportDocumentWriter.Pair("本次发现", String.valueOf(findings.size())),
            new ReportDocumentWriter.Pair("需处置", String.valueOf(pendingCount)),
            new ReportDocumentWriter.Pair("基线命中", String.valueOf(baselineCount)),
            new ReportDocumentWriter.Pair("白名单命中", String.valueOf(whitelistCount))
         ),
         "内部资料 · 仅供工作使用",
         List.of(new ReportDocumentWriter.Table("漏洞明细", "本次扫描发现 · 共 " + findings.size() + " 条", headers, rows, total, widths))
      );
   }

   private String scanCell(ExportReportService.ExportCol col, ScanFinding finding, Vulnerability vuln, int seq) {
      String key = col.key();
      if ("ingestResult".equals(key)) {
         return ingestLabel(finding.getIngestResult());
      } else if ("needTrack".equals(key)) {
         return yesNo(VulnTrackExemption.isPendingTrack(vuln));
      } else if (vuln == null) {
         String raw = switch (key) {
            case "seq" -> String.valueOf(seq);
            case "id" -> finding.getVulnerabilityId() == null ? "" : String.valueOf(finding.getVulnerabilityId());
            case "title" -> nullToEmpty(finding.getTitle());
            case "severityLevel" -> severityLabel(finding.getSeverityLevel());
            case "vendorVulnId" -> nullToEmpty(finding.getVendorVulnId());
            case "cveId" -> nullToEmpty(finding.getCveId());
            default -> "";
         };
         String shown = raw == null ? "" : raw.trim();
         return !shown.isEmpty() && !"-".equals(shown) ? shown : "—";
      } else {
         return this.vulnCell(col, vuln, seq);
      }
   }

   private List<ReportDocumentWriter.Pair> taskMeta(ScanTask task, String reportTitle, SysUser actor) {
      String creator = task.getCreatedBy() == null ? "—" : this.sysUserRepository.findById(task.getCreatedBy()).map(UserLabels::format).orElse("—");
      String handler = task.getLastHandledBy() == null ? "—" : this.sysUserRepository.findById(task.getLastHandledBy()).map(UserLabels::format).orElse("—");
      return List.of(
         new ReportDocumentWriter.Pair("报告名称", reportTitle),
         new ReportDocumentWriter.Pair("类型", "扫描任务"),
         new ReportDocumentWriter.Pair("任务ID", task.getId() == null ? "—" : String.valueOf(task.getId())),
         new ReportDocumentWriter.Pair("任务名称", textOrDash(task.getName())),
         new ReportDocumentWriter.Pair("任务状态", textOrDash(task.getStatus())),
         new ReportDocumentWriter.Pair("扫描阶段", textOrDash(task.getScanPhase())),
         new ReportDocumentWriter.Pair("工具实例", textOrDash(task.getToolInstanceId())),
         new ReportDocumentWriter.Pair("所属项目", this.assetName(task.getProjectAssetId(), "project")),
         new ReportDocumentWriter.Pair("应用系统", this.assetName(task.getAppSystemId(), "system")),
         new ReportDocumentWriter.Pair("系统模块", this.assetName(task.getAppSubsystemId(), "subsystem")),
         new ReportDocumentWriter.Pair("系统版本", textOrDash(task.getAppSystemVersion())),
         new ReportDocumentWriter.Pair("模块版本", textOrDash(task.getAppSubsystemVersion())),
         new ReportDocumentWriter.Pair("仓库类型", repoTypeLabel(task.getRepoType())),
         new ReportDocumentWriter.Pair("仓库地址", textOrDash(task.getRepoUrl())),
         new ReportDocumentWriter.Pair("分支", textOrDash(task.getRepoBranch())),
         new ReportDocumentWriter.Pair("仓库账号", textOrDash(task.getRepoUsername())),
         new ReportDocumentWriter.Pair("门禁结果", gateLabel(task.getGateResult())),
         new ReportDocumentWriter.Pair("门禁说明", textOrDash(task.getGateReason())),
         new ReportDocumentWriter.Pair("创建人", creator),
         new ReportDocumentWriter.Pair("最后处理人", handler),
         new ReportDocumentWriter.Pair("开始时间", textOrDash(formatDt(task.getStartedAt()))),
         new ReportDocumentWriter.Pair("结束时间", textOrDash(formatDt(task.getFinishedAt()))),
         new ReportDocumentWriter.Pair("生成人", actor == null ? "—" : UserLabels.format(actor)),
         new ReportDocumentWriter.Pair("生成时间", DT.format(OffsetDateTime.now().atZoneSameInstant(ZONE)))
      );
   }

   private String assetName(Long id, String kind) {
      if (id == null) {
         return "—";
      } else {
         return switch (kind) {
            case "project" -> (String)this.projectAssetRepository.findById(id).map(p -> textOrDash(p.getName())).orElse("—");
            case "system" -> (String)this.appSystemRepository.findById(id).map(s -> textOrDash(s.getName())).orElse("—");
            case "subsystem" -> (String)this.appSubsystemRepository.findById(id).map(s -> textOrDash(s.getName())).orElse("—");
            default -> "—";
         };
      }
   }

   private static String repoTypeLabel(String type) {
      if (type != null && !type.isBlank()) {
         String var1 = type.trim().toUpperCase(Locale.ROOT);

         return switch (var1) {
            case "GIT" -> "Git";
            case "SVN" -> "SVN";
            default -> type;
         };
      } else {
         return "—";
      }
   }

   private static String gateLabel(String code) {
      if (code != null && !code.isBlank()) {
         String var1 = code.trim().toUpperCase(Locale.ROOT);

         return switch (var1) {
            case "PASS", "PASSED", "SUCCESS" -> "通过";
            case "FAIL", "FAILED" -> "不通过";
            default -> code;
         };
      } else {
         return "—";
      }
   }

   private static String textOrDash(String value) {
      return value != null && !value.isBlank() ? value.trim() : "—";
   }

   private static String yesNo(boolean v) {
      return v ? "是" : "否";
   }

   private static String scanTaskLabel(ScanTask task) {
      if (task == null) {
         return null;
      } else if (task.getName() != null && !task.getName().isBlank()) {
         return task.getName().trim();
      } else {
         return task.getId() == null ? null : "#" + task.getId();
      }
   }

   private String resolveSourceRef(ExportReport r) {
      if (r != null && "SCAN_TASK".equals(r.getReportType()) && r.getSourceId() != null) {
         String live = this.scanTaskRepository.findById(r.getSourceId()).map(ExportReportService::scanTaskLabel).orElse(null);
         if (live != null && !live.isBlank() && !live.equals(String.valueOf(r.getSourceId()))) {
            return live;
         }
      }

      String stored = r == null ? null : r.getSourceRef();
      return stored != null && r.getSourceId() != null && stored.equals(String.valueOf(r.getSourceId())) ? "#" + r.getSourceId() : stored;
   }

   private Map<String, Object> toView(ExportReport r) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", r.getId());
      m.put("reportNo", r.getReportNo());
      m.put("reportType", r.getReportType());
      m.put("reportTypeLabel", typeLabel(r.getReportType()));
      m.put("title", r.getTitle());
      m.put("status", r.getStatus());
      m.put("itemCount", r.getItemCount());
      m.put("sourceMode", r.getSourceMode());
      m.put("sourceId", r.getSourceId());
      m.put("sourceRef", this.resolveSourceRef(r));
      m.put("downloadName", r.getDownloadName());
      m.put("createdBy", r.getCreatedBy());
      m.put(
         "createdByName",
         r.getCreatedBy() == null ? "-" : this.sysUserRepository.findById(r.getCreatedBy()).map(UserLabels::format).orElse("#" + r.getCreatedBy())
      );
      m.put("createdAt", r.getCreatedAt());
      return m;
   }

   public String reportType(Long id) {
      return this.require(id).getReportType();
   }

   private ExportReport require(Long id) {
      return (ExportReport)this.repository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "报告不存在"));
   }

   private void writeBytes(Path relative, byte[] bytes) throws IOException {
      Path dir = Path.of(this.storageDir).toAbsolutePath().normalize();
      Path target = dir.resolve(relative).normalize();
      if (!target.startsWith(dir)) {
         throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "报告路径非法");
      } else {
         Files.createDirectories(target.getParent());
         Files.write(target, bytes);
      }
   }

   private Path resolveStored(String rel) {
      Path dir = Path.of(this.storageDir).toAbsolutePath().normalize();
      Path target = dir.resolve(rel).normalize();
      if (!target.startsWith(dir)) {
         throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "报告路径非法");
      } else {
         return target;
      }
   }

   private List<RegulatoryVuln> loadRegulatoryByIds(List<Long> ids) {
      if (ids.isEmpty()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请先勾选监管漏洞");
      } else {
         Map<Long, RegulatoryVuln> byId = new LinkedHashMap<>();

         for (RegulatoryVuln r : this.regulatoryVulnRepository.findAllById(ids)) {
            byId.put(r.getId(), r);
         }

         List<RegulatoryVuln> out = new ArrayList<>();

         for (Long id : ids) {
            RegulatoryVuln r = byId.get(id);
            if (r != null) {
               out.add(r);
            }
         }

         return out;
      }
   }

   private List<RegulatoryVuln> loadRegulatoryByFilter(Map<String, Object> body) {
      Map<String, Object> filters = (Map<String, Object>)(body.get("filters") instanceof Map<?, ?> m ? m : body);
      String keyword = str(filters.get("keyword"));
      String agency = str(filters.get("agency"));
      String sourceType = str(filters.get("sourceType"));
      String severity = str(filters.get("severity"));
      String status = str(filters.get("status"));
      Integer applyYear = intVal(filters.get("applyYear"));
      String batchLabel = str(filters.get("batchLabel"));
      LocalDate issuedFrom = parseLocalDate(str(filters.get("issuedFrom")));
      LocalDate issuedTo = parseLocalDate(str(filters.get("issuedTo")));
      return this.regulatoryVulnRepository
         .search(
            keyword,
            agency,
            sourceType,
            severity,
            status,
            applyYear,
            batchLabel,
            issuedFrom != null,
            issuedFrom != null ? issuedFrom : LocalDate.EPOCH,
            issuedTo != null,
            issuedTo != null ? issuedTo : LocalDate.EPOCH,
            PageRequest.of(0, 2001, Sort.by(Direction.DESC, new String[]{"id"}))
         )
         .getContent();
   }

   private List<String> resolveRegExportKeys(Map<String, Object> body, SysUser actor, String field, List<String> defaults) {
      List<String> fromBody = stringList(body.get(field));
      if (!fromBody.isEmpty()) {
         return this.sanitizeRegKeys(fromBody, field);
      } else {
         if (actor != null && actor.getId() != null) {
            Map<String, Object> wrap = this.userPrefService.get(actor.getId(), "regulatory.export.columns");
            if (wrap.get("value") instanceof Map<?, ?> m) {
               List<String> saved = stringList(m.get(field));
               if (!saved.isEmpty()) {
                  return this.sanitizeRegKeys(saved, field);
               }
            }
         }

         return defaults;
      }
   }

   private List<String> sanitizeRegKeys(List<String> raw, String field) {
      Set<String> allowed = "hitKeys".equals(field) ? REG_HIT_ALLOWED : REG_CATALOG_ALLOWED;
      LinkedHashSet<String> out = new LinkedHashSet<>();

      for (String k : raw) {
         if (k != null && allowed.contains(k)) {
            out.add(k);
         }
      }

      if ("catalogKeys".equals(field)) {
         if (!out.contains("regNo")) {
            out.add("regNo");
         }

         if (!out.contains("title")) {
            out.add("title");
         }
      }

      if (out.isEmpty()) {
         return "hitKeys".equals(field) ? DEFAULT_REG_HIT_KEYS : DEFAULT_REG_CATALOG_KEYS;
      } else {
         return new ArrayList<>(out);
      }
   }

   private void persistRegulatoryExportPref(SysUser actor, List<String> catalogKeys, List<String> hitKeys) {
      if (actor != null && actor.getId() != null) {
         Map<String, Object> value = new LinkedHashMap<>();
         value.put("catalogKeys", catalogKeys);
         value.put("hitKeys", hitKeys);

         try {
            this.userPrefService.put(actor.getId(), "regulatory.export.columns", value);
         } catch (Exception var6) {
         }
      }
   }

   private ReportDocumentWriter.ReportDoc regulatoryDoc(
      String title, List<RegulatoryVuln> items, List<String> catalogKeys, List<String> hitKeys, SysUser actor, String mode
   ) {
      int active = 0;
      int critical = 0;
      int high = 0;
      int hitTotal = 0;

      for (RegulatoryVuln r : items) {
         if ("ACTIVE".equals(r.getStatus())) {
            active++;
         }

         String sev = r.getSeverity() == null ? "" : r.getSeverity().toUpperCase(Locale.ROOT);
         if ("CRITICAL".equals(sev)) {
            critical++;
         } else if ("HIGH".equals(sev)) {
            high++;
         }

         hitTotal += (int)this.regulatoryVulnHitRepository.countByRegulatoryId(r.getId());
      }

      String scope = "FILTER".equals(mode) ? "当前筛选" : "勾选条目";
      List<ReportDocumentWriter.Table> tables = new ArrayList<>();
      List<String> catalogHeaders = catalogKeys.stream().map(this::regCatalogLabel).toList();
      List<String[]> catalogRows = new ArrayList<>();
      int seq = 1;

      for (RegulatoryVuln r : items) {
         int n = seq++;
         String[] vals = new String[catalogKeys.size()];

         for (int i = 0; i < catalogKeys.size(); i++) {
            vals[i] = clipCell(this.regCatalogCell(catalogKeys.get(i), r, n));
         }

         catalogRows.add(vals);
      }

      tables.add(new ReportDocumentWriter.Table("监管台账", scope + " · 共 " + items.size() + " 条", catalogHeaders, catalogRows, null, catalogWidths(catalogKeys)));
      if (!hitKeys.isEmpty()) {
         List<String> hitHeaders = hitKeys.stream().map(this::regHitLabel).toList();
         List<String[]> hitRows = new ArrayList<>();
         int hseq = 1;

         for (RegulatoryVuln r : items) {
            for (RegulatoryVulnHit hit : this.regulatoryVulnHitRepository.findByRegulatoryId(r.getId())) {
               Vulnerability v = (Vulnerability)this.vulnerabilityRepository.findById(hit.getVulnerabilityId()).orElse(null);
               if (v != null && v.getDeletedAt() == null) {
                  int n = hseq++;
                  String[] vals = new String[hitKeys.size()];

                  for (int i = 0; i < hitKeys.size(); i++) {
                     vals[i] = clipCell(this.regHitCell(hitKeys.get(i), r, hit, v, n));
                  }

                  hitRows.add(vals);
               }
            }
         }

         tables.add(new ReportDocumentWriter.Table("关联资产漏洞", "共 " + hitRows.size() + " 条命中", hitHeaders, hitRows, null, hitWidths(hitKeys)));
      }

      return new ReportDocumentWriter.ReportDoc(
         title,
         "监管漏洞报告",
         List.of(
            new ReportDocumentWriter.Pair("报告名称", title),
            new ReportDocumentWriter.Pair("类型", "监管漏洞"),
            new ReportDocumentWriter.Pair("范围", scope),
            new ReportDocumentWriter.Pair("台账条数", String.valueOf(items.size())),
            new ReportDocumentWriter.Pair("关联资产漏洞", String.valueOf(hitTotal)),
            new ReportDocumentWriter.Pair("生成人", actor == null ? "—" : UserLabels.format(actor)),
            new ReportDocumentWriter.Pair("生成时间", DT.format(OffsetDateTime.now().atZoneSameInstant(ZONE)))
         ),
         List.of(
            new ReportDocumentWriter.Pair("台账条数", String.valueOf(items.size())),
            new ReportDocumentWriter.Pair("已命中", String.valueOf(hitTotal)),
            new ReportDocumentWriter.Pair("生效", String.valueOf(active)),
            new ReportDocumentWriter.Pair("超危 / 高危", critical + " / " + high)
         ),
         "内部资料 · 仅供工作使用",
         tables
      );
   }

   private String regCatalogLabel(String key) {
      return switch (key) {
         case "seq" -> "序号";
         case "regNo" -> "监管编号";
         case "title" -> "标题";
         case "agency" -> "监管机构";
         case "sourceType" -> "来源类型";
         case "severity" -> "等级";
         case "cveId" -> "CVE";
         case "cnvdId" -> "CNVD";
         case "cnnvdId" -> "CNNVD";
         case "vendorVulnId" -> "厂商编号";
         case "docNo" -> "文号";
         case "noticeName" -> "通报名称";
         case "issuedAt" -> "通报日期";
         case "investigateDeadline" -> "排查截止";
         case "fixDeadline" -> "修复截止";
         case "applyYear" -> "适用年度";
         case "batchLabel" -> "专项批次";
         case "status" -> "状态";
         case "hitCount" -> "命中数";
         case "vulnType" -> "漏洞类型";
         case "affectedComponent" -> "影响组件";
         case "affectedVersionRange" -> "版本范围";
         default -> key;
      };
   }

   private String regHitLabel(String key) {
      return switch (key) {
         case "seq" -> "序号";
         case "regNo" -> "监管编号";
         case "catalogTitle" -> "监管标题";
         case "vulnerabilityId" -> "漏洞ID";
         case "vulnTitle" -> "漏洞标题";
         case "vulnSeverity" -> "级别";
         case "dispositionStatus" -> "处置状态";
         case "matchType" -> "匹配方式";
         case "cveId" -> "CVE";
         case "vendorVulnId" -> "厂商编号";
         case "location" -> "发现位置";
         case "project" -> "项目资产";
         case "appSystem" -> "应用系统";
         case "appSubsystem" -> "系统模块";
         default -> key;
      };
   }

   private String regCatalogCell(String key, RegulatoryVuln r, int seq) {
      return switch (key) {
         case "seq" -> String.valueOf(seq);
         case "regNo" -> nullToEmpty(r.getRegNo());
         case "title" -> nullToEmpty(r.getTitle());
         case "agency" -> nullToEmpty(RegulatoryCatalog.agencyLabel(r.getAgency()));
         case "sourceType" -> nullToEmpty(RegulatoryCatalog.sourceLabel(r.getSourceType()));
         case "severity" -> nullToEmpty(RegulatoryCatalog.severityLabel(r.getSeverity()));
         case "cveId" -> nullToEmpty(r.getCveId());
         case "cnvdId" -> nullToEmpty(r.getCnvdId());
         case "cnnvdId" -> nullToEmpty(r.getCnnvdId());
         case "vendorVulnId" -> nullToEmpty(r.getVendorVulnId());
         case "docNo" -> nullToEmpty(r.getDocNo());
         case "noticeName" -> nullToEmpty(r.getNoticeName());
         case "issuedAt" -> r.getIssuedAt() == null ? "" : r.getIssuedAt().toString();
         case "investigateDeadline" -> r.getInvestigateDeadline() == null ? "" : r.getInvestigateDeadline().toString();
         case "fixDeadline" -> r.getFixDeadline() == null ? "" : r.getFixDeadline().toString();
         case "applyYear" -> r.getApplyYear() == null ? "" : String.valueOf(r.getApplyYear());
         case "batchLabel" -> nullToEmpty(r.getBatchLabel());
         case "status" -> nullToEmpty(RegulatoryCatalog.statusLabel(r.getStatus()));
         case "hitCount" -> String.valueOf(this.regulatoryVulnHitRepository.countByRegulatoryId(r.getId()));
         case "vulnType" -> nullToEmpty(r.getVulnType());
         case "affectedComponent" -> nullToEmpty(r.getAffectedComponent());
         case "affectedVersionRange" -> nullToEmpty(r.getAffectedVersionRange());
         default -> "";
      };
   }

   private String regHitCell(String key, RegulatoryVuln r, RegulatoryVulnHit hit, Vulnerability v, int seq) {
      return switch (key) {
         case "seq" -> String.valueOf(seq);
         case "regNo" -> nullToEmpty(r.getRegNo());
         case "catalogTitle" -> nullToEmpty(r.getTitle());
         case "vulnerabilityId" -> v.getId() == null ? "" : String.valueOf(v.getId());
         case "vulnTitle" -> nullToEmpty(v.getTitle());
         case "vulnSeverity" -> severityLabel(v.getSeverityLevel());
         case "dispositionStatus" -> dispositionLabel(v.getDispositionStatus());
         case "matchType" -> nullToEmpty(RegulatoryCatalog.matchLabel(hit.getMatchType()));
         case "cveId" -> nullToEmpty(v.getCveId());
         case "vendorVulnId" -> nullToEmpty(v.getVendorVulnId());
         case "location" -> nullToEmpty(v.getLocation());
         case "project" -> this.assetName("project", v.getProjectAssetId());
         case "appSystem" -> this.assetName("system", v.getAppSystemId());
         case "appSubsystem" -> this.assetName("subsystem", v.getAppSubsystemId());
         default -> "";
      };
   }

   private String assetName(String kind, Long id) {
      if (id == null) {
         return "";
      } else {
         return switch (kind) {
            case "project" -> (String)this.projectAssetRepository.findById(id).map(p -> p.getName() + "（" + p.getCode() + "）").orElse("#" + id);
            case "system" -> (String)this.appSystemRepository.findById(id).map(s -> s.getName() + "（" + s.getCode() + "）").orElse("#" + id);
            case "subsystem" -> (String)this.appSubsystemRepository.findById(id).map(s -> s.getName() + "（" + s.getCode() + "）").orElse("#" + id);
            default -> "";
         };
      }
   }

   private static int[] catalogWidths(List<String> keys) {
      int[] w = new int[keys.size()];

      for (int i = 0; i < keys.size(); i++) {
         String var3 = keys.get(i);

         w[i] = switch (var3) {
            case "seq" -> 1800;
            case "title", "noticeName", "affectedComponent" -> 8000;
            case "docNo", "cveId", "vendorVulnId" -> 4200;
            default -> 3200;
         };
      }

      return w;
   }

   private static int[] hitWidths(List<String> keys) {
      int[] w = new int[keys.size()];

      for (int i = 0; i < keys.size(); i++) {
         String var3 = keys.get(i);

         w[i] = switch (var3) {
            case "seq", "vulnerabilityId" -> 2000;
            case "vulnTitle", "catalogTitle", "location" -> 8000;
            case "project", "appSystem", "appSubsystem" -> 5000;
            default -> 3200;
         };
      }

      return w;
   }

   private static List<String> stringList(Object o) {
      List<String> out = new ArrayList<>();
      if (o instanceof List) {
         for (Object item : (List)o) {
            if (item != null) {
               String s = String.valueOf(item).trim();
               if (!s.isEmpty()) {
                  out.add(s);
               }
            }
         }

         return out;
      } else {
         return out;
      }
   }

   private static Integer intVal(Object o) {
      if (o instanceof Number n) {
         return n.intValue();
      } else if (o == null) {
         return null;
      } else {
         String s = String.valueOf(o).trim();
         if (s.isEmpty()) {
            return null;
         } else {
            try {
               return Integer.parseInt(s);
            } catch (NumberFormatException var3) {
               return null;
            }
         }
      }
   }

   private static LocalDate parseLocalDate(String raw) {
      if (raw != null && !raw.isBlank()) {
         try {
            String v = raw.trim();
            return LocalDate.parse(v.length() > 10 ? v.substring(0, 10) : v);
         } catch (Exception var2) {
            return null;
         }
      } else {
         return null;
      }
   }

   private static String typeLabel(String type) {
      if (type == null) {
         return "-";
      } else {
         return switch (type) {
            case "VULN_LIST" -> "漏洞报告";
            case "WORK_ORDER" -> "整改清单";
            case "SCAN_TASK" -> "扫描报告";
            case "REGULATORY" -> "监管报告";
            case "RISK" -> "风险排查";
            default -> type;
         };
      }
   }

   private static String severityLabel(String code) {
      if (code == null) {
         return "-";
      } else {
         String var1 = code.toUpperCase(Locale.ROOT);

         return switch (var1) {
            case "CRITICAL" -> "超危";
            case "HIGH" -> "高危";
            case "MEDIUM" -> "中危";
            case "LOW" -> "低危";
            case "INFO" -> "信息";
            default -> code;
         };
      }
   }

   private static String dispositionLabel(String code) {
      if (code == null) {
         return "-";
      } else {
         String var1 = code.toUpperCase(Locale.ROOT);

         return switch (var1) {
            case "PENDING" -> "未处置";
            case "IN_PROGRESS" -> "处置中";
            case "FIXED" -> "已修复";
            case "CLOSED" -> "已关闭";
            case "FALSE_POSITIVE" -> "误报";
            case "ACCEPTED" -> "风险接受";
            default -> code;
         };
      }
   }

   private static String ingestLabel(IngestResult r) {
      if (r == null) {
         return "-";
      } else {
         return switch (r) {
            case INSERTED -> "新入库";
            case UPDATED -> "已更新";
            case SKIPPED_EXISTING -> "已存在跳过";
            case REJECTED -> "拒绝";
         };
      }
   }

   private static String formatDt(OffsetDateTime t) {
      return t == null ? "" : DT.format(t.atZoneSameInstant(ZONE));
   }

   private static String nullToEmpty(String s) {
      return s == null ? "" : s;
   }

   private static String nullToDash(String s) {
      return s != null && !s.isBlank() ? s : "-";
   }

   private static String withTimestamp(String title) {
      return withTimestamp(title, OffsetDateTime.now());
   }

   private static String withTimestamp(String title, OffsetDateTime at) {
      String base = title != null && !title.isBlank() ? title.trim() : "报告";
      String ext = "";
      Matcher matcher = Pattern.compile("(?i)\\.(xlsx|docx|pdf|md|zip)$").matcher(base);
      if (matcher.find() && matcher.end() == base.length()) {
         ext = base.substring(matcher.start());
         base = base.substring(0, matcher.start()).trim();
      }

      if (base.isEmpty()) {
         base = "报告";
      }

      if (base.matches(".*-\\d{8}-\\d{6}(-\\d{3})?$")) {
         return base + ext;
      } else {
         OffsetDateTime t = at == null ? OffsetDateTime.now() : at;
         return base + "-" + TITLE_TS.format(t.atZoneSameInstant(ZONE)) + ext;
      }
   }

   private static String sanitizeDownload(String name) {
      String n = name == null ? "report.xlsx" : name.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
      if (n.isEmpty()) {
         n = "report.xlsx";
      }

      if (!n.matches("(?i).+\\.(xlsx|docx|pdf|md|zip)$")) {
         n = n + ".xlsx";
      }

      return n;
   }

   private static Collection<Long> emptySafe(Set<Long> ids) {
      return (Collection<Long>)(ids != null && !ids.isEmpty() ? ids : List.of(-1L));
   }

   private static String str(Object o) {
      if (o == null) {
         return null;
      } else {
         String s = String.valueOf(o).trim();
         return s.isEmpty() ? null : s;
      }
   }

   private static String blankToNull(String v) {
      return v != null && !v.isBlank() ? v.trim() : null;
   }

   private static Long longVal(Object o) {
      if (o instanceof Number n) {
         return n.longValue();
      } else if (o == null) {
         return null;
      } else {
         String s = String.valueOf(o).trim();
         if (s.isEmpty()) {
            return null;
         } else {
            try {
               return Long.parseLong(s);
            } catch (NumberFormatException var3) {
               return null;
            }
         }
      }
   }

   private static Boolean boolVal(Object o) {
      if (o instanceof Boolean b) {
         return b;
      } else if (o == null) {
         return null;
      } else {
         String s = String.valueOf(o).trim();
         if (s.isEmpty()) {
            return null;
         } else if ("true".equalsIgnoreCase(s)) {
            return true;
         } else {
            return "false".equalsIgnoreCase(s) ? false : null;
         }
      }
   }

   private static List<Long> longList(Object o) {
      List<Long> out = new ArrayList<>();
      if (o instanceof List) {
         for (Object item : (List)o) {
            Long id = longVal(item);
            if (id != null) {
               out.add(id);
            }
         }

         return out;
      } else {
         return out;
      }
   }

   private static OffsetDateTime parseDay(String v, boolean startOfDay) {
      if (v == null) {
         return null;
      } else {
         try {
            if (v.length() <= 10) {
               return startOfDay
                  ? LocalDate.parse(v).atStartOfDay(ZONE).toOffsetDateTime()
                  : LocalDate.parse(v).atTime(23, 59, 59).atZone(ZONE).toOffsetDateTime();
            } else {
               return OffsetDateTime.parse(v);
            }
         } catch (Exception var3) {
            return null;
         }
      }
   }

   @Generated
   public ExportReportService(
      final ExportReportRepository repository,
      final RegulatoryVulnRepository regulatoryVulnRepository,
      final RegulatoryVulnHitRepository regulatoryVulnHitRepository,
      final AppSystemRepository appSystemRepository,
      final AppSubsystemRepository appSubsystemRepository,
      final ProjectAssetRepository projectAssetRepository,
      final VulnerabilityRepository vulnerabilityRepository,
      final VulnListLabelService vulnListLabelService,
      final VulnQueryService vulnQueryService,
      final VptModelService vptModelService,
      final ScanFindingRepository scanFindingRepository,
      final ScanTaskRepository scanTaskRepository,
      final SyncJobRepository syncJobRepository,
      final SysUserRepository sysUserRepository,
      final DataScopeService dataScopeService,
      final ScanTaskService scanTaskService,
      final UserPrefService userPrefService,
      final VulnFieldDefService vulnFieldDefService
   ) {
      this.repository = repository;
      this.regulatoryVulnRepository = regulatoryVulnRepository;
      this.regulatoryVulnHitRepository = regulatoryVulnHitRepository;
      this.appSystemRepository = appSystemRepository;
      this.appSubsystemRepository = appSubsystemRepository;
      this.projectAssetRepository = projectAssetRepository;
      this.vulnerabilityRepository = vulnerabilityRepository;
      this.vulnListLabelService = vulnListLabelService;
      this.vulnQueryService = vulnQueryService;
      this.vptModelService = vptModelService;
      this.scanFindingRepository = scanFindingRepository;
      this.scanTaskRepository = scanTaskRepository;
      this.syncJobRepository = syncJobRepository;
      this.sysUserRepository = sysUserRepository;
      this.dataScopeService = dataScopeService;
      this.scanTaskService = scanTaskService;
      this.userPrefService = userPrefService;
      this.vulnFieldDefService = vulnFieldDefService;
   }

   private record ExportCol(String key, String label, int width) {
   }
}
