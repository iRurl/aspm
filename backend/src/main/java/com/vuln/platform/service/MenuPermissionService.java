package com.vuln.platform.service;

import com.vuln.platform.domain.SysUser;
import com.vuln.platform.repository.RoleRepository;
import com.vuln.platform.repository.UserRoleRepository;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.Generated;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class MenuPermissionService {
   private final UserRoleRepository userRoleRepository;
   private final RoleRepository roleRepository;
   private final RoleConfigService roleConfigService;

   public Set<String> menusOf(Long userId) {
      return (Set<String>)(userId == null ? Set.of() : new HashSet<>(this.roleConfigService.resolveMenusForUser(userId)));
   }

   public boolean hasAny(Long userId, String... codes) {
      if (codes != null && codes.length != 0) {
         Set<String> menus = this.menusOf(userId);

         for (String c : codes) {
            if (c != null && menus.contains(c)) {
               return true;
            }
         }

         return this.isPlatformAdmin(userId);
      } else {
         return true;
      }
   }

   public void requireAny(SysUser user, String... codes) {
      Long userId = user == null ? null : user.getId();
      if (!this.hasAny(userId, codes)) {
         throw new ResponseStatusException(
            HttpStatus.FORBIDDEN, "无操作权限，请在「角色权限」中勾选：" + Arrays.stream(codes).filter(c -> c != null && !c.isBlank()).collect(Collectors.joining(" / "))
         );
      }
   }

   public boolean isPlatformAdmin(Long userId) {
      if (userId == null) {
         return false;
      } else {
         List<Long> roleIds = this.userRoleRepository.findByUserId(userId).stream().map(ur -> ur.getRoleId()).toList();
         return roleIds.isEmpty() ? false : this.roleRepository.findAllById(roleIds).stream().anyMatch(r -> "PLATFORM_ADMIN".equals(r.getCode()));
      }
   }

   @Generated
   public MenuPermissionService(final UserRoleRepository userRoleRepository, final RoleRepository roleRepository, final RoleConfigService roleConfigService) {
      this.userRoleRepository = userRoleRepository;
      this.roleRepository = roleRepository;
      this.roleConfigService = roleConfigService;
   }
}
