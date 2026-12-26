package com.vuln.platform.auth;

import com.vuln.platform.service.PasswordPolicyService;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class SessionStore {
   private final Map<String, SessionStore.Session> sessions = new ConcurrentHashMap<>();
   private final ObjectProvider<PasswordPolicyService> passwordPolicyProvider;
   @Value("${vuln.auth.session-idle-timeout-minutes:30}")
   private long yamlIdleTimeoutMinutes;
   @Value("${vuln.auth.session-max-lifetime-minutes:480}")
   private long yamlMaxLifetimeMinutes;

   public SessionStore(ObjectProvider<PasswordPolicyService> passwordPolicyProvider) {
      this.passwordPolicyProvider = passwordPolicyProvider;
   }

   public long idleTimeoutMinutes() {
      PasswordPolicyService svc = (PasswordPolicyService)this.passwordPolicyProvider.getIfAvailable();
      return svc != null ? Math.max(1, svc.require().getIdleTimeoutMinutes()) : Math.max(1L, this.yamlIdleTimeoutMinutes);
   }

   public long maxLifetimeMinutes() {
      PasswordPolicyService svc = (PasswordPolicyService)this.passwordPolicyProvider.getIfAvailable();
      return svc != null
         ? Math.max(this.idleTimeoutMinutes(), (long)svc.require().getMaxLifetimeMinutes())
         : Math.max(this.idleTimeoutMinutes(), this.yamlMaxLifetimeMinutes);
   }

   public SessionStore.Session create(Long userId, String username) {
      return this.create(userId, username, false);
   }

   public SessionStore.Session create(Long userId, String username, boolean mustChangePassword) {
      Instant now = Instant.now();
      String token = UUID.randomUUID().toString().replace("-", "");
      SessionStore.Session session = new SessionStore.Session(token, userId, username, now, now, mustChangePassword);
      this.sessions.put(token, session);
      this.purgeExpired(now);
      return session;
   }

   public void clearMustChangePassword(String token) {
      if (token != null && !token.isBlank()) {
         SessionStore.Session session = this.sessions.get(token);
         if (session != null) {
            session.setMustChangePassword(false);
         }
      }
   }

   public Optional<SessionStore.Session> find(String token) {
      if (token != null && !token.isBlank()) {
         SessionStore.Session session = this.sessions.get(token);
         if (session == null) {
            return Optional.empty();
         } else {
            Instant now = Instant.now();
            String reason = this.expiryReason(session, now);
            if (reason != null) {
               this.sessions.remove(token, session);
               throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, reason);
            } else {
               session.touch(now);
               return Optional.of(session);
            }
         }
      } else {
         return Optional.empty();
      }
   }

   public Optional<SessionStore.Session> peek(String token) {
      if (token != null && !token.isBlank()) {
         SessionStore.Session session = this.sessions.get(token);
         if (session == null) {
            return Optional.empty();
         } else {
            Instant now = Instant.now();
            if (this.expiryReason(session, now) != null) {
               this.sessions.remove(token, session);
               return Optional.empty();
            } else {
               return Optional.of(session);
            }
         }
      } else {
         return Optional.empty();
      }
   }

   public Instant idleDeadline(SessionStore.Session session) {
      return session.lastAccessAt().plus(Duration.ofMinutes(this.idleTimeoutMinutes()));
   }

   public Instant absoluteDeadline(SessionStore.Session session) {
      return session.createdAt().plus(Duration.ofMinutes(this.maxLifetimeMinutes()));
   }

   public Instant effectiveDeadline(SessionStore.Session session) {
      Instant idle = this.idleDeadline(session);
      Instant abs = this.absoluteDeadline(session);
      return idle.isBefore(abs) ? idle : abs;
   }

   public void remove(String token) {
      if (token != null) {
         this.sessions.remove(token);
      }
   }

   private String expiryReason(SessionStore.Session session, Instant now) {
      if (now.isAfter(this.absoluteDeadline(session))) {
         return "登录已超过最长有效期，请重新登录";
      } else {
         return now.isAfter(this.idleDeadline(session)) ? "会话已超时（长时间未操作），请重新登录" : null;
      }
   }

   private void purgeExpired(Instant now) {
      Iterator<Entry<String, SessionStore.Session>> it = this.sessions.entrySet().iterator();

      while (it.hasNext()) {
         Entry<String, SessionStore.Session> e = it.next();
         if (this.expiryReason(e.getValue(), now) != null) {
            it.remove();
         }
      }
   }

   public static final class Session {
      private final String token;
      private final Long userId;
      private final String username;
      private final Instant createdAt;
      private volatile Instant lastAccessAt;
      private volatile boolean mustChangePassword;

      public Session(String token, Long userId, String username, Instant createdAt, Instant lastAccessAt, boolean mustChangePassword) {
         this.token = token;
         this.userId = userId;
         this.username = username;
         this.createdAt = createdAt;
         this.lastAccessAt = lastAccessAt;
         this.mustChangePassword = mustChangePassword;
      }

      public String token() {
         return this.token;
      }

      public Long userId() {
         return this.userId;
      }

      public String username() {
         return this.username;
      }

      public Instant createdAt() {
         return this.createdAt;
      }

      public Instant lastAccessAt() {
         return this.lastAccessAt;
      }

      void touch(Instant now) {
         this.lastAccessAt = now;
      }

      public boolean mustChangePassword() {
         return this.mustChangePassword;
      }

      void setMustChangePassword(boolean mustChangePassword) {
         this.mustChangePassword = mustChangePassword;
      }
   }
}
