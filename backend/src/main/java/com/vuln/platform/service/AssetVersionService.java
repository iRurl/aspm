package com.vuln.platform.service;

import com.vuln.platform.domain.AppSubsystem;
import com.vuln.platform.domain.AppSubsystemVersion;
import com.vuln.platform.domain.AppSystem;
import com.vuln.platform.domain.AppSystemVersion;
import com.vuln.platform.repository.AppSubsystemRepository;
import com.vuln.platform.repository.AppSubsystemVersionRepository;
import com.vuln.platform.repository.AppSystemRepository;
import com.vuln.platform.repository.AppSystemVersionRepository;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.Generated;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AssetVersionService {
   private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
   private final AppSystemRepository appSystemRepository;
   private final AppSubsystemRepository appSubsystemRepository;
   private final AppSystemVersionRepository systemVersionRepository;
   private final AppSubsystemVersionRepository subsystemVersionRepository;

   @Transactional(
      readOnly = true
   )
   public Map<Long, List<Map<String, Object>>> systemVersionsBySystemIds(List<Long> systemIds) {
      return systemIds != null && !systemIds.isEmpty()
         ? this.systemVersionRepository
            .findByAppSystemIdInOrderByCreatedAtDesc(systemIds)
            .stream()
            .collect(
               Collectors.groupingBy(AppSystemVersion::getAppSystemId, LinkedHashMap::new, Collectors.mapping(this::toSystemVersionView, Collectors.toList()))
            )
         : Map.of();
   }

   @Transactional(
      readOnly = true
   )
   public Map<Long, List<Map<String, Object>>> subsystemVersionsBySubsystemIds(List<Long> subsystemIds) {
      return subsystemIds != null && !subsystemIds.isEmpty()
         ? this.subsystemVersionRepository
            .findByAppSubsystemIdInOrderByCreatedAtDesc(subsystemIds)
            .stream()
            .collect(
               Collectors.groupingBy(
                  AppSubsystemVersion::getAppSubsystemId, LinkedHashMap::new, Collectors.mapping(this::toSubsystemVersionView, Collectors.toList())
               )
            )
         : Map.of();
   }

   @Transactional(
      readOnly = true
   )
   public List<Map<String, Object>> listSystemVersions(Long systemId) {
      this.requireSystem(systemId);
      return this.systemVersionRepository.findByAppSystemIdOrderByCreatedAtDesc(systemId).stream().map(this::toSystemVersionView).toList();
   }

   @Transactional(
      readOnly = true
   )
   public List<Map<String, Object>> listSubsystemVersions(Long subsystemId) {
      this.requireSubsystem(subsystemId);
      return this.subsystemVersionRepository.findByAppSubsystemIdOrderByCreatedAtDesc(subsystemId).stream().map(this::toSubsystemVersionView).toList();
   }

   @Transactional
   public Map<String, Object> createSystemVersion(Long systemId, Map<String, Object> body, Long createdBy) {
      this.requireSystem(systemId);
      String version = requireVersion(body.get("version"));
      if (this.systemVersionRepository.findByAppSystemIdAndVersion(systemId, version).isPresent()) {
         throw new ResponseStatusException(HttpStatus.CONFLICT, "版本号已存在");
      } else {
         boolean setLatest = bool(body.get("setLatest"), true);
         if (setLatest) {
            this.systemVersionRepository.clearLatest(systemId);
         }

         AppSystemVersion v = new AppSystemVersion();
         v.setAppSystemId(systemId);
         v.setVersion(version);
         v.setRemark(str(body.get("remark")));
         v.setLatest(setLatest || this.systemVersionRepository.findByAppSystemIdOrderByCreatedAtDesc(systemId).isEmpty());
         v.setReleasedAt(parseReleasedAt(body.get("releasedAt")));
         v.setCreatedBy(createdBy);
         v.setCreatedAt(OffsetDateTime.now());
         return this.toSystemVersionView((AppSystemVersion)this.systemVersionRepository.save(v));
      }
   }

   @Transactional
   public Map<String, Object> createSubsystemVersion(Long subsystemId, Map<String, Object> body, Long createdBy) {
      this.requireSubsystem(subsystemId);
      String version = requireVersion(body.get("version"));
      if (this.subsystemVersionRepository.findByAppSubsystemIdAndVersion(subsystemId, version).isPresent()) {
         throw new ResponseStatusException(HttpStatus.CONFLICT, "版本号已存在");
      } else {
         boolean setLatest = bool(body.get("setLatest"), true);
         if (setLatest) {
            this.subsystemVersionRepository.clearLatest(subsystemId);
         }

         AppSubsystemVersion v = new AppSubsystemVersion();
         v.setAppSubsystemId(subsystemId);
         v.setVersion(version);
         v.setRemark(str(body.get("remark")));
         v.setLatest(setLatest || this.subsystemVersionRepository.findByAppSubsystemIdOrderByCreatedAtDesc(subsystemId).isEmpty());
         v.setReleasedAt(parseReleasedAt(body.get("releasedAt")));
         v.setCreatedBy(createdBy);
         v.setCreatedAt(OffsetDateTime.now());
         return this.toSubsystemVersionView((AppSubsystemVersion)this.subsystemVersionRepository.save(v));
      }
   }

   @Transactional
   public Map<String, Object> updateSystemVersion(Long systemId, Long versionId, Map<String, Object> body) {
      AppSystemVersion v = this.requireSystemVersion(systemId, versionId);
      if (body.containsKey("version")) {
         String version = requireVersion(body.get("version"));
         this.systemVersionRepository.findByAppSystemIdAndVersion(systemId, version).filter(other -> !other.getId().equals(versionId)).ifPresent(x -> {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "版本号已存在");
         });
         v.setVersion(version);
      }

      if (body.containsKey("remark")) {
         v.setRemark(str(body.get("remark")));
      }

      if (body.containsKey("releasedAt")) {
         v.setReleasedAt(parseReleasedAt(body.get("releasedAt")));
      }

      return this.toSystemVersionView((AppSystemVersion)this.systemVersionRepository.save(v));
   }

   @Transactional
   public Map<String, Object> updateSubsystemVersion(Long subsystemId, Long versionId, Map<String, Object> body) {
      AppSubsystemVersion v = this.requireSubsystemVersion(subsystemId, versionId);
      if (body.containsKey("version")) {
         String version = requireVersion(body.get("version"));
         this.subsystemVersionRepository
            .findByAppSubsystemIdAndVersion(subsystemId, version)
            .filter(other -> !other.getId().equals(versionId))
            .ifPresent(x -> {
               throw new ResponseStatusException(HttpStatus.CONFLICT, "版本号已存在");
            });
         v.setVersion(version);
      }

      if (body.containsKey("remark")) {
         v.setRemark(str(body.get("remark")));
      }

      if (body.containsKey("releasedAt")) {
         v.setReleasedAt(parseReleasedAt(body.get("releasedAt")));
      }

      return this.toSubsystemVersionView((AppSubsystemVersion)this.subsystemVersionRepository.save(v));
   }

   @Transactional
   public Map<String, Object> setSystemLatest(Long systemId, Long versionId) {
      AppSystemVersion v = this.requireSystemVersion(systemId, versionId);
      this.systemVersionRepository.clearLatest(systemId);
      v.setLatest(true);
      return this.toSystemVersionView((AppSystemVersion)this.systemVersionRepository.save(v));
   }

   @Transactional
   public Map<String, Object> setSubsystemLatest(Long subsystemId, Long versionId) {
      AppSubsystemVersion v = this.requireSubsystemVersion(subsystemId, versionId);
      this.subsystemVersionRepository.clearLatest(subsystemId);
      v.setLatest(true);
      return this.toSubsystemVersionView((AppSubsystemVersion)this.subsystemVersionRepository.save(v));
   }

   @Transactional
   public void deleteSystemVersion(Long systemId, Long versionId) {
      AppSystemVersion v = this.requireSystemVersion(systemId, versionId);
      if (v.isLatest()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不能删除最新版本");
      } else {
         boolean wasLatest = v.isLatest();
         this.systemVersionRepository.delete(v);
         if (wasLatest) {
            List<AppSystemVersion> remain = this.systemVersionRepository.findByAppSystemIdOrderByCreatedAtDesc(systemId);
            if (!remain.isEmpty()) {
               AppSystemVersion next = remain.get(0);
               next.setLatest(true);
               this.systemVersionRepository.save(next);
            }
         }
      }
   }

   @Transactional
   public void deleteSubsystemVersion(Long subsystemId, Long versionId) {
      AppSubsystemVersion v = this.requireSubsystemVersion(subsystemId, versionId);
      if (v.isLatest()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不能删除最新版本");
      } else {
         boolean wasLatest = v.isLatest();
         this.subsystemVersionRepository.delete(v);
         if (wasLatest) {
            List<AppSubsystemVersion> remain = this.subsystemVersionRepository.findByAppSubsystemIdOrderByCreatedAtDesc(subsystemId);
            if (!remain.isEmpty()) {
               AppSubsystemVersion next = remain.get(0);
               next.setLatest(true);
               this.subsystemVersionRepository.save(next);
            }
         }
      }
   }

   @Transactional(
      readOnly = true
   )
   public AppSystemVersion resolveSystemVersion(Long systemId, Long versionId) {
      if (systemId == null && versionId == null) {
         return null;
      } else if (versionId != null) {
         AppSystemVersion v = (AppSystemVersion)this.systemVersionRepository
            .findById(versionId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "应用系统版本不存在"));
         if (systemId != null && !systemId.equals(v.getAppSystemId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "系统版本与应用系统不匹配");
         } else {
            return v;
         }
      } else {
         return this.systemVersionRepository.findByAppSystemIdAndLatestTrue(systemId).orElse(null);
      }
   }

   @Transactional(
      readOnly = true
   )
   public AppSubsystemVersion resolveSubsystemVersion(Long subsystemId, Long versionId) {
      if (subsystemId == null && versionId == null) {
         return null;
      } else if (versionId != null) {
         AppSubsystemVersion v = (AppSubsystemVersion)this.subsystemVersionRepository
            .findById(versionId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "系统模块版本不存在"));
         if (subsystemId != null && !subsystemId.equals(v.getAppSubsystemId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "系统模块版本与系统模块不匹配");
         } else {
            return v;
         }
      } else {
         return this.subsystemVersionRepository.findByAppSubsystemIdAndLatestTrue(subsystemId).orElse(null);
      }
   }

   public static void putLatestFields(Map<String, Object> view, List<Map<String, Object>> versions) {
      List<Map<String, Object>> list = versions == null ? List.of() : versions;
      view.put("versions", list);
      Map<String, Object> latest = list.stream().filter(m -> Boolean.TRUE.equals(m.get("latest"))).findFirst().orElse(list.isEmpty() ? null : list.get(0));
      if (latest == null) {
         view.put("latestVersion", null);
         view.put("latestVersionId", null);
      } else {
         view.put("latestVersion", latest.get("version"));
         view.put("latestVersionId", latest.get("id"));
      }
   }

   private Map<String, Object> toSystemVersionView(AppSystemVersion v) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", v.getId());
      m.put("appSystemId", v.getAppSystemId());
      m.put("version", v.getVersion());
      m.put("remark", v.getRemark());
      m.put("latest", v.isLatest());
      m.put("releasedAt", v.getReleasedAt());
      m.put("createdBy", v.getCreatedBy());
      m.put("createdAt", v.getCreatedAt());
      return m;
   }

   private Map<String, Object> toSubsystemVersionView(AppSubsystemVersion v) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", v.getId());
      m.put("appSubsystemId", v.getAppSubsystemId());
      m.put("version", v.getVersion());
      m.put("remark", v.getRemark());
      m.put("latest", v.isLatest());
      m.put("releasedAt", v.getReleasedAt());
      m.put("createdBy", v.getCreatedBy());
      m.put("createdAt", v.getCreatedAt());
      return m;
   }

   private AppSystem requireSystem(Long id) {
      return (AppSystem)this.appSystemRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "app system not found"));
   }

   private AppSubsystem requireSubsystem(Long id) {
      return (AppSubsystem)this.appSubsystemRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "subsystem not found"));
   }

   private AppSystemVersion requireSystemVersion(Long systemId, Long versionId) {
      AppSystemVersion v = (AppSystemVersion)this.systemVersionRepository
         .findById(versionId)
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "version not found"));
      if (!systemId.equals(v.getAppSystemId())) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "version not in system");
      } else {
         return v;
      }
   }

   private AppSubsystemVersion requireSubsystemVersion(Long subsystemId, Long versionId) {
      AppSubsystemVersion v = (AppSubsystemVersion)this.subsystemVersionRepository
         .findById(versionId)
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "version not found"));
      if (!subsystemId.equals(v.getAppSubsystemId())) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "version not in subsystem");
      } else {
         return v;
      }
   }

   private static String requireVersion(Object o) {
      String v = str(o);
      if (v == null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "version required");
      } else if (v.length() > 64) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "version too long");
      } else {
         return v;
      }
   }

   private static OffsetDateTime parseReleasedAt(Object o) {
      if (o == null) {
         return null;
      } else {
         String s = String.valueOf(o).trim();
         if (s.isEmpty()) {
            return null;
         } else {
            try {
               return s.length() == 10 ? LocalDate.parse(s).atStartOfDay(ZONE).toOffsetDateTime() : OffsetDateTime.parse(s);
            } catch (DateTimeParseException var3) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid releasedAt");
            }
         }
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

   private static boolean bool(Object o, boolean def) {
      if (o == null) {
         return def;
      } else {
         return o instanceof Boolean b ? b : Boolean.parseBoolean(String.valueOf(o));
      }
   }

   @Generated
   public AssetVersionService(
      final AppSystemRepository appSystemRepository,
      final AppSubsystemRepository appSubsystemRepository,
      final AppSystemVersionRepository systemVersionRepository,
      final AppSubsystemVersionRepository subsystemVersionRepository
   ) {
      this.appSystemRepository = appSystemRepository;
      this.appSubsystemRepository = appSubsystemRepository;
      this.systemVersionRepository = systemVersionRepository;
      this.subsystemVersionRepository = subsystemVersionRepository;
   }
}
