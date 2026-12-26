package com.vuln.platform.service;

import com.vuln.platform.domain.AppSubsystem;
import com.vuln.platform.domain.AppSystem;
import com.vuln.platform.domain.ScopeType;
import com.vuln.platform.domain.SysUser;
import com.vuln.platform.domain.VulnBaseline;
import com.vuln.platform.domain.VulnBaselineItem;
import com.vuln.platform.domain.Vulnerability;
import com.vuln.platform.repository.AppSubsystemRepository;
import com.vuln.platform.repository.AppSystemRepository;
import com.vuln.platform.repository.SysUserRepository;
import com.vuln.platform.repository.VulnBaselineItemRepository;
import com.vuln.platform.repository.VulnBaselineRepository;
import com.vuln.platform.repository.VulnerabilityRepository;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import lombok.Generated;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class VulnBaselineService {
   private final VulnBaselineRepository baselineRepository;
   private final VulnBaselineItemRepository itemRepository;
   private final VulnerabilityRepository vulnerabilityRepository;
   private final AppSystemRepository appSystemRepository;
   private final AppSubsystemRepository appSubsystemRepository;
   private final SysUserRepository sysUserRepository;

   public Page<VulnBaseline> search(String status, ScopeType scopeType, Long scopeId, String keyword, Pageable pageable) {
      return this.baselineRepository.search(blankToNull(status), scopeType, scopeId, blankToNull(keyword), pageable);
   }

   public VulnBaseline get(Long id) {
      return (VulnBaseline)this.baselineRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "baseline not found"));
   }

   @Transactional
   public VulnBaseline create(String name, ScopeType scopeType, Long scopeId, String description, Long sourceScanTaskId, SysUser actor) {
      if (name == null || name.isBlank()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "name required");
      } else if (scopeType == null || scopeId == null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "scope required");
      } else if (scopeType == ScopeType.PROJECT) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "基线仅支持应用系统或系统模块");
      } else {
         OffsetDateTime now = OffsetDateTime.now();
         VulnBaseline b = new VulnBaseline();
         b.setName(name.trim());
         b.setScopeType(scopeType);
         b.setScopeId(scopeId);
         b.setStatus("ACTIVE");
         b.setDescription(description);
         b.setSourceScanTaskId(sourceScanTaskId);
         b.setCreatedBy(actor != null ? actor.getId() : null);
         b.setCreatedAt(now);
         b.setUpdatedAt(now);
         return (VulnBaseline)this.baselineRepository.save(b);
      }
   }

   @Transactional
   public VulnBaseline update(Long id, String name, String description, ScopeType scopeType, Long scopeId, String status, SysUser actor) {
      VulnBaseline b = this.get(id);
      String prevStatus = b.getStatus();
      if (name != null && !name.isBlank()) {
         b.setName(name.trim());
      }

      if (description != null) {
         b.setDescription(description);
      }

      if (scopeType != null || scopeId != null) {
         ScopeType st = scopeType != null ? scopeType : b.getScopeType();
         Long sid = scopeId != null ? scopeId : b.getScopeId();
         if (st == ScopeType.PROJECT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "基线仅支持应用系统或系统模块");
         }

         if (st == null || sid == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "scope required");
         }

         b.setScopeType(st);
         b.setScopeId(sid);
      }

      if (status != null && !status.isBlank()) {
         String stx = status.trim().toUpperCase(Locale.ROOT);
         if (!Set.of("ACTIVE", "DISABLED").contains(stx)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid status");
         }

         b.setStatus(stx);
      }

      b.setUpdatedAt(OffsetDateTime.now());
      b = (VulnBaseline)this.baselineRepository.save(b);
      if (status != null && !status.isBlank() && !Objects.equals(prevStatus, b.getStatus())) {
         this.refreshMembersFlags(id);
      }

      return b;
   }

   private void refreshMembersFlags(Long baselineId) {
      for (VulnBaselineItem item : this.itemRepository.findByBaselineIdAndItemStatus(baselineId, "ACTIVE")) {
         this.refreshInBaselineFlag(item.getVulnerabilityId());
      }
   }

   @Transactional
   public void delete(Long id) {
      VulnBaseline b = this.get(id);
      List<VulnBaselineItem> all = this.itemRepository.findByBaselineId(id);
      Set<Long> vulnIds = new HashSet<>();

      for (VulnBaselineItem item : all) {
         vulnIds.add(item.getVulnerabilityId());
      }

      this.itemRepository.deleteAll(all);
      this.baselineRepository.delete(b);

      for (Long vid : vulnIds) {
         this.refreshInBaselineFlag(vid);
      }
   }

   public Page<VulnBaselineItem> listItems(Long baselineId, Pageable pageable) {
      this.get(baselineId);
      return this.itemRepository.findByBaselineIdAndItemStatusOrderByIdDesc(baselineId, "ACTIVE", pageable);
   }

   @Transactional
   public VulnBaselineItem addItem(Long baselineId, Long vulnerabilityId, LocalDate planFixAt, String planNote, SysUser actor) {
      VulnBaseline b = this.get(baselineId);
      if (!"ACTIVE".equalsIgnoreCase(b.getStatus())) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "失效基线不可加入成员，请先改为生效中");
      } else {
         Vulnerability v = (Vulnerability)this.vulnerabilityRepository
            .findById(vulnerabilityId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "vulnerability not found"));
         if (v.getDeletedAt() != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "vulnerability deleted");
         } else {
            Optional<VulnBaselineItem> existing = this.itemRepository.findByBaselineIdAndVulnerabilityId(baselineId, vulnerabilityId);
            OffsetDateTime now = OffsetDateTime.now();
            VulnBaselineItem item;
            if (existing.isPresent()) {
               item = existing.get();
               item.setItemStatus("ACTIVE");
               item.setRemovedAt(null);
               item.setJoinedAt(now);
            } else {
               item = new VulnBaselineItem();
               item.setBaselineId(baselineId);
               item.setVulnerabilityId(vulnerabilityId);
               item.setJoinedAt(now);
               item.setItemStatus("ACTIVE");
            }

            item.setPlanFixAt(planFixAt);
            item.setPlanNote(planNote);
            item.setUpdatedBy(actor != null ? actor.getId() : null);
            item = (VulnBaselineItem)this.itemRepository.save(item);
            v.setInBaseline(true);
            this.vulnerabilityRepository.save(v);
            return item;
         }
      }
   }

   @Transactional
   public Map<String, Object> addItemsBatch(Long baselineId, List<Long> vulnerabilityIds, LocalDate planFixAt, String planNote, SysUser actor) {
      int added = 0;
      int skipped = 0;

      for (Long vid : vulnerabilityIds) {
         if (vid == null) {
            skipped++;
         } else {
            try {
               this.addItem(baselineId, vid, planFixAt, planNote, actor);
               added++;
            } catch (ResponseStatusException var11) {
               skipped++;
            }
         }
      }

      Map<String, Object> m = new LinkedHashMap<>();
      m.put("added", added);
      m.put("skipped", skipped);
      return m;
   }

   @Transactional
   public VulnBaselineItem updateItem(Long baselineId, Long vulnerabilityId, LocalDate planFixAt, String planNote, SysUser actor) {
      VulnBaselineItem item = this.itemRepository
         .findByBaselineIdAndVulnerabilityId(baselineId, vulnerabilityId)
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "baseline item not found"));
      if (!"ACTIVE".equalsIgnoreCase(item.getItemStatus())) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "item not active");
      } else {
         if (planFixAt != null) {
            item.setPlanFixAt(planFixAt);
         }

         if (planNote != null) {
            item.setPlanNote(planNote);
         }

         item.setUpdatedBy(actor != null ? actor.getId() : null);
         return (VulnBaselineItem)this.itemRepository.save(item);
      }
   }

   @Transactional
   public void removeItem(Long baselineId, Long vulnerabilityId, SysUser actor) {
      VulnBaselineItem item = this.itemRepository
         .findByBaselineIdAndVulnerabilityId(baselineId, vulnerabilityId)
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "baseline item not found"));
      item.setItemStatus("REMOVED");
      item.setRemovedAt(OffsetDateTime.now());
      item.setUpdatedBy(actor != null ? actor.getId() : null);
      this.itemRepository.save(item);
      this.refreshInBaselineFlag(vulnerabilityId);
   }

   @Transactional
   public void removeFromAllBaselines(Long vulnerabilityId, SysUser actor) {
      List<VulnBaselineItem> items = this.itemRepository.findActiveMemberships(vulnerabilityId);
      OffsetDateTime now = OffsetDateTime.now();

      for (VulnBaselineItem item : items) {
         item.setItemStatus("REMOVED");
         item.setRemovedAt(now);
         item.setUpdatedBy(actor != null ? actor.getId() : null);
         this.itemRepository.save(item);
      }

      this.refreshInBaselineFlag(vulnerabilityId);
   }

   @Transactional
   public void refreshInBaselineFlag(Long vulnerabilityId) {
      this.vulnerabilityRepository.findById(vulnerabilityId).ifPresent(v -> {
         long n = this.itemRepository.countActiveMembership(vulnerabilityId);
         v.setInBaseline(n > 0L);
         this.vulnerabilityRepository.save(v);
      });
   }

   public Map<String, Object> toView(VulnBaseline b) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", b.getId());
      m.put("name", b.getName());
      m.put("scopeType", b.getScopeType() != null ? b.getScopeType().name() : null);
      m.put("scopeId", b.getScopeId());
      m.put("scopeName", this.resolveScopeName(b.getScopeType(), b.getScopeId()));
      m.put("status", b.getStatus());
      m.put("description", b.getDescription());
      m.put("sourceScanTaskId", b.getSourceScanTaskId());
      m.put("createdBy", b.getCreatedBy());
      m.put("createdByName", this.resolveUserName(b.getCreatedBy()));
      m.put("createdAt", b.getCreatedAt());
      m.put("updatedAt", b.getUpdatedAt());
      m.put("activeItemCount", this.itemRepository.findByBaselineIdAndItemStatus(b.getId(), "ACTIVE").size());
      return m;
   }

   private String resolveUserName(Long userId) {
      return userId == null ? null : this.sysUserRepository.findById(userId).map(u -> {
         String dn = u.getDisplayName();
         return dn != null && !dn.isBlank() ? dn : u.getUsername();
      }).orElse(null);
   }

   private String resolveScopeName(ScopeType scopeType, Long scopeId) {
      if (scopeType != null && scopeId != null) {
         return switch (scopeType) {
            case APP_SYSTEM -> (String)this.appSystemRepository.findById(scopeId).map(AppSystem::getName).orElse("#" + scopeId);
            case APP_SUBSYSTEM -> (String)this.appSubsystemRepository.findById(scopeId).map(AppSubsystem::getName).orElse("#" + scopeId);
            case PROJECT -> "#" + scopeId;
         };
      } else {
         return null;
      }
   }

   public Map<String, Object> toItemView(VulnBaselineItem item, Vulnerability v) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", item.getId());
      m.put("baselineId", item.getBaselineId());
      m.put("vulnerabilityId", item.getVulnerabilityId());
      m.put("planFixAt", item.getPlanFixAt());
      m.put("planNote", item.getPlanNote());
      m.put("itemStatus", item.getItemStatus());
      m.put("joinedAt", item.getJoinedAt());
      if (v != null) {
         m.put("title", v.getTitle());
         m.put("severityLevel", v.getSeverityLevel());
         m.put("dispositionStatus", v.getDispositionStatus());
         m.put("vendorVulnId", v.getVendorVulnId());
         m.put("location", v.getLocation());
      }

      return m;
   }

   private static String blankToNull(String s) {
      return s != null && !s.isBlank() ? s.trim() : null;
   }

   @Generated
   public VulnBaselineService(
      final VulnBaselineRepository baselineRepository,
      final VulnBaselineItemRepository itemRepository,
      final VulnerabilityRepository vulnerabilityRepository,
      final AppSystemRepository appSystemRepository,
      final AppSubsystemRepository appSubsystemRepository,
      final SysUserRepository sysUserRepository
   ) {
      this.baselineRepository = baselineRepository;
      this.itemRepository = itemRepository;
      this.vulnerabilityRepository = vulnerabilityRepository;
      this.appSystemRepository = appSystemRepository;
      this.appSubsystemRepository = appSubsystemRepository;
      this.sysUserRepository = sysUserRepository;
   }
}
