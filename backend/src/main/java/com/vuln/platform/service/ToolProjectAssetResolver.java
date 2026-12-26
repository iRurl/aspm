package com.vuln.platform.service;

import com.vuln.platform.domain.AppSubsystem;
import com.vuln.platform.domain.ToolInstance;
import com.vuln.platform.repository.AppSubsystemRepository;
import com.vuln.platform.repository.AppSystemRepository;
import com.vuln.platform.repository.ProjectAssetRepository;
import com.vuln.platform.web.dto.NormalizedFindingDto;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Map.Entry;
import lombok.Generated;
import org.springframework.stereotype.Component;

@Component
public class ToolProjectAssetResolver {
   private final AppSubsystemRepository appSubsystemRepository;
   private final AppSystemRepository appSystemRepository;
   private final ProjectAssetRepository projectAssetRepository;

   public void resolve(
      NormalizedFindingDto dto,
      Map<String, Object> payload,
      ToolInstance instance,
      Long defaultProjectAssetId,
      Long defaultAppSystemId,
      Long defaultAppSubsystemId
   ) {
      String projectKey = firstNonBlank(
         str(payload.get("sonarProjectKey")), str(payload.get("project")), str(payload.get("projectKey")), extractProjectFromExternalId(dto.getExternalId())
      );
      Map<String, Object> mapped = this.lookupMapping(instance, projectKey);
      if (dto.getAppSubsystemId() == null && mapped.get("appSubsystemId") != null) {
         dto.setAppSubsystemId(toLong(mapped.get("appSubsystemId")));
      }

      if (dto.getAppSystemId() == null && mapped.get("appSystemId") != null) {
         dto.setAppSystemId(toLong(mapped.get("appSystemId")));
      }

      if (dto.getProjectAssetId() == null && mapped.get("projectAssetId") != null) {
         dto.setProjectAssetId(toLong(mapped.get("projectAssetId")));
      }

      if (projectKey != null) {
         if (dto.getAppSubsystemId() == null) {
            this.findSubsystem(projectKey).ifPresent(sub -> {
               dto.setAppSubsystemId(sub.getId());
               if (dto.getAppSystemId() == null) {
                  dto.setAppSystemId(sub.getAppSystemId());
               }
            });
         }

         if (dto.getAppSystemId() == null) {
            this.appSystemRepository.findByCode(projectKey).ifPresent(sys -> dto.setAppSystemId(sys.getId()));
         }

         if (dto.getProjectAssetId() == null) {
            this.projectAssetRepository.findByCode(projectKey).ifPresent(p -> dto.setProjectAssetId(p.getId()));
         }
      }

      if (dto.getProjectAssetId() == null && defaultProjectAssetId != null) {
         dto.setProjectAssetId(defaultProjectAssetId);
      }

      if (dto.getAppSystemId() == null && defaultAppSystemId != null) {
         dto.setAppSystemId(defaultAppSystemId);
      }

      if (dto.getAppSubsystemId() == null && defaultAppSubsystemId != null) {
         dto.setAppSubsystemId(defaultAppSubsystemId);
      }

      if (dto.getAppSubsystemId() != null && dto.getAppSystemId() == null) {
         this.appSubsystemRepository.findById(dto.getAppSubsystemId()).ifPresent(sub -> dto.setAppSystemId(sub.getAppSystemId()));
      }
   }

   private Map<String, Object> lookupMapping(ToolInstance instance, String projectKey) {
      if (projectKey != null && instance.getAuthConfig() != null) {
         if (!(instance.getAuthConfig().get("projectMappings") instanceof Map<?, ?> map)) {
            return Map.of();
         } else {
            Object entry = map.get(projectKey);
            if (entry == null) {
               for (Entry<?, ?> e : map.entrySet()) {
                  if (projectKey.equalsIgnoreCase(String.valueOf(e.getKey()))) {
                     entry = e.getValue();
                     break;
                  }
               }
            }

            if (entry instanceof Map<?, ?> em) {
               LinkedHashMap var9 = new LinkedHashMap();
               em.forEach((k, v) -> var9.put(String.valueOf(k), v));
               return var9;
            } else {
               return Map.of();
            }
         }
      } else {
         return Map.of();
      }
   }

   private Optional<AppSubsystem> findSubsystem(String projectKey) {
      Optional<AppSubsystem> byCode = this.appSubsystemRepository.findByCode(projectKey);
      if (byCode.isPresent()) {
         return byCode;
      } else {
         String needle = projectKey.trim().toLowerCase(Locale.ROOT);

         for (AppSubsystem sub : this.appSubsystemRepository.findAll()) {
            if (sub.getAliasNames() != null && !sub.getAliasNames().isBlank()) {
               for (String alias : sub.getAliasNames().split("[,;\\s]+")) {
                  if (!alias.isBlank() && alias.trim().toLowerCase(Locale.ROOT).equals(needle)) {
                     return Optional.of(sub);
                  }
               }
            }
         }

         return Optional.empty();
      }
   }

   private static String extractProjectFromExternalId(String externalId) {
      return externalId != null && externalId.contains(":") ? externalId.substring(0, externalId.indexOf(58)) : null;
   }

   private static String firstNonBlank(String... vals) {
      if (vals == null) {
         return null;
      } else {
         for (String v : vals) {
            if (v != null && !v.isBlank()) {
               return v.trim();
            }
         }

         return null;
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

   private static Long toLong(Object o) {
      if (o == null) {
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

   @Generated
   public ToolProjectAssetResolver(
      final AppSubsystemRepository appSubsystemRepository, final AppSystemRepository appSystemRepository, final ProjectAssetRepository projectAssetRepository
   ) {
      this.appSubsystemRepository = appSubsystemRepository;
      this.appSystemRepository = appSystemRepository;
      this.projectAssetRepository = projectAssetRepository;
   }
}
