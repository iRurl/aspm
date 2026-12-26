package com.vuln.platform.web;

import com.vuln.platform.domain.SysUser;
import com.vuln.platform.service.InAppNotificationService;
import com.vuln.platform.service.MailNotifyService;
import com.vuln.platform.service.MenuPermissionService;
import com.vuln.platform.service.NotificationEventService;
import com.vuln.platform.service.OpLogService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/api/v1"})
public class NotificationController {
   private final CurrentUserResolver currentUserResolver;
   private final MenuPermissionService menuPermissionService;
   private final NotificationEventService notificationEventService;
   private final InAppNotificationService inAppNotificationService;
   private final MailNotifyService mailNotifyService;
   private final OpLogService opLogService;

   @GetMapping({"/notification-events"})
   public List<Map<String, Object>> listEvents(HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "system.notifications", "system.notifications.edit");
      return this.notificationEventService.list();
   }

   @PutMapping({"/notification-events/{code}"})
   public Map<String, Object> updateEvent(@PathVariable String code, @RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "system.notifications.edit");
      Map<String, Object> saved = this.notificationEventService.update(code, body);
      this.opLogService.info("SYSTEM", "UPDATE_NOTIFY_EVENT", "更新通知事件文案", "code=" + code + ", enabled=" + saved.get("enabled"), op, request);
      return saved;
   }

   @GetMapping({"/system/mail"})
   public Map<String, Object> mail(HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "system.notifications", "system.notifications.edit");
      return this.mailNotifyService.view();
   }

   @PutMapping({"/system/mail"})
   public Map<String, Object> saveMail(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "system.notifications.edit");
      Map<String, Object> saved = this.mailNotifyService.save(body);
      this.opLogService.info("SYSTEM", "UPDATE_MAIL", "更新邮件配置", "enabled=" + saved.get("enabled") + ", host=" + saved.get("host"), op, request);
      return saved;
   }

   @PostMapping({"/system/mail/test"})
   public Map<String, Object> testMail(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "system.notifications.edit");
      this.mailNotifyService.sendTest(body.get("to") == null ? null : String.valueOf(body.get("to")));
      return Map.of("ok", true);
   }

   @GetMapping({"/notifications"})
   public Page<Map<String, Object>> listMine(
      @RequestParam(required = false) String keyword,
      @RequestParam(defaultValue = "ALL") String readStatus,
      @RequestParam(required = false) String eventCode,
      @RequestParam(required = false) String from,
      @RequestParam(required = false) String to,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      HttpServletRequest request
   ) {
      SysUser user = this.currentUserResolver.resolve(request);
      return this.inAppNotificationService.list(user.getId(), keyword, readStatus, eventCode, from, to, page, size);
   }

   @GetMapping({"/notifications/preview"})
   public List<Map<String, Object>> preview(HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      return this.inAppNotificationService.preview(user.getId());
   }

   @GetMapping({"/notifications/unread-count"})
   public Map<String, Object> unreadCount(HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      return Map.of("count", this.inAppNotificationService.unreadCount(user.getId()));
   }

   @PostMapping({"/notifications/{id}/read"})
   public Map<String, Object> markRead(@PathVariable Long id, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      return this.inAppNotificationService.markRead(user.getId(), id);
   }

   @PostMapping({"/notifications/read-all"})
   public Map<String, Object> markAllRead(HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      return this.inAppNotificationService.markAllRead(user.getId());
   }

   @Generated
   public NotificationController(
      final CurrentUserResolver currentUserResolver,
      final MenuPermissionService menuPermissionService,
      final NotificationEventService notificationEventService,
      final InAppNotificationService inAppNotificationService,
      final MailNotifyService mailNotifyService,
      final OpLogService opLogService
   ) {
      this.currentUserResolver = currentUserResolver;
      this.menuPermissionService = menuPermissionService;
      this.notificationEventService = notificationEventService;
      this.inAppNotificationService = inAppNotificationService;
      this.mailNotifyService = mailNotifyService;
      this.opLogService = opLogService;
   }
}
