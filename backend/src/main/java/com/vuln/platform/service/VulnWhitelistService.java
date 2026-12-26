package com.vuln.platform.service;

import com.vuln.platform.domain.AppSubsystem;
import com.vuln.platform.domain.AppSystem;
import com.vuln.platform.domain.ProjectAsset;
import com.vuln.platform.domain.ScopeType;
import com.vuln.platform.domain.SysUser;
import com.vuln.platform.domain.VulnWhitelistAttachment;
import com.vuln.platform.domain.VulnWhitelistRule;
import com.vuln.platform.domain.Vulnerability;
import com.vuln.platform.repository.AppSubsystemRepository;
import com.vuln.platform.repository.AppSystemRepository;
import com.vuln.platform.repository.ProjectAssetRepository;
import com.vuln.platform.repository.VulnWhitelistAttachmentRepository;
import com.vuln.platform.repository.VulnWhitelistRuleRepository;
import com.vuln.platform.repository.VulnerabilityRepository;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;
import lombok.Generated;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class VulnWhitelistService {
   private static final AtomicLong SEQ = new AtomicLong(System.currentTimeMillis() % 100000L);
   private final VulnWhitelistRuleRepository ruleRepository;
   private final VulnWhitelistAttachmentRepository attachmentRepository;
   private final VulnerabilityRepository vulnerabilityRepository;
   private final AppSystemRepository appSystemRepository;
   private final AppSubsystemRepository appSubsystemRepository;
   private final ProjectAssetRepository projectAssetRepository;
   @Value("${vuln.storage.dir:./data}")
   private String storageDir;
   private static final long MAX_ATTACH_BYTES = 20971520L;
   private static final Set<String> ATTACH_EXT = Set.of(
      "pdf", "png", "jpg", "jpeg", "gif", "webp", "doc", "docx", "xls", "xlsx", "txt", "log", "zip", "7z", "rar"
   );

   public Page<VulnWhitelistRule> search(String status, String keyword, Pageable pageable) {
      return this.ruleRepository.search(blankToNull(status), blankToNull(keyword), pageable);
   }

   public VulnWhitelistRule get(Long id) {
      return (VulnWhitelistRule)this.ruleRepository
         .findById(id)
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "whitelist rule not found"));
   }

   @Transactional
   public VulnWhitelistRule createSingleVuln(Long vulnerabilityId, OffsetDateTime expiresAt, String reason, boolean allowPermanent, SysUser actor) {
      return this.createSingleVuln(vulnerabilityId, expiresAt, reason, allowPermanent, actor, null, null, null);
   }

   @Transactional
   public VulnWhitelistRule createSingleVuln(
      Long vulnerabilityId,
      OffsetDateTime expiresAt,
      String reason,
      boolean allowPermanent,
      SysUser actor,
      ScopeType preferredScopeType,
      Long preferredSystemId,
      Long preferredSubsystemId
   ) {
      if (reason == null || reason.isBlank()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "reason required");
      } else if (expiresAt == null && !allowPermanent) {
         throw new ResponseStatusException(HttpStatus.FORBIDDEN, "permanent whitelist requires permission");
      } else {
         Vulnerability v = (Vulnerability)this.vulnerabilityRepository
            .findById(vulnerabilityId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "vulnerability not found"));
         if (v.getDeletedAt() != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "vulnerability deleted");
         } else {
            Long projectId = v.getProjectAssetId();
            Long systemId = v.getAppSystemId();
            Long subsystemId = v.getAppSubsystemId();
            ScopeType scopeType;
            if (preferredScopeType != null) {
               scopeType = preferredScopeType;
               if (preferredScopeType == ScopeType.APP_SUBSYSTEM) {
                  if (preferredSubsystemId == null) {
                     throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择系统模块");
                  }

                  if (v.getAppSubsystemId() == null || !preferredSubsystemId.equals(v.getAppSubsystemId())) {
                     throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "所选漏洞不在该系统模块范围内");
                  }

                  subsystemId = preferredSubsystemId;
                  systemId = this.appSubsystemRepository.findById(preferredSubsystemId).map(AppSubsystem::getAppSystemId).orElse(v.getAppSystemId());
                  projectId = null;
               } else {
                  if (preferredScopeType != ScopeType.APP_SYSTEM) {
                     throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "单条加白仅支持应用系统或系统模块范围");
                  }

                  if (preferredSystemId == null) {
                     throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择应用系统");
                  }

                  if (v.getAppSystemId() == null || !preferredSystemId.equals(v.getAppSystemId())) {
                     throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "所选漏洞不在该应用系统范围内");
                  }

                  systemId = preferredSystemId;
                  subsystemId = null;
                  projectId = null;
               }
            } else if (subsystemId != null) {
               scopeType = ScopeType.APP_SUBSYSTEM;
            } else if (systemId != null) {
               scopeType = ScopeType.APP_SYSTEM;
            } else if (projectId != null) {
               scopeType = ScopeType.PROJECT;
            } else {
               scopeType = ScopeType.APP_SUBSYSTEM;
            }

            OffsetDateTime now = OffsetDateTime.now();
            VulnWhitelistRule rule = new VulnWhitelistRule();
            rule.setRuleNo(this.nextRuleNo(now));
            rule.setTitle(v.getTitle() != null && !v.getTitle().isBlank() ? "单条加白 · " + truncate(v.getTitle(), 80) : "单条加白 #" + vulnerabilityId);
            rule.setScopeType(scopeType);
            rule.setScopeProjectId(projectId);
            rule.setScopeAppSystemId(systemId);
            rule.setScopeAppSubsystemId(subsystemId);
            rule.setMatchType("SINGLE_VULN");
            rule.setMatchVulnerabilityId(vulnerabilityId);
            rule.setExpiresAt(expiresAt);
            rule.setReason(reason.trim());
            rule.setStatus("ACTIVE");
            rule.setCreatedBy(actor != null ? actor.getId() : null);
            rule.setCreatedAt(now);
            rule = (VulnWhitelistRule)this.ruleRepository.save(rule);
            this.applyRuleToVuln(v, rule);
            return rule;
         }
      }
   }

   private static String truncate(String s, int max) {
      if (s == null) {
         return null;
      } else {
         return s.length() <= max ? s : s.substring(0, max) + "…";
      }
   }

   @Transactional
   public List<VulnWhitelistRule> createRulesForSystems(
      List<Long> systemIds,
      String matchType,
      String matchCve,
      String matchVendorVulnId,
      String matchFingerprint,
      String matchVulnType,
      String matchToolInstanceId,
      Long matchVulnerabilityId,
      OffsetDateTime expiresAt,
      String reason,
      String title,
      boolean allowPermanent,
      SysUser actor
   ) {
      if (systemIds != null && !systemIds.isEmpty()) {
         List<Long> distinct = systemIds.stream().filter(Objects::nonNull).distinct().toList();
         if (distinct.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请至少选择一个应用系统");
         } else {
            List<VulnWhitelistRule> created = new ArrayList<>();

            for (Long sid : distinct) {
               if (!this.appSystemRepository.existsById(sid)) {
                  throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "应用系统不存在: " + sid);
               }

               created.add(
                  this.createRule(
                     ScopeType.APP_SYSTEM,
                     null,
                     sid,
                     null,
                     matchType,
                     matchCve,
                     matchVendorVulnId,
                     matchFingerprint,
                     matchVulnType,
                     matchToolInstanceId,
                     matchVulnerabilityId,
                     expiresAt,
                     reason,
                     title,
                     allowPermanent,
                     actor
                  )
               );
            }

            return created;
         }
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请至少选择一个应用系统");
      }
   }

   @Transactional
   public List<VulnWhitelistRule> createSingleVulnsBatch(
      List<Long> vulnerabilityIds,
      OffsetDateTime expiresAt,
      String reason,
      boolean allowPermanent,
      SysUser actor,
      ScopeType scopeType,
      List<Long> systemIds,
      List<Long> subsystemIds
   ) {
      if (vulnerabilityIds != null && !vulnerabilityIds.isEmpty()) {
         if (scopeType == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "scopeType required");
         } else {
            List<Long> vulnIds = vulnerabilityIds.stream().filter(Objects::nonNull).distinct().toList();
            Set<Long> systemSet = systemIds == null
               ? Set.of()
               : systemIds.stream().filter(Objects::nonNull).collect(Collectors.toCollection(LinkedHashSet::new));
            Set<Long> subsystemSet = subsystemIds == null
               ? Set.of()
               : subsystemIds.stream().filter(Objects::nonNull).collect(Collectors.toCollection(LinkedHashSet::new));
            if (scopeType == ScopeType.APP_SYSTEM && systemSet.isEmpty()) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请至少选择一个应用系统");
            } else if (scopeType == ScopeType.APP_SUBSYSTEM && subsystemSet.isEmpty()) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请至少选择一个系统模块");
            } else {
               List<VulnWhitelistRule> created = new ArrayList<>();

               for (Long vid : vulnIds) {
                  Vulnerability v = (Vulnerability)this.vulnerabilityRepository
                     .findById(vid)
                     .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "vulnerability not found: " + vid));
                  if (scopeType == ScopeType.APP_SYSTEM) {
                     if (v.getAppSystemId() == null || !systemSet.contains(v.getAppSystemId())) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "漏洞 #" + vid + " 不在所选应用系统范围内");
                     }

                     created.add(this.createSingleVuln(vid, expiresAt, reason, allowPermanent, actor, ScopeType.APP_SYSTEM, v.getAppSystemId(), null));
                  } else {
                     if (scopeType != ScopeType.APP_SUBSYSTEM) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "单条加白仅支持应用系统或系统模块范围");
                     }

                     if (v.getAppSubsystemId() == null || !subsystemSet.contains(v.getAppSubsystemId())) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "漏洞 #" + vid + " 不在所选系统模块范围内");
                     }

                     created.add(this.createSingleVuln(vid, expiresAt, reason, allowPermanent, actor, ScopeType.APP_SUBSYSTEM, null, v.getAppSubsystemId()));
                  }
               }

               return created;
            }
         }
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请至少选择一个漏洞");
      }
   }

   @Transactional
   public List<VulnWhitelistRule> createRulesForSubsystems(
      List<Long> subsystemIds,
      String matchType,
      String matchCve,
      String matchVendorVulnId,
      String matchFingerprint,
      String matchVulnType,
      String matchToolInstanceId,
      Long matchVulnerabilityId,
      OffsetDateTime expiresAt,
      String reason,
      String title,
      boolean allowPermanent,
      SysUser actor
   ) {
      if (subsystemIds != null && !subsystemIds.isEmpty()) {
         List<Long> distinct = subsystemIds.stream().filter(Objects::nonNull).distinct().toList();
         if (distinct.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请至少选择一个系统模块");
         } else {
            List<VulnWhitelistRule> created = new ArrayList<>();

            for (Long sid : distinct) {
               AppSubsystem sub = (AppSubsystem)this.appSubsystemRepository
                  .findById(sid)
                  .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "系统模块不存在: " + sid));
               created.add(
                  this.createRule(
                     ScopeType.APP_SUBSYSTEM,
                     null,
                     sub.getAppSystemId(),
                     sid,
                     matchType,
                     matchCve,
                     matchVendorVulnId,
                     matchFingerprint,
                     matchVulnType,
                     matchToolInstanceId,
                     matchVulnerabilityId,
                     expiresAt,
                     reason,
                     title,
                     allowPermanent,
                     actor
                  )
               );
            }

            return created;
         }
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请至少选择一个系统模块");
      }
   }

   @Transactional
   public VulnWhitelistRule createRule(
      ScopeType scopeType,
      Long scopeProjectId,
      Long scopeAppSystemId,
      Long scopeAppSubsystemId,
      String matchType,
      String matchCve,
      String matchVendorVulnId,
      String matchFingerprint,
      String matchVulnType,
      String matchToolInstanceId,
      Long matchVulnerabilityId,
      OffsetDateTime expiresAt,
      String reason,
      String title,
      boolean allowPermanent,
      SysUser actor
   ) {
      if (reason == null || reason.isBlank()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "reason required");
      } else if (expiresAt == null && !allowPermanent) {
         throw new ResponseStatusException(HttpStatus.FORBIDDEN, "permanent whitelist requires permission");
      } else if (scopeType == null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "scopeType required");
      } else if (scopeType == ScopeType.APP_SUBSYSTEM && scopeAppSubsystemId == null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择系统模块");
      } else if (scopeType == ScopeType.APP_SYSTEM && scopeAppSystemId == null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择应用系统");
      } else if (scopeType == ScopeType.PROJECT && scopeProjectId == null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择项目");
      } else {
         String mt = matchType == null ? "" : matchType.trim().toUpperCase();
         if (mt.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "matchType required");
         } else {
            OffsetDateTime now = OffsetDateTime.now();
            VulnWhitelistRule rule = new VulnWhitelistRule();
            rule.setRuleNo(this.nextRuleNo(now));
            rule.setTitle(title != null && !title.isBlank() ? title.trim() : mt);
            rule.setScopeType(scopeType);
            rule.setScopeProjectId(scopeProjectId);
            rule.setScopeAppSystemId(scopeAppSystemId);
            rule.setScopeAppSubsystemId(scopeAppSubsystemId);
            rule.setMatchType(mt);
            rule.setMatchCve(blankToNull(matchCve));
            rule.setMatchVendorVulnId(blankToNull(matchVendorVulnId));
            rule.setMatchFingerprint(blankToNull(matchFingerprint));
            rule.setMatchVulnType(blankToNull(matchVulnType));
            rule.setMatchToolInstanceId(blankToNull(matchToolInstanceId));
            rule.setMatchVulnerabilityId(matchVulnerabilityId);
            rule.setExpiresAt(expiresAt);
            rule.setReason(reason.trim());
            rule.setStatus("ACTIVE");
            rule.setCreatedBy(actor != null ? actor.getId() : null);
            rule.setCreatedAt(now);
            rule = (VulnWhitelistRule)this.ruleRepository.save(rule);
            this.reevaluateAffectedByRule(rule);
            return rule;
         }
      }
   }

   @Transactional
   public VulnWhitelistRule update(Long id, OffsetDateTime expiresAt, String reason, boolean allowPermanent, SysUser actor) {
      VulnWhitelistRule rule = this.get(id);
      if (!"ACTIVE".equalsIgnoreCase(rule.getStatus())) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "rule not active");
      } else if (expiresAt == null && rule.getExpiresAt() != null && !allowPermanent) {
         throw new ResponseStatusException(HttpStatus.FORBIDDEN, "permanent whitelist requires permission");
      } else {
         if (expiresAt != null || allowPermanent) {
            rule.setExpiresAt(expiresAt);
         }

         if (reason != null && !reason.isBlank()) {
            rule.setReason(reason.trim());
         }

         rule = (VulnWhitelistRule)this.ruleRepository.save(rule);
         this.reevaluateAffectedByRule(rule);
         return rule;
      }
   }

   @Transactional
   public VulnWhitelistRule revoke(Long id, SysUser actor) {
      VulnWhitelistRule rule = this.get(id);
      rule.setStatus("REVOKED");
      rule.setRevokedAt(OffsetDateTime.now());
      rule.setRevokedBy(actor != null ? actor.getId() : null);
      this.ruleRepository.save(rule);
      this.clearRuleFromVulns(rule.getId());
      return rule;
   }

   @Transactional
   public int expireDueRules() {
      List<VulnWhitelistRule> due = this.ruleRepository.findExpiredActive(OffsetDateTime.now());
      int n = 0;

      for (VulnWhitelistRule rule : due) {
         rule.setStatus("EXPIRED");
         this.ruleRepository.save(rule);
         this.clearRuleFromVulns(rule.getId());
         n++;
      }

      return n;
   }

   @Transactional
   public void evaluateAndApply(Vulnerability v) {
      if (v != null && v.getId() != null && v.getDeletedAt() == null) {
         OffsetDateTime now = OffsetDateTime.now();

         for (VulnWhitelistRule rule : this.ruleRepository
            .findCandidateActiveRules(
               now,
               v.getId(),
               v.getCveId() == null ? "" : v.getCveId(),
               v.getVendorVulnId() == null ? "" : v.getVendorVulnId(),
               v.getFingerprint() == null ? "" : v.getFingerprint()
            )) {
            if (this.matchesScope(rule, v) && this.matchesTool(rule, v)) {
               this.applyRuleToVuln(v, rule);
               return;
            }
         }

         if (v.isWhitelisted() && v.getWhitelistRuleId() != null) {
            this.ruleRepository.findById(v.getWhitelistRuleId()).ifPresentOrElse(r -> {
               if (!"ACTIVE".equalsIgnoreCase(r.getStatus()) || r.getExpiresAt() != null && !r.getExpiresAt().isAfter(now)) {
                  this.clearWhitelistMark(v);
               }
            }, () -> this.clearWhitelistMark(v));
         }
      }
   }

   private void reevaluateAffectedByRule(VulnWhitelistRule rule) {
      if ("SINGLE_VULN".equalsIgnoreCase(rule.getMatchType()) && rule.getMatchVulnerabilityId() != null) {
         this.vulnerabilityRepository.findById(rule.getMatchVulnerabilityId()).ifPresent(vx -> {
            if (vx.getDeletedAt() == null && this.matchesScope(rule, vx)) {
               this.applyRuleToVuln(vx, rule);
            }
         });
      } else {
         if ("CVE".equalsIgnoreCase(rule.getMatchType()) && rule.getMatchCve() != null) {
            for (Vulnerability v : this.vulnerabilityRepository.findByCveIdIgnoreCaseAndDeletedAtIsNull(rule.getMatchCve())) {
               if (this.matchesScope(rule, v) && this.matchesTool(rule, v)) {
                  this.applyRuleToVuln(v, rule);
               }
            }
         } else if ("VENDOR_VULN_ID".equalsIgnoreCase(rule.getMatchType()) && rule.getMatchVendorVulnId() != null) {
            for (Vulnerability vx : this.vulnerabilityRepository.findByVendorVulnIdIgnoreCaseAndDeletedAtIsNull(rule.getMatchVendorVulnId())) {
               if (this.matchesScope(rule, vx) && this.matchesTool(rule, vx)) {
                  this.applyRuleToVuln(vx, rule);
               }
            }
         }
      }
   }

   private void applyRuleToVuln(Vulnerability v, VulnWhitelistRule rule) {
      v.setWhitelisted(true);
      v.setWhitelistRuleId(rule.getId());
      v.setWhitelistExpiresAt(rule.getExpiresAt());
      this.vulnerabilityRepository.save(v);
   }

   private void clearRuleFromVulns(Long ruleId) {
      for (Vulnerability v : this.vulnerabilityRepository.findByWhitelistRuleId(ruleId)) {
         this.clearWhitelistMark(v);
         this.evaluateAndApply(v);
      }
   }

   private void clearWhitelistMark(Vulnerability v) {
      v.setWhitelisted(false);
      v.setWhitelistRuleId(null);
      v.setWhitelistExpiresAt(null);
      this.vulnerabilityRepository.save(v);
   }

   private boolean matchesScope(VulnWhitelistRule rule, Vulnerability v) {
      return switch (rule.getScopeType()) {
         case PROJECT -> rule.getScopeProjectId() != null && rule.getScopeProjectId().equals(v.getProjectAssetId());
         case APP_SYSTEM -> rule.getScopeAppSystemId() != null && rule.getScopeAppSystemId().equals(v.getAppSystemId());
         case APP_SUBSYSTEM -> rule.getScopeAppSubsystemId() != null && rule.getScopeAppSubsystemId().equals(v.getAppSubsystemId());
      };
   }

   private boolean matchesTool(VulnWhitelistRule rule, Vulnerability v) {
      return rule.getMatchToolInstanceId() != null && !rule.getMatchToolInstanceId().isBlank()
         ? rule.getMatchToolInstanceId().equals(v.getToolInstanceId())
         : true;
   }

   private String nextRuleNo(OffsetDateTime now) {
      String day = now.toLocalDate().format(DateTimeFormatter.BASIC_ISO_DATE);
      return "WL-" + day + "-" + String.format("%06d", SEQ.incrementAndGet() % 1000000L);
   }

   public Map<String, Object> toView(VulnWhitelistRule r) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", r.getId());
      m.put("ruleNo", r.getRuleNo());
      m.put("title", r.getTitle());
      m.put("scopeType", r.getScopeType() != null ? r.getScopeType().name() : null);
      m.put("scopeProjectId", r.getScopeProjectId());
      m.put("scopeAppSystemId", r.getScopeAppSystemId());
      m.put("scopeAppSubsystemId", r.getScopeAppSubsystemId());
      m.put("scopeName", this.resolveScopeName(r));
      m.put("matchType", r.getMatchType());
      m.put("matchCve", r.getMatchCve());
      m.put("matchVendorVulnId", r.getMatchVendorVulnId());
      m.put("matchFingerprint", r.getMatchFingerprint());
      m.put("matchVulnType", r.getMatchVulnType());
      m.put("matchToolInstanceId", r.getMatchToolInstanceId());
      m.put("matchVulnerabilityId", r.getMatchVulnerabilityId());
      m.put("matchVuln", this.resolveMatchVulnSummary(r));
      m.put("expiresAt", r.getExpiresAt());
      m.put("reason", r.getReason());
      m.put("attachmentCount", r.getAttachmentCount());
      m.put("attachments", this.attachmentViews(r.getId()));
      m.put("status", r.getStatus());
      m.put("createdBy", r.getCreatedBy());
      m.put("createdAt", r.getCreatedAt());
      m.put("revokedAt", r.getRevokedAt());
      return m;
   }

   private String resolveScopeName(VulnWhitelistRule r) {
      if (r.getScopeType() == null) {
         return null;
      } else {
         return switch (r.getScopeType()) {
            case PROJECT -> r.getScopeProjectId() == null
               ? null
               : (String)this.projectAssetRepository.findById(r.getScopeProjectId()).map(ProjectAsset::getName).orElse("#" + r.getScopeProjectId());
            case APP_SYSTEM -> r.getScopeAppSystemId() == null
               ? null
               : (String)this.appSystemRepository.findById(r.getScopeAppSystemId()).map(AppSystem::getName).orElse("#" + r.getScopeAppSystemId());
            case APP_SUBSYSTEM -> r.getScopeAppSubsystemId() == null
               ? null
               : (String)this.appSubsystemRepository.findById(r.getScopeAppSubsystemId()).map(AppSubsystem::getName).orElse("#" + r.getScopeAppSubsystemId());
         };
      }
   }

   private Map<String, Object> resolveMatchVulnSummary(VulnWhitelistRule r) {
      return "SINGLE_VULN".equalsIgnoreCase(r.getMatchType()) && r.getMatchVulnerabilityId() != null
         ? this.vulnerabilityRepository.findById(r.getMatchVulnerabilityId()).map(this::toVulnSummary).orElse(null)
         : null;
   }

   private Map<String, Object> toVulnSummary(Vulnerability v) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", v.getId());
      m.put("title", v.getTitle());
      m.put("severityLevel", v.getSeverityLevel());
      m.put("dispositionStatus", v.getDispositionStatus());
      m.put("vendorVulnId", v.getVendorVulnId());
      m.put("cveId", v.getCveId());
      m.put("location", v.getLocation());
      m.put("vulnType", v.getVulnType());
      m.put("appSystemId", v.getAppSystemId());
      m.put("appSubsystemId", v.getAppSubsystemId());
      return m;
   }

   private static String blankToNull(String s) {
      return s != null && !s.isBlank() ? s.trim() : null;
   }

   public List<Map<String, Object>> attachmentViews(Long ruleId) {
      List<Map<String, Object>> rows = new ArrayList<>();

      for (VulnWhitelistAttachment a : this.attachmentRepository.findByWhitelistRuleIdOrderByIdAsc(ruleId)) {
         Map<String, Object> row = new LinkedHashMap<>();
         row.put("id", a.getId());
         row.put("fileName", a.getFileName());
         row.put("fileSize", a.getFileSize());
         row.put("uploadedBy", a.getUploadedBy());
         row.put("uploadedAt", a.getUploadedAt());
         rows.add(row);
      }

      return rows;
   }

   @Transactional
   public Map<String, Object> uploadAttachment(Long ruleId, MultipartFile file, SysUser user) {
      VulnWhitelistRule rule = this.get(ruleId);
      if (!"ACTIVE".equalsIgnoreCase(rule.getStatus())) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "只有生效中的规则可以上传证明材料");
      } else if (file != null && !file.isEmpty()) {
         if (file.getSize() > 20971520L) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "单个证明材料不超过 20MB");
         } else {
            String original = file.getOriginalFilename() == null ? "file" : Path.of(file.getOriginalFilename()).getFileName().toString();
            String ext = "";
            int dot = original.lastIndexOf(46);
            if (dot >= 0 && dot < original.length() - 1) {
               ext = original.substring(dot + 1).toLowerCase(Locale.ROOT);
            }

            if (!ext.isBlank() && ATTACH_EXT.contains(ext)) {
               String stored = UUID.randomUUID().toString().replace("-", "") + "." + ext;
               Path dir = this.attachDir(ruleId);

               try {
                  Files.createDirectories(dir);
                  Path target = dir.resolve(stored).normalize();
                  if (!target.startsWith(dir)) {
                     throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "文件路径非法");
                  }

                  try (InputStream in = file.getInputStream()) {
                     Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
                  }
               } catch (IOException var16) {
                  throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "保存证明材料失败");
               }

               VulnWhitelistAttachment a = new VulnWhitelistAttachment();
               a.setWhitelistRuleId(ruleId);
               a.setFileName(original);
               a.setFileSize(file.getSize());
               a.setContentType(file.getContentType());
               a.setStorageKey(stored);
               a.setUploadedBy(user.getId());
               a.setUploadedAt(OffsetDateTime.now());
               this.attachmentRepository.save(a);
               this.refreshAttachmentCount(rule);
               Map<String, Object> view = new LinkedHashMap<>();
               view.put("id", a.getId());
               view.put("fileName", a.getFileName());
               view.put("fileSize", a.getFileSize());
               view.put("uploadedBy", a.getUploadedBy());
               view.put("uploadedAt", a.getUploadedAt());
               return view;
            } else {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不支持的文件类型");
            }
         }
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择文件");
      }
   }

   public VulnWhitelistAttachment requireAttachment(Long ruleId, Long attachmentId) {
      VulnWhitelistAttachment a = (VulnWhitelistAttachment)this.attachmentRepository
         .findById(attachmentId)
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "证明材料不存在"));
      if (!ruleId.equals(a.getWhitelistRuleId())) {
         throw new ResponseStatusException(HttpStatus.NOT_FOUND, "证明材料不存在");
      } else {
         return a;
      }
   }

   public byte[] readAttachment(Long ruleId, Long attachmentId) {
      VulnWhitelistAttachment a = this.requireAttachment(ruleId, attachmentId);
      Path dir = this.attachDir(ruleId);
      Path file = dir.resolve(a.getStorageKey()).normalize();
      if (file.startsWith(dir) && Files.isRegularFile(file)) {
         try {
            return Files.readAllBytes(file);
         } catch (IOException var7) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "读取证明材料失败");
         }
      } else {
         throw new ResponseStatusException(HttpStatus.NOT_FOUND, "证明材料文件缺失");
      }
   }

   @Transactional
   public void deleteAttachment(Long ruleId, Long attachmentId, SysUser user, boolean manage) {
      VulnWhitelistRule rule = this.get(ruleId);
      if (!"ACTIVE".equalsIgnoreCase(rule.getStatus())) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "只有生效中的规则可以删除证明材料");
      } else {
         VulnWhitelistAttachment a = this.requireAttachment(ruleId, attachmentId);
         if (!manage && !Objects.equals(a.getUploadedBy(), user.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "只能删除自己上传的证明材料");
         } else {
            Path dir = this.attachDir(ruleId);
            Path file = dir.resolve(a.getStorageKey()).normalize();
            if (file.startsWith(dir)) {
               try {
                  Files.deleteIfExists(file);
               } catch (IOException var10) {
               }
            }

            this.attachmentRepository.delete(a);
            this.refreshAttachmentCount(rule);
         }
      }
   }

   private void refreshAttachmentCount(VulnWhitelistRule rule) {
      rule.setAttachmentCount((int)this.attachmentRepository.countByWhitelistRuleId(rule.getId()));
      this.ruleRepository.save(rule);
   }

   private Path attachDir(Long ruleId) {
      return Path.of(this.storageDir).toAbsolutePath().normalize().resolve("whitelist-attachments").resolve(String.valueOf(ruleId));
   }

   @Generated
   public VulnWhitelistService(
      final VulnWhitelistRuleRepository ruleRepository,
      final VulnWhitelistAttachmentRepository attachmentRepository,
      final VulnerabilityRepository vulnerabilityRepository,
      final AppSystemRepository appSystemRepository,
      final AppSubsystemRepository appSubsystemRepository,
      final ProjectAssetRepository projectAssetRepository
   ) {
      this.ruleRepository = ruleRepository;
      this.attachmentRepository = attachmentRepository;
      this.vulnerabilityRepository = vulnerabilityRepository;
      this.appSystemRepository = appSystemRepository;
      this.appSubsystemRepository = appSubsystemRepository;
      this.projectAssetRepository = projectAssetRepository;
   }
}
