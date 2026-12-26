package com.vuln.platform.auth;

import com.vuln.platform.domain.SysUser;
import com.vuln.platform.repository.SysUserRepository;
import com.vuln.platform.service.PasswordPolicyService;
import java.time.OffsetDateTime;
import java.util.List;
import lombok.Generated;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {
   public static final String DEFAULT_PASSWORD = "Vuln@2026";
   private final SysUserRepository sysUserRepository;
   private final SessionStore sessionStore;
   private final PasswordPolicyService passwordPolicyService;
   private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

   @Transactional(
      readOnly = true
   )
   public SessionStore.Session login(String username, String password) {
      if (username != null && !username.isBlank() && password != null) {
         SysUser user = this.resolveLoginUser(username.trim());
         if (!"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "账号已禁用");
         } else if (user.getPasswordHash() != null && this.passwordEncoder.matches(password, user.getPasswordHash())) {
            boolean mustChange = this.passwordPolicyService.requiresPasswordChange(user);
            return this.sessionStore.create(user.getId(), user.getUsername(), mustChange);
         } else {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "用户名/邮箱或密码错误");
         }
      } else {
         throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "用户名/邮箱或密码错误");
      }
   }

   private SysUser resolveLoginUser(String identity) {
      return this.sysUserRepository
         .findByUsername(identity)
         .orElseGet(
            () -> {
               if (!identity.contains("@")) {
                  throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "用户名/邮箱或密码错误");
               } else {
                  List<SysUser> matches = this.sysUserRepository
                     .findByEmailIgnoreCase(identity)
                     .stream()
                     .filter(u -> u.getEmail() != null && !u.getEmail().isBlank())
                     .toList();
                  if (matches.isEmpty()) {
                     throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "用户名/邮箱或密码错误");
                  } else if (matches.size() > 1) {
                     throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "该邮箱对应多个账号，请使用用户名登录");
                  } else {
                     return matches.get(0);
                  }
               }
            }
         );
   }

   @Transactional
   public void changePassword(Long userId, String oldPassword, String newPassword) {
      SysUser user = (SysUser)this.sysUserRepository.findById(userId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "user not found"));
      if (user.getPasswordHash() == null || !this.passwordEncoder.matches(oldPassword, user.getPasswordHash())) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "原密码不正确");
      } else if (newPassword != null && newPassword.equals(oldPassword)) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "新密码不能与原密码相同");
      } else {
         this.applyPassword(user, newPassword, false);
         this.sysUserRepository.save(user);
      }
   }

   @Transactional
   public void resetPassword(Long userId, String newPassword) {
      SysUser user = (SysUser)this.sysUserRepository.findById(userId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "user not found"));
      this.applyPassword(user, newPassword, "Vuln@2026".equals(newPassword));
      this.sysUserRepository.save(user);
   }

   public String encodePassword(String raw) {
      this.passwordPolicyService.validateNewPassword(raw);
      return this.passwordEncoder.encode(raw);
   }

   public void applyPassword(SysUser user, String raw, boolean forceNextLogin) {
      if ("Vuln@2026".equals(raw) && !forceNextLogin) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不能使用系统初始密码，请设置其他密码");
      } else {
         user.setPasswordHash(this.encodePassword(raw));
         user.setPasswordChangedAt(OffsetDateTime.now());
         user.setMustChangePassword(forceNextLogin || "Vuln@2026".equals(raw));
         user.setUpdatedAt(OffsetDateTime.now());
      }
   }

   public void assertOldPassword(SysUser user, String oldPassword) {
      if (user.getPasswordHash() == null || !this.passwordEncoder.matches(oldPassword, user.getPasswordHash())) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "原密码不正确");
      }
   }

   public void logout(String token) {
      this.sessionStore.remove(token);
   }

   @Generated
   public AuthService(final SysUserRepository sysUserRepository, final SessionStore sessionStore, final PasswordPolicyService passwordPolicyService) {
      this.sysUserRepository = sysUserRepository;
      this.sessionStore = sessionStore;
      this.passwordPolicyService = passwordPolicyService;
   }
}
