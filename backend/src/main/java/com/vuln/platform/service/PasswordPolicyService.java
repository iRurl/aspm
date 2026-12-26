package com.vuln.platform.service;

import com.vuln.platform.domain.PasswordPolicy;
import com.vuln.platform.domain.SysUser;
import com.vuln.platform.repository.PasswordPolicyRepository;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PasswordPolicyService {
   public static final long PRIMARY_ID = 1L;
   private final PasswordPolicyRepository passwordPolicyRepository;
   private volatile PasswordPolicy cached;

   public PasswordPolicy require() {
      PasswordPolicy hit = this.cached;
      return hit != null ? hit : this.reload();
   }

   private PasswordPolicy reload() {
      PasswordPolicy p = this.passwordPolicyRepository.findById(1L).orElseGet(this::defaults);
      this.cached = p;
      return p;
   }

   @Transactional(
      readOnly = true
   )
   public Map<String, Object> toView() {
      return this.toView(this.require());
   }

   @Transactional
   public Map<String, Object> update(Map<String, Object> body) {
      int minLength = intVal(body.get("minLength"), 8, 6, 32, "密码最小长度须为 6–32");
      boolean requireUpper = boolVal(body.get("requireUpper"), true);
      boolean requireLower = boolVal(body.get("requireLower"), true);
      boolean requireDigit = boolVal(body.get("requireDigit"), true);
      boolean requireSpecial = boolVal(body.get("requireSpecial"), true);
      int idle = intVal(body.get("idleTimeoutMinutes"), 30, 5, 1440, "会话空闲超时须为 5–1440 分钟");
      int maxLife = intVal(body.get("maxLifetimeMinutes"), 480, 15, 43200, "会话最长存活须为 15–43200 分钟");
      int expireDays = intVal(body.get("passwordExpireDays"), 0, 0, 3650, "密码更换周期须为 0–3650 天（0=不强制）");
      if (maxLife < idle) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "会话最长存活不能短于空闲超时");
      } else {
         PasswordPolicy draft = new PasswordPolicy();
         draft.setMinLength(minLength);
         draft.setRequireUpper(requireUpper);
         draft.setRequireLower(requireLower);
         draft.setRequireDigit(requireDigit);
         draft.setRequireSpecial(requireSpecial);
         List<String> defaultFail = this.complexityFailures("Vuln@2026", draft);
         if (!defaultFail.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "当前策略会使系统初始密码失效，请放宽复杂度或最小长度（初始密码为 Vuln@2026）");
         } else {
            OffsetDateTime now = OffsetDateTime.now();
            PasswordPolicy saved = this.passwordPolicyRepository.findById(1L).orElseGet(() -> {
               PasswordPolicy p = this.defaults();
               p.setCreatedAt(now);
               return p;
            });
            saved.setMinLength(minLength);
            saved.setRequireUpper(requireUpper);
            saved.setRequireLower(requireLower);
            saved.setRequireDigit(requireDigit);
            saved.setRequireSpecial(requireSpecial);
            saved.setIdleTimeoutMinutes(idle);
            saved.setMaxLifetimeMinutes(maxLife);
            saved.setPasswordExpireDays(expireDays);
            saved.setUpdatedAt(now);
            if (saved.getCreatedAt() == null) {
               saved.setCreatedAt(now);
            }

            PasswordPolicy stored = (PasswordPolicy)this.passwordPolicyRepository.save(saved);
            this.cached = stored;
            return this.toView(stored);
         }
      }
   }

   public void validateNewPassword(String raw) {
      List<String> fail = this.complexityFailures(raw, this.require());
      if (!fail.isEmpty()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, String.join("；", fail));
      }
   }

   public boolean isPasswordExpired(SysUser user) {
      int days = this.require().getPasswordExpireDays();
      if (days > 0 && user != null) {
         OffsetDateTime changed = user.getPasswordChangedAt();
         return changed == null ? false : changed.plusDays(days).isBefore(OffsetDateTime.now());
      } else {
         return false;
      }
   }

   public boolean requiresPasswordChange(SysUser user) {
      return user == null ? false : user.isMustChangePassword() || this.isPasswordExpired(user);
   }

   public OffsetDateTime passwordExpiresAt(SysUser user) {
      int days = this.require().getPasswordExpireDays();
      return days > 0 && user != null && user.getPasswordChangedAt() != null ? user.getPasswordChangedAt().plusDays(days) : null;
   }

   public Map<String, Object> toView(PasswordPolicy p) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", p.getId());
      m.put("minLength", p.getMinLength());
      m.put("requireUpper", p.isRequireUpper());
      m.put("requireLower", p.isRequireLower());
      m.put("requireDigit", p.isRequireDigit());
      m.put("requireSpecial", p.isRequireSpecial());
      m.put("idleTimeoutMinutes", p.getIdleTimeoutMinutes());
      m.put("maxLifetimeMinutes", p.getMaxLifetimeMinutes());
      m.put("passwordExpireDays", p.getPasswordExpireDays());
      m.put("hint", complexityHint(p));
      m.put("updatedAt", p.getUpdatedAt());
      return m;
   }

   public String complexityHint() {
      return complexityHint(this.require());
   }

   public static String complexityHint(PasswordPolicy p) {
      List<String> parts = new ArrayList<>();
      parts.add("至少 " + p.getMinLength() + " 位");
      if (p.isRequireUpper()) {
         parts.add("大写字母");
      }

      if (p.isRequireLower()) {
         parts.add("小写字母");
      }

      if (p.isRequireDigit()) {
         parts.add("数字");
      }

      if (p.isRequireSpecial()) {
         parts.add("特殊字符");
      }

      return parts.size() == 1 ? parts.get(0) : parts.get(0) + "，须含" + String.join("、", parts.subList(1, parts.size()));
   }

   private List<String> complexityFailures(String raw, PasswordPolicy p) {
      List<String> fail = new ArrayList<>();
      if (raw != null && !raw.isEmpty()) {
         if (raw.length() < p.getMinLength()) {
            fail.add("密码至少 " + p.getMinLength() + " 位");
         }

         if (raw.length() > 64) {
            fail.add("密码不能超过 64 位");
         }

         if (p.isRequireUpper() && raw.chars().noneMatch(Character::isUpperCase)) {
            fail.add("须包含大写字母");
         }

         if (p.isRequireLower() && raw.chars().noneMatch(Character::isLowerCase)) {
            fail.add("须包含小写字母");
         }

         if (p.isRequireDigit() && raw.chars().noneMatch(Character::isDigit)) {
            fail.add("须包含数字");
         }

         if (p.isRequireSpecial() && raw.chars().allMatch(ch -> Character.isLetterOrDigit(ch) || Character.isWhitespace(ch))) {
            fail.add("须包含特殊字符");
         }

         return fail;
      } else {
         fail.add("请填写密码");
         return fail;
      }
   }

   private PasswordPolicy defaults() {
      PasswordPolicy p = new PasswordPolicy();
      p.setId(1L);
      p.setMinLength(8);
      p.setRequireUpper(true);
      p.setRequireLower(true);
      p.setRequireDigit(true);
      p.setRequireSpecial(true);
      p.setIdleTimeoutMinutes(30);
      p.setMaxLifetimeMinutes(480);
      p.setPasswordExpireDays(0);
      OffsetDateTime now = OffsetDateTime.now();
      p.setCreatedAt(now);
      p.setUpdatedAt(now);
      return p;
   }

   private static int intVal(Object raw, int fallback, int min, int max, String err) {
      int v = fallback;
      if (raw instanceof Number n) {
         v = n.intValue();
      } else if (raw != null && !String.valueOf(raw).isBlank()) {
         try {
            v = Integer.parseInt(String.valueOf(raw).trim());
         } catch (NumberFormatException var8) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, err);
         }
      }

      if (v >= min && v <= max) {
         return v;
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, err);
      }
   }

   private static boolean boolVal(Object raw, boolean fallback) {
      if (raw == null) {
         return fallback;
      } else {
         return raw instanceof Boolean b ? b : Boolean.parseBoolean(String.valueOf(raw));
      }
   }

   @Generated
   public PasswordPolicyService(final PasswordPolicyRepository passwordPolicyRepository) {
      this.passwordPolicyRepository = passwordPolicyRepository;
   }
}
