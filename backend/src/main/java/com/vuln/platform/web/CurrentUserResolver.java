package com.vuln.platform.web;

import com.vuln.platform.domain.SysUser;
import com.vuln.platform.repository.SysUserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.Generated;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class CurrentUserResolver {
   private final SysUserRepository sysUserRepository;

   public SysUser resolve(HttpServletRequest request) {
      if (request.getAttribute("authUserId") instanceof Long id) {
         return (SysUser)this.sysUserRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "user not found"));
      } else if (request.getAttribute("authUsername") instanceof String username && !username.isBlank()) {
         return this.sysUserRepository.findByUsername(username).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "user not found"));
      } else {
         throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "请先登录");
      }
   }

   @Generated
   public CurrentUserResolver(final SysUserRepository sysUserRepository) {
      this.sysUserRepository = sysUserRepository;
   }
}
