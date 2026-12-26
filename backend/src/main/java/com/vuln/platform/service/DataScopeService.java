package com.vuln.platform.service;

import com.vuln.platform.domain.AppSubsystem;
import com.vuln.platform.domain.AppSystem;
import com.vuln.platform.domain.OrgUnit;
import com.vuln.platform.domain.ProjectAppSystem;
import com.vuln.platform.domain.ProjectAsset;
import com.vuln.platform.domain.RoleDataScope;
import com.vuln.platform.domain.ScanTask;
import com.vuln.platform.domain.SysUser;
import com.vuln.platform.domain.ToolInstance;
import com.vuln.platform.domain.ToolType;
import com.vuln.platform.domain.UserRole;
import com.vuln.platform.domain.Vulnerability;
import com.vuln.platform.repository.AppSubsystemRepository;
import com.vuln.platform.repository.AppSystemRepository;
import com.vuln.platform.repository.OrgUnitRepository;
import com.vuln.platform.repository.ProjectAppSystemRepository;
import com.vuln.platform.repository.ProjectAssetRepository;
import com.vuln.platform.repository.RoleDataScopeRepository;
import com.vuln.platform.repository.SysUserRepository;
import com.vuln.platform.repository.ToolInstanceRepository;
import com.vuln.platform.repository.ToolTypeRepository;
import com.vuln.platform.repository.UserRoleRepository;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.Generated;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DataScopeService {
   private final UserRoleRepository userRoleRepository;
   private final RoleDataScopeRepository roleDataScopeRepository;
   private final OrgUnitRepository orgUnitRepository;
   private final SysUserRepository sysUserRepository;
   private final AppSubsystemRepository appSubsystemRepository;
   private final AppSystemRepository appSystemRepository;
   private final ProjectAssetRepository projectAssetRepository;
   private final ProjectAppSystemRepository projectAppSystemRepository;
   private final ToolInstanceRepository toolInstanceRepository;
   private final ToolTypeRepository toolTypeRepository;

   public DataScopeService.EffectiveScope resolveForUser(Long userId) {
      List<UserRole> links = this.userRoleRepository.findByUserId(userId);
      if (links.isEmpty()) {
         return DataScopeService.EffectiveScope.none();
      } else {
         Set<Long> roleIds = links.stream().map(UserRole::getRoleId).collect(Collectors.toSet());
         List<RoleDataScope> scopes = this.roleDataScopeRepository.findByRoleIdIn(roleIds);
         if (scopes.stream().anyMatch(s -> "ALL".equalsIgnoreCase(s.getScopeType()))) {
            return DataScopeService.EffectiveScope.allAccess();
         } else {
            Set<Long> projects = new HashSet<>();
            Set<Long> systems = new HashSet<>();
            Set<Long> subsystems = new HashSet<>();
            Set<Long> orgExact = new HashSet<>();
            Set<Long> orgTreeRoots = new HashSet<>();
            Set<Long> sourceTypes = new HashSet<>();
            boolean selfExact = false;
            boolean selfTree = false;

            for (RoleDataScope scope : scopes) {
               String type = scope.getScopeType() == null ? "" : scope.getScopeType().toUpperCase();
               Long scopeId = scope.getScopeId();
               switch (type) {
                  case "PROJECT":
                     if (scopeId != null) {
                        projects.add(scopeId);
                     }
                     break;
                  case "APP_SYSTEM":
                     if (scopeId != null) {
                        systems.add(scopeId);
                     }
                     break;
                  case "APP_SUBSYSTEM":
                     if (scopeId != null) {
                        subsystems.add(scopeId);
                     }
                     break;
                  case "ORG_UNIT":
                     if (scopeId != null) {
                        orgExact.add(scopeId);
                     }
                     break;
                  case "ORG_UNIT_TREE":
                     if (scopeId != null) {
                        orgTreeRoots.add(scopeId);
                     }
                     break;
                  case "ORG_SELF":
                     selfExact = true;
                     break;
                  case "ORG_SELF_TREE":
                     selfTree = true;
                     break;
                  case "SOURCE_TYPE":
                     if (scopeId != null) {
                        sourceTypes.add(scopeId);
                     }
               }
            }

            if (selfExact || selfTree) {
               Long myOrg = this.sysUserRepository.findById(userId).map(SysUser::getOrgUnitId).orElse(null);
               if (myOrg != null) {
                  if (selfExact) {
                     orgExact.add(myOrg);
                  }

                  if (selfTree) {
                     orgTreeRoots.add(myOrg);
                  }
               }
            }

            subsystems.addAll(this.expandSubsystemsUnderSystems(systems));
            Set<Long> orgUnits = new HashSet<>(orgExact);
            orgUnits.addAll(this.expandOrgUnits(orgTreeRoots));
            this.expandAssetsCoveredByOrg(projects, systems, subsystems, orgUnits);
            return new DataScopeService.EffectiveScope(false, projects, systems, subsystems, orgUnits, sourceTypes);
         }
      }
   }

   private void expandAssetsCoveredByOrg(Set<Long> projects, Set<Long> systems, Set<Long> subsystems, Set<Long> orgUnits) {
      if (!orgUnits.isEmpty() || !systems.isEmpty() || !subsystems.isEmpty()) {
         if (!orgUnits.isEmpty()) {
            for (AppSystem s : this.appSystemRepository.findAll()) {
               Long dept = firstNonNull(s.getDevDeptId(), s.getBizDeptId(), s.getDeptId());
               if (dept != null && orgUnits.contains(dept) && s.getId() != null) {
                  systems.add(s.getId());
               }
            }

            for (AppSubsystem sub : this.appSubsystemRepository.findAll()) {
               Long dept = firstNonNull(sub.getDevDeptId(), sub.getBizDeptId());
               if (dept != null && orgUnits.contains(dept) && sub.getId() != null) {
                  subsystems.add(sub.getId());
                  if (sub.getAppSystemId() != null) {
                     systems.add(sub.getAppSystemId());
                  }
               }
            }

            for (ProjectAsset p : this.projectAssetRepository.findAll()) {
               if (p.getOwnerDeptId() != null && orgUnits.contains(p.getOwnerDeptId()) && p.getId() != null) {
                  projects.add(p.getId());
               }
            }
         }

         subsystems.addAll(this.expandSubsystemsUnderSystems(systems));

         for (ProjectAppSystem link : this.projectAppSystemRepository.findAll()) {
            if (link.getAppSystemId() != null && systems.contains(link.getAppSystemId()) && link.getProjectId() != null) {
               projects.add(link.getProjectId());
            }
         }
      }
   }

   private static Long firstNonNull(Long... vals) {
      if (vals == null) {
         return null;
      } else {
         for (Long v : vals) {
            if (v != null) {
               return v;
            }
         }

         return null;
      }
   }

   public boolean isVisible(Vulnerability vuln, DataScopeService.EffectiveScope scope) {
      if (scope.all()) {
         return true;
      } else if (!scope.sourceTypeAllowed(vuln.getSourceTypeId())) {
         return false;
      } else if (vuln.getProjectAssetId() != null && scope.projectIds().contains(vuln.getProjectAssetId())) {
         return true;
      } else if (vuln.getAppSystemId() != null && scope.appSystemIds().contains(vuln.getAppSystemId())) {
         return true;
      } else {
         return vuln.getAppSubsystemId() != null && scope.appSubsystemIds().contains(vuln.getAppSubsystemId())
            ? true
            : vuln.getOrgUnitId() != null && scope.orgUnitIds().contains(vuln.getOrgUnitId());
      }
   }

   public boolean isScanTaskVisible(ScanTask task, DataScopeService.EffectiveScope scope, Long userId) {
      if (task == null) {
         return false;
      } else if (scope.all()) {
         return true;
      } else if (userId != null && userId.equals(task.getCreatedBy())) {
         return true;
      } else {
         return !this.toolInstanceSourceAllowed(task.getToolInstanceId(), scope)
            ? false
            : this.assetsInScope(scope, task.getProjectAssetId(), task.getAppSystemId(), task.getAppSubsystemId());
      }
   }

   public void requireScanTaskVisible(ScanTask task, Long userId) {
      DataScopeService.EffectiveScope scope = this.resolveForUser(userId);
      if (!this.isScanTaskVisible(task, scope, userId)) {
         throw new ResponseStatusException(HttpStatus.NOT_FOUND, "scan task not found");
      }
   }

   public void requireAssetsAssignable(Long userId, Long projectId, Long systemId, Long subsystemId) {
      if (projectId != null || systemId != null || subsystemId != null) {
         DataScopeService.EffectiveScope scope = this.resolveForUser(userId);
         if (!scope.all()) {
            if (!this.assetsInScope(scope, projectId, systemId, subsystemId)) {
               throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无权对该项目或应用系统发起/操作检测任务");
            }
         }
      }
   }

   public boolean assetsInScope(DataScopeService.EffectiveScope scope, Long projectId, Long systemId, Long subsystemId) {
      if (scope.all()) {
         return true;
      } else if (projectId != null && scope.projectIds().contains(projectId)) {
         return true;
      } else if (systemId != null && scope.appSystemIds().contains(systemId)) {
         return true;
      } else if (subsystemId != null && scope.appSubsystemIds().contains(subsystemId)) {
         return true;
      } else {
         Long dept = this.resolveDevDept(systemId, subsystemId, projectId);
         return dept != null && scope.orgUnitIds().contains(dept);
      }
   }

   private boolean toolInstanceSourceAllowed(String toolInstanceCode, DataScopeService.EffectiveScope scope) {
      if (scope.sourceTypeIds() == null || scope.sourceTypeIds().isEmpty()) {
         return true;
      } else if (toolInstanceCode != null && !toolInstanceCode.isBlank()) {
         Long sourceTypeId = this.toolInstanceRepository
            .findByCode(toolInstanceCode.trim())
            .map(ToolInstance::getToolTypeId)
            .<ToolType>flatMap(this.toolTypeRepository::findById)
            .map(ToolType::getSourceTypeId)
            .orElse(null);
         return scope.sourceTypeAllowed(sourceTypeId);
      } else {
         return true;
      }
   }

   private Long resolveDevDept(Long systemId, Long subsystemId, Long projectId) {
      Long parentSystemId = systemId;
      if (subsystemId != null) {
         AppSubsystem sub = (AppSubsystem)this.appSubsystemRepository.findById(subsystemId).orElse(null);
         if (sub != null) {
            if (sub.getDevDeptId() != null) {
               return sub.getDevDeptId();
            }

            if (sub.getBizDeptId() != null) {
               return sub.getBizDeptId();
            }

            if (systemId == null) {
               parentSystemId = sub.getAppSystemId();
            }
         }
      }

      if (parentSystemId != null) {
         AppSystem sys = (AppSystem)this.appSystemRepository.findById(parentSystemId).orElse(null);
         if (sys != null) {
            if (sys.getDevDeptId() != null) {
               return sys.getDevDeptId();
            }

            if (sys.getBizDeptId() != null) {
               return sys.getBizDeptId();
            }

            if (sys.getDeptId() != null) {
               return sys.getDeptId();
            }
         }
      }

      return projectId != null ? this.projectAssetRepository.findById(projectId).map(ProjectAsset::getOwnerDeptId).orElse(null) : null;
   }

   private Set<Long> expandSubsystemsUnderSystems(Set<Long> systemIds) {
      if (systemIds != null && !systemIds.isEmpty()) {
         Set<Long> out = new HashSet<>();

         for (Long systemId : systemIds) {
            if (systemId != null) {
               for (AppSubsystem sub : this.appSubsystemRepository.findByAppSystemId(systemId)) {
                  if (sub.getId() != null) {
                     out.add(sub.getId());
                  }
               }
            }
         }

         return out;
      } else {
         return Set.of();
      }
   }

   private Set<Long> expandOrgUnits(Set<Long> roots) {
      if (roots.isEmpty()) {
         return Set.of();
      } else {
         List<OrgUnit> all = this.orgUnitRepository.findAllByOrderBySortOrderAsc();
         Map<Long, List<Long>> children = all.stream()
            .filter(o -> o.getParentId() != null)
            .collect(Collectors.groupingBy(OrgUnit::getParentId, Collectors.mapping(OrgUnit::getId, Collectors.toList())));
         Set<Long> result = new HashSet<>();

         for (Long root : roots) {
            this.collectDescendants(root, children, result);
         }

         return result;
      }
   }

   private void collectDescendants(Long id, Map<Long, List<Long>> children, Set<Long> out) {
      if (out.add(id)) {
         for (Long child : children.getOrDefault(id, List.of())) {
            this.collectDescendants(child, children, out);
         }
      }
   }

   @Generated
   public DataScopeService(
      final UserRoleRepository userRoleRepository,
      final RoleDataScopeRepository roleDataScopeRepository,
      final OrgUnitRepository orgUnitRepository,
      final SysUserRepository sysUserRepository,
      final AppSubsystemRepository appSubsystemRepository,
      final AppSystemRepository appSystemRepository,
      final ProjectAssetRepository projectAssetRepository,
      final ProjectAppSystemRepository projectAppSystemRepository,
      final ToolInstanceRepository toolInstanceRepository,
      final ToolTypeRepository toolTypeRepository
   ) {
      this.userRoleRepository = userRoleRepository;
      this.roleDataScopeRepository = roleDataScopeRepository;
      this.orgUnitRepository = orgUnitRepository;
      this.sysUserRepository = sysUserRepository;
      this.appSubsystemRepository = appSubsystemRepository;
      this.appSystemRepository = appSystemRepository;
      this.projectAssetRepository = projectAssetRepository;
      this.projectAppSystemRepository = projectAppSystemRepository;
      this.toolInstanceRepository = toolInstanceRepository;
      this.toolTypeRepository = toolTypeRepository;
   }

   public record EffectiveScope(
      boolean all, Set<Long> projectIds, Set<Long> appSystemIds, Set<Long> appSubsystemIds, Set<Long> orgUnitIds, Set<Long> sourceTypeIds
   ) {
      public static DataScopeService.EffectiveScope allAccess() {
         return new DataScopeService.EffectiveScope(true, Set.of(), Set.of(), Set.of(), Set.of(), Set.of());
      }

      public static DataScopeService.EffectiveScope none() {
         return new DataScopeService.EffectiveScope(false, Set.of(), Set.of(), Set.of(), Set.of(), Set.of());
      }

      public boolean sourceTypeAllowed(Long sourceTypeId) {
         return !this.all && this.sourceTypeIds != null && !this.sourceTypeIds.isEmpty()
            ? sourceTypeId != null && this.sourceTypeIds.contains(sourceTypeId)
            : true;
      }
   }
}
