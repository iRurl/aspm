package com.vuln.platform.service;

import com.vuln.platform.domain.NotificationEvent;
import com.vuln.platform.repository.NotificationEventRepository;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class NotificationEventService {
   private static final Map<String, String> PLACEHOLDERS_BY_CODE = Map.of(
      "WORK_ORDER_NEW",
      "ticketNo, title, stageName, itemCount, actorName, remarkLine",
      "WORK_ORDER_REASSIGN",
      "ticketNo, title, stageName, actorName, remarkLine",
      "WORK_ORDER_REASSIGN_FROM",
      "ticketNo, title, stageName, actorName, newAssigneeName",
      "APPROVAL_PENDING",
      "ticketNo, title, fromStageName, toStageName, submitterName, remarkLine",
      "APPROVAL_PASSED",
      "ticketNo, title, fromStageName, toStageName, actorName",
      "APPROVAL_REJECTED",
      "ticketNo, title, fromStageName, toStageName, actorName, remarkLine",
      "WHITELIST_EXPIRING",
      "ruleNo, expiresAt, daysLeft, daysLeftText, reason"
   );
   private final NotificationEventRepository notificationEventRepository;

   @Transactional(
      readOnly = true
   )
   public List<Map<String, Object>> list() {
      return this.notificationEventRepository.findAllByOrderBySortOrderAscCodeAsc().stream().map(this::toView).toList();
   }

   @Transactional(
      readOnly = true
   )
   public Map<String, Object> get(String code) {
      return this.toView(this.require(code));
   }

   @Transactional
   public Map<String, Object> update(String code, Map<String, Object> body) {
      NotificationEvent e = this.require(code);
      if (body.containsKey("enabled")) {
         e.setEnabled(bool(body.get("enabled")));
      }

      if (body.containsKey("skipSelf")) {
         e.setSkipSelf(bool(body.get("skipSelf")));
      }

      String title = str(body.get("titleTemplate"));
      if (title != null) {
         if (title.length() > 256) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "标题模板最长 256 字");
         }

         e.setTitleTemplate(title);
      }

      String bodyTpl = str(body.get("bodyTemplate"));
      if (bodyTpl != null) {
         if (bodyTpl.length() > 2048) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "正文模板最长 2048 字");
         }

         e.setBodyTemplate(bodyTpl);
      }

      if (e.getTitleTemplate() == null || e.getTitleTemplate().isBlank()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请填写标题模板");
      } else if (e.getBodyTemplate() != null && !e.getBodyTemplate().isBlank()) {
         if ("WHITELIST_EXPIRING".equals(e.getCode())) {
            e.setLeadDays(readRange(body.get("leadDays"), e.getLeadDays(), 1, 90, "提前提醒天数"));
            e.setRemindTimes(readRange(body.get("remindTimes"), e.getRemindTimes(), 1, 30, "提醒次数"));
            e.setRemindTargets(targets(body.get("remindTargets"), e.getRemindTargets()));
         }

         e.setUpdatedAt(OffsetDateTime.now());
         return this.toView((NotificationEvent)this.notificationEventRepository.save(e));
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请填写正文模板");
      }
   }

   public Map<String, Object> toView(NotificationEvent e) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("code", e.getCode());
      m.put("name", e.getName());
      m.put("description", e.getDescription());
      m.put("enabled", e.isEnabled());
      m.put("skipSelf", e.isSkipSelf());
      m.put("titleTemplate", e.getTitleTemplate());
      m.put("bodyTemplate", e.getBodyTemplate());
      m.put("placeholders", PLACEHOLDERS_BY_CODE.getOrDefault(e.getCode(), e.getPlaceholders() == null ? "" : e.getPlaceholders()));
      m.put("leadDays", e.getLeadDays());
      m.put("remindTimes", e.getRemindTimes());
      m.put("remindTargets", e.getRemindTargets());
      m.put("sortOrder", e.getSortOrder());
      m.put("updatedAt", e.getUpdatedAt());
      return m;
   }

   private NotificationEvent require(String code) {
      if (code != null && !code.isBlank()) {
         return (NotificationEvent)this.notificationEventRepository
            .findById(code.trim())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "通知事件不存在"));
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "缺少事件编码");
      }
   }

   private static String str(Object v) {
      if (v == null) {
         return null;
      } else {
         String s = String.valueOf(v).trim();
         return !s.isEmpty() && !"null".equalsIgnoreCase(s) ? s : null;
      }
   }

   private static boolean bool(Object v) {
      return v instanceof Boolean b ? b : Boolean.parseBoolean(String.valueOf(v));
   }

   private static int readRange(Object raw, Integer current, int min, int max, String label) {
      if (raw != null && !String.valueOf(raw).isBlank()) {
         int value;
         try {
            value = raw instanceof Number number ? number.intValue() : Integer.parseInt(String.valueOf(raw).trim());
         } catch (NumberFormatException var7) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, label + "不是整数");
         }

         if (value >= min && value <= max) {
            return value;
         } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, label + "须在 " + min + " 到 " + max + " 之间");
         }
      } else {
         int valuex = current == null ? min : current;
         if (valuex >= min && valuex <= max) {
            return valuex;
         } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, label + "须在 " + min + " 到 " + max + " 之间");
         }
      }
   }

   private static String targets(Object raw, String current) {
      String text;
      if (raw instanceof Collection<?> list) {
         text = list.stream().map(String::valueOf).reduce((a, b) -> a + "," + b).orElse("");
      } else {
         text = raw == null ? "" : String.valueOf(raw);
      }

      LinkedHashSet<String> picked = new LinkedHashSet<>();

      for (String part : text.split(",")) {
         String token = part.trim().toUpperCase();
         if ("OWNER".equals(token) || "ADMIN".equals(token) || "CREATOR".equals(token)) {
            picked.add(token);
         }
      }

      if (picked.isEmpty()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请至少选择一类通知对象");
      } else {
         return String.join(",", picked);
      }
   }

   @Generated
   public NotificationEventService(final NotificationEventRepository notificationEventRepository) {
      this.notificationEventRepository = notificationEventRepository;
   }
}
