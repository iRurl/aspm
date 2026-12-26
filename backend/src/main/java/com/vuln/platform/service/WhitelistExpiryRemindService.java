package com.vuln.platform.service;

import com.vuln.platform.domain.AppSubsystem;
import com.vuln.platform.domain.AppSystem;
import com.vuln.platform.domain.NotificationEvent;
import com.vuln.platform.domain.ScopeType;
import com.vuln.platform.domain.SysUser;
import com.vuln.platform.domain.VulnWhitelistRule;
import com.vuln.platform.domain.WhitelistExpiryRemind;
import com.vuln.platform.repository.AppSubsystemRepository;
import com.vuln.platform.repository.AppSystemRepository;
import com.vuln.platform.repository.NotificationEventRepository;
import com.vuln.platform.repository.RoleRepository;
import com.vuln.platform.repository.SysUserRepository;
import com.vuln.platform.repository.UserRoleRepository;
import com.vuln.platform.repository.VulnWhitelistRuleRepository;
import com.vuln.platform.repository.WhitelistExpiryRemindRepository;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WhitelistExpiryRemindService {
   @Generated
   private static final Logger log = LoggerFactory.getLogger(WhitelistExpiryRemindService.class);
   static final String EVENT = "WHITELIST_EXPIRING";
   private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
   private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
   private final NotificationEventRepository notificationEventRepository;
   private final VulnWhitelistRuleRepository ruleRepository;
   private final WhitelistExpiryRemindRepository remindRepository;
   private final SysUserRepository sysUserRepository;
   private final AppSystemRepository appSystemRepository;
   private final AppSubsystemRepository appSubsystemRepository;
   private final RoleRepository roleRepository;
   private final UserRoleRepository userRoleRepository;
   private final InAppNotificationService inAppNotificationService;

   @Transactional
   public int remindDue() {
      NotificationEvent event = (NotificationEvent)this.notificationEventRepository.findById("WHITELIST_EXPIRING").orElse(null);
      if (event != null && event.isEnabled()) {
         int leadDays = event.getLeadDays() == null ? 0 : event.getLeadDays();
         int times = event.getRemindTimes() == null ? 0 : event.getRemindTimes();
         if (leadDays >= 1 && times >= 1) {
            LocalDate today = LocalDate.now(ZONE);
            Set<String> targets = parseTargets(event.getRemindTargets());
            Set<Long> admins = targets.contains("ADMIN") ? this.adminUserIds() : Set.of();
            int sent = 0;

            for (VulnWhitelistRule rule : this.ruleRepository.findByStatusAndExpiresAtIsNotNull("ACTIVE")) {
               if (this.due(rule, today, leadDays, times) && this.send(rule, today, targets, admins)) {
                  sent++;
               }
            }

            return sent;
         } else {
            return 0;
         }
      } else {
         return 0;
      }
   }

   private boolean due(VulnWhitelistRule rule, LocalDate today, int leadDays, int times) {
      if (rule.getExpiresAt() == null) {
         return false;
      } else {
         LocalDate expires = rule.getExpiresAt().atZoneSameInstant(ZONE).toLocalDate();
         long daysLeft = ChronoUnit.DAYS.between(today, expires);
         if (daysLeft >= 0L && daysLeft <= leadDays) {
            long already = this.remindRepository.countByRuleId(rule.getId());
            if (already < times && !this.remindRepository.existsByRuleIdAndSentOn(rule.getId(), today)) {
               int remainingSlots = times - (int)already;
               int threshold = leadDays * remainingSlots / times;
               return daysLeft <= threshold || daysLeft == 0L;
            } else {
               return false;
            }
         } else {
            return false;
         }
      }
   }

   private boolean send(VulnWhitelistRule rule, LocalDate today, Set<String> targets, Set<Long> admins) {
      Set<Long> recipients = this.recipients(rule, targets, admins);
      if (recipients.isEmpty()) {
         return false;
      } else {
         LocalDate expires = rule.getExpiresAt().atZoneSameInstant(ZONE).toLocalDate();
         long daysLeft = ChronoUnit.DAYS.between(today, expires);
         Map<String, String> vars = new LinkedHashMap<>();
         vars.put("ruleNo", rule.getRuleNo() == null ? "" : rule.getRuleNo());
         vars.put("expiresAt", rule.getExpiresAt().atZoneSameInstant(ZONE).format(WHEN));
         vars.put("daysLeft", String.valueOf(daysLeft));
         vars.put("daysLeftText", daysLeft <= 0L ? "今天到期" : daysLeft + " 天");
         vars.put("reason", rule.getReason() == null ? "" : rule.getReason());
         this.inAppNotificationService.notifyEvent("WHITELIST_EXPIRING", recipients, null, null, vars, "/vulnerabilities/whitelist");
         WhitelistExpiryRemind row = new WhitelistExpiryRemind();
         row.setRuleId(rule.getId());
         row.setSentOn(today);
         row.setSentAt(OffsetDateTime.now());
         this.remindRepository.save(row);
         return true;
      }
   }

   private Set<Long> recipients(VulnWhitelistRule rule, Set<String> targets, Set<Long> admins) {
      Set<Long> ids = new LinkedHashSet<>();
      if (targets.contains("OWNER")) {
         Long owner = this.ownerOf(rule);
         if (owner != null) {
            ids.add(owner);
         }
      }

      if (targets.contains("ADMIN")) {
         ids.addAll(admins);
      }

      if (targets.contains("CREATOR") && rule.getCreatedBy() != null) {
         ids.add(rule.getCreatedBy());
      }

      ids.removeIf(id -> {
         SysUser user = (SysUser)this.sysUserRepository.findById(id).orElse(null);
         return user == null || !"ACTIVE".equalsIgnoreCase(user.getStatus());
      });
      return ids;
   }

   private Long ownerOf(VulnWhitelistRule rule) {
      if (rule.getScopeType() == ScopeType.APP_SUBSYSTEM && rule.getScopeAppSubsystemId() != null) {
         AppSubsystem sub = (AppSubsystem)this.appSubsystemRepository.findById(rule.getScopeAppSubsystemId()).orElse(null);
         if (sub == null) {
            return null;
         } else if (sub.getOwnerUserId() != null) {
            return sub.getOwnerUserId();
         } else {
            return sub.getAppSystemId() == null ? null : this.appSystemRepository.findById(sub.getAppSystemId()).map(AppSystem::getOwnerUserId).orElse(null);
         }
      } else {
         return rule.getScopeType() == ScopeType.APP_SYSTEM && rule.getScopeAppSystemId() != null
            ? this.appSystemRepository.findById(rule.getScopeAppSystemId()).map(AppSystem::getOwnerUserId).orElse(null)
            : null;
      }
   }

   private Set<Long> adminUserIds() {
      return this.roleRepository
         .findByCode("PLATFORM_ADMIN")
         .map(
            role -> this.userRoleRepository
               .findByRoleId(role.getId())
               .stream()
               .map(rel -> rel.getUserId())
               .collect(Collectors.toCollection(LinkedHashSet::new))
         )
         .orElseGet(LinkedHashSet::new);
   }

   private static Set<String> parseTargets(String raw) {
      Set<String> targets = new LinkedHashSet<>();
      if (raw != null) {
         for (String part : raw.split(",")) {
            String token = part.trim().toUpperCase();
            if (!token.isEmpty()) {
               targets.add(token);
            }
         }
      }

      if (targets.isEmpty()) {
         targets.add("OWNER");
      }

      return targets;
   }

   @Generated
   public WhitelistExpiryRemindService(
      final NotificationEventRepository notificationEventRepository,
      final VulnWhitelistRuleRepository ruleRepository,
      final WhitelistExpiryRemindRepository remindRepository,
      final SysUserRepository sysUserRepository,
      final AppSystemRepository appSystemRepository,
      final AppSubsystemRepository appSubsystemRepository,
      final RoleRepository roleRepository,
      final UserRoleRepository userRoleRepository,
      final InAppNotificationService inAppNotificationService
   ) {
      this.notificationEventRepository = notificationEventRepository;
      this.ruleRepository = ruleRepository;
      this.remindRepository = remindRepository;
      this.sysUserRepository = sysUserRepository;
      this.appSystemRepository = appSystemRepository;
      this.appSubsystemRepository = appSubsystemRepository;
      this.roleRepository = roleRepository;
      this.userRoleRepository = userRoleRepository;
      this.inAppNotificationService = inAppNotificationService;
   }
}
