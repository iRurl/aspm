package com.vuln.platform.auth;

import com.vuln.platform.domain.Role;
import com.vuln.platform.domain.SysUser;
import com.vuln.platform.domain.UserRole;
import com.vuln.platform.repository.RoleDataScopeRepository;
import com.vuln.platform.repository.RoleRepository;
import com.vuln.platform.repository.SysUserRepository;
import com.vuln.platform.repository.UserRoleRepository;
import com.vuln.platform.service.DataScopeService;
import com.vuln.platform.service.OpLogService;
import com.vuln.platform.service.PasswordPolicyService;
import com.vuln.platform.service.RoleConfigService;
import com.vuln.platform.web.CurrentUserResolver;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.NotBlank;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.Generated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping({"/api/v1/auth"})
public class AuthController {
   private final AuthService authService;
   private final SysUserRepository sysUserRepository;
   private final CurrentUserResolver currentUserResolver;
   private final DataScopeService dataScopeService;
   private final UserRoleRepository userRoleRepository;
   private final RoleRepository roleRepository;
   private final RoleDataScopeRepository roleDataScopeRepository;
   private final RoleConfigService roleConfigService;
   private final OpLogService opLogService;
   private final SessionStore sessionStore;
   private final PasswordPolicyService passwordPolicyService;
   private final LoginGuardService loginGuardService;

   @PostMapping({"/login"})
   public Map<String, Object> login(@RequestBody AuthController.LoginRequest body, HttpServletRequest request) {
      String ip = LoginGuardService.clientIp(request);
      this.loginGuardService.assertAllowed(body.getUsername(), ip, body.getCaptchaId(), body.getCaptchaCode());

      try {
         SessionStore.Session session = this.authService.login(body.getUsername(), body.getPassword());
         this.loginGuardService.clear(body.getUsername(), ip);
         SysUser user = (SysUser)this.sysUserRepository.findById(session.userId()).orElseThrow();
         this.opLogService.info("AUTH", "LOGIN", "用户登录成功", "username=" + user.getUsername(), user, request);
         Map<String, Object> resp = new HashMap<>();
         resp.put("token", session.token());
         resp.put("username", user.getUsername());
         resp.put("displayName", user.getDisplayName());
         resp.put("userId", user.getId());
         resp.put("defaultPasswordHint", "Vuln@2026");
         resp.put("mustChangePassword", session.mustChangePassword());
         this.putSessionMeta(resp, session);
         return resp;
      } catch (ResponseStatusException var7) {
         this.loginGuardService.recordFailure(body.getUsername(), ip);
         this.opLogService.error("AUTH", "LOGIN_FAIL", "用户登录失败", var7.getReason() == null ? "unauthorized" : var7.getReason(), body.getUsername(), request);
         throw this.loginGuardService.enrichFailure(var7, body.getUsername(), ip);
      }
   }

   @GetMapping({"/captcha"})
   public Map<String, Object> captcha(@RequestParam(required = false) String username, HttpServletRequest request) {
      return this.loginGuardService.issueCaptcha(username, LoginGuardService.clientIp(request));
   }

   @PostMapping({"/logout"})
   public Map<String, Object> logout(HttpServletRequest request) {
      SysUser user = null;

      try {
         user = this.currentUserResolver.resolve(request);
      } catch (Exception var4) {
      }

      String token = extractBearer(request);
      this.authService.logout(token);
      if (user != null) {
         this.opLogService.info("AUTH", "LOGOUT", "用户退出登录", "username=" + user.getUsername(), user, request);
      }

      return Map.of("ok", true);
   }

   @PostMapping({"/change-password"})
   public Map<String, Object> changePassword(@RequestBody AuthController.ChangePasswordRequest body, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);

      try {
         this.authService.changePassword(user.getId(), body.getOldPassword(), body.getNewPassword());
         String token = extractBearer(request);
         this.sessionStore.clearMustChangePassword(token);
         this.opLogService.warn("AUTH", "CHANGE_PASSWORD", "修改密码成功", "username=" + user.getUsername(), user, request);
         return Map.of("ok", true);
      } catch (ResponseStatusException var5) {
         this.opLogService.error("AUTH", "CHANGE_PASSWORD_FAIL", "修改密码失败", var5.getReason(), user.getUsername(), request);
         throw var5;
      }
   }

   @GetMapping({"/me"})
   public Map<String, Object> me(HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      List<Long> roleIds = this.userRoleRepository.findByUserId(user.getId()).stream().map(UserRole::getRoleId).toList();
      List<Role> roles = this.roleRepository.findAllById(roleIds);
      DataScopeService.EffectiveScope scope = this.dataScopeService.resolveForUser(user.getId());
      Map<String, Object> body = new HashMap<>();
      body.put(
         "user",
         Map.of(
            "id",
            user.getId(),
            "username",
            user.getUsername(),
            "displayName",
            user.getDisplayName(),
            "email",
            user.getEmail() == null ? "" : user.getEmail(),
            "orgUnitId",
            user.getOrgUnitId() == null ? "" : user.getOrgUnitId(),
            "status",
            user.getStatus()
         )
      );
      body.put("roles", roles.stream().map(Role::getCode).collect(Collectors.toList()));
      body.put("roleNames", roles.stream().map(Role::getName).collect(Collectors.toList()));
      body.put("roleIds", roleIds);
      body.put("menus", this.roleConfigService.resolveMenusForUser(user.getId()));
      body.put("mustChangePassword", this.passwordPolicyService.requiresPasswordChange(user) || this.tokenMustChange(request));
      OffsetDateTime expiresAt = this.passwordPolicyService.passwordExpiresAt(user);
      if (expiresAt != null) {
         body.put("passwordExpiresAt", expiresAt.toString());
      }

      body.put("passwordPolicyHint", this.passwordPolicyService.complexityHint());
      body.put(
         "dataScope",
         Map.of(
            "all",
            scope.all(),
            "projectIds",
            scope.projectIds(),
            "appSystemIds",
            scope.appSystemIds(),
            "appSubsystemIds",
            scope.appSubsystemIds(),
            "orgUnitIds",
            scope.orgUnitIds(),
            "sourceTypeIds",
            scope.sourceTypeIds()
         )
      );
      body.put("scopes", this.roleDataScopeRepository.findByRoleIdIn(roleIds));
      String token = extractBearer(request);
      if (token != null) {
         this.sessionStore.peek(token).ifPresent(s -> this.putSessionMeta(body, s));
      } else {
         body.put("sessionIdleTimeoutMinutes", this.sessionStore.idleTimeoutMinutes());
         body.put("sessionMaxLifetimeMinutes", this.sessionStore.maxLifetimeMinutes());
      }

      return body;
   }

   private void putSessionMeta(Map<String, Object> body, SessionStore.Session session) {
      body.put("sessionIdleTimeoutMinutes", this.sessionStore.idleTimeoutMinutes());
      body.put("sessionMaxLifetimeMinutes", this.sessionStore.maxLifetimeMinutes());
      body.put("sessionCreatedAt", session.createdAt().toString());
      body.put("sessionLastAccessAt", session.lastAccessAt().toString());
      body.put("sessionExpiresAt", this.sessionStore.effectiveDeadline(session).toString());
   }

   private boolean tokenMustChange(HttpServletRequest request) {
      String token = extractBearer(request);
      return token == null ? false : this.sessionStore.peek(token).map(SessionStore.Session::mustChangePassword).orElse(false);
   }

   private static String extractBearer(HttpServletRequest request) {
      String h = request.getHeader("Authorization");
      return h != null && h.startsWith("Bearer ") ? h.substring(7).trim() : null;
   }

   @Generated
   public AuthController(
      final AuthService authService,
      final SysUserRepository sysUserRepository,
      final CurrentUserResolver currentUserResolver,
      final DataScopeService dataScopeService,
      final UserRoleRepository userRoleRepository,
      final RoleRepository roleRepository,
      final RoleDataScopeRepository roleDataScopeRepository,
      final RoleConfigService roleConfigService,
      final OpLogService opLogService,
      final SessionStore sessionStore,
      final PasswordPolicyService passwordPolicyService,
      final LoginGuardService loginGuardService
   ) {
      this.authService = authService;
      this.sysUserRepository = sysUserRepository;
      this.currentUserResolver = currentUserResolver;
      this.dataScopeService = dataScopeService;
      this.userRoleRepository = userRoleRepository;
      this.roleRepository = roleRepository;
      this.roleDataScopeRepository = roleDataScopeRepository;
      this.roleConfigService = roleConfigService;
      this.opLogService = opLogService;
      this.sessionStore = sessionStore;
      this.passwordPolicyService = passwordPolicyService;
      this.loginGuardService = loginGuardService;
   }

   public static class ChangePasswordRequest {
      @NotBlank
      private String oldPassword;
      @NotBlank
      private String newPassword;

      @Generated
      public String getOldPassword() {
         return this.oldPassword;
      }

      @Generated
      public String getNewPassword() {
         return this.newPassword;
      }

      @Generated
      public void setOldPassword(final String oldPassword) {
         this.oldPassword = oldPassword;
      }

      @Generated
      public void setNewPassword(final String newPassword) {
         this.newPassword = newPassword;
      }
   }

   public static class LoginRequest {
      @NotBlank
      private String username;
      @NotBlank
      private String password;
      private String captchaId;
      private String captchaCode;

      @Generated
      public String getUsername() {
         return this.username;
      }

      @Generated
      public String getPassword() {
         return this.password;
      }

      @Generated
      public String getCaptchaId() {
         return this.captchaId;
      }

      @Generated
      public String getCaptchaCode() {
         return this.captchaCode;
      }

      @Generated
      public void setUsername(final String username) {
         this.username = username;
      }

      @Generated
      public void setPassword(final String password) {
         this.password = password;
      }

      @Generated
      public void setCaptchaId(final String captchaId) {
         this.captchaId = captchaId;
      }

      @Generated
      public void setCaptchaCode(final String captchaCode) {
         this.captchaCode = captchaCode;
      }
   }
}
