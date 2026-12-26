package com.vuln.platform.auth;

import jakarta.servlet.http.HttpServletRequest;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import javax.imageio.ImageIO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LoginGuardService {
   private static final String CAPTCHA_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
   private static final int CAPTCHA_LEN = 4;
   private static final Duration CAPTCHA_TTL = Duration.ofMinutes(5L);
   private static final int MAX_CAPTCHA = 2000;
   private final SecureRandom random = new SecureRandom();
   private final ConcurrentHashMap<String, LoginGuardService.Attempt> attempts = new ConcurrentHashMap<>();
   private final ConcurrentHashMap<String, LoginGuardService.Captcha> captchas = new ConcurrentHashMap<>();
   @Value("${vuln.auth.login.captcha-after-failures:1}")
   private int captchaAfterFailures;
   @Value("${vuln.auth.login.lock-after-failures:5}")
   private int lockAfterFailures;
   @Value("${vuln.auth.login.lock-minutes:10}")
   private int lockMinutes;

   public void assertAllowed(String username, String ip, String captchaId, String captchaCode) {
      this.purge();
      String key = attemptKey(username, ip);
      LoginGuardService.Attempt attempt = this.attempts.get(key);
      if (attempt != null && attempt.lockedUntil != null && Instant.now().isBefore(attempt.lockedUntil)) {
         throwFailure(HttpStatus.TOO_MANY_REQUESTS, this.lockMessage(attempt.lockedUntil), true, true);
      }

      if (attempt != null && attempt.lockedUntil != null && !Instant.now().isBefore(attempt.lockedUntil)) {
         this.attempts.remove(key);
         attempt = null;
      }

      if (this.captchaRequired(attempt)) {
         this.verifyCaptcha(captchaId, captchaCode);
      }
   }

   public void recordFailure(String username, String ip) {
      Instant now = Instant.now();
      this.attempts.compute(attemptKey(username, ip), (k, existing) -> {
         int fails = existing == null ? 1 : existing.fails + 1;
         Instant lockedUntil = fails >= Math.max(this.lockAfterFailures, 1) ? now.plus(Duration.ofMinutes(Math.max(this.lockMinutes, 1))) : null;
         return new LoginGuardService.Attempt(fails, lockedUntil);
      });
   }

   public void clear(String username, String ip) {
      this.attempts.remove(attemptKey(username, ip));
   }

   public LoginDeniedException enrichFailure(ResponseStatusException ex, String username, String ip) {
      LoginGuardService.Attempt attempt = this.attempts.get(attemptKey(username, ip));
      boolean locked = attempt != null && attempt.lockedUntil != null && Instant.now().isBefore(attempt.lockedUntil);
      HttpStatus status = locked ? HttpStatus.TOO_MANY_REQUESTS : HttpStatus.valueOf(ex.getStatusCode().value());
      String detail = locked ? this.lockMessage(attempt.lockedUntil) : (ex.getReason() == null ? "用户名/邮箱或密码错误" : ex.getReason());
      return new LoginDeniedException(status, detail, this.captchaRequired(attempt) || this.captchaAfterFailures <= 0, locked);
   }

   public Map<String, Object> issueCaptcha(String username, String ip) {
      this.purge();
      LoginGuardService.Attempt attempt = this.attempts.get(attemptKey(username, ip));
      boolean locked = attempt != null && attempt.lockedUntil != null && Instant.now().isBefore(attempt.lockedUntil);
      LoginGuardService.Captcha captcha = this.createCaptcha();
      Map<String, Object> body = new LinkedHashMap<>();
      body.put("required", this.captchaRequired(attempt) || this.captchaAfterFailures <= 0);
      body.put("locked", locked);
      body.put("lockSecondsRemaining", locked ? Math.max(0L, Duration.between(Instant.now(), attempt.lockedUntil).toSeconds()) : 0L);
      body.put("captchaId", captcha.id);
      body.put("imageBase64", "data:image/png;base64," + captcha.imageBase64);
      return body;
   }

   public static String clientIp(HttpServletRequest request) {
      String forwarded = request.getHeader("X-Forwarded-For");
      if (forwarded != null && !forwarded.isBlank()) {
         int comma = forwarded.indexOf(44);
         String first = (comma < 0 ? forwarded : forwarded.substring(0, comma)).trim();
         if (!first.isEmpty()) {
            return first;
         }
      }

      String ip = request.getRemoteAddr();
      return ip != null && !ip.isBlank() ? ip : "unknown";
   }

   private void verifyCaptcha(String captchaId, String captchaCode) {
      if (captchaId == null || captchaId.isBlank() || captchaCode == null || captchaCode.isBlank()) {
         throwFailure(HttpStatus.BAD_REQUEST, "请输入验证码", true, false);
      }

      LoginGuardService.Captcha captcha = this.captchas.remove(captchaId.trim());
      if (captcha == null || Instant.now().isAfter(captcha.expiresAt)) {
         throwFailure(HttpStatus.BAD_REQUEST, "验证码已失效，请刷新后重试", true, false);
      }

      if (!captcha.code.equalsIgnoreCase(captchaCode.trim())) {
         throwFailure(HttpStatus.BAD_REQUEST, "验证码错误", true, false);
      }
   }

   private boolean captchaRequired(LoginGuardService.Attempt attempt) {
      int threshold = Math.max(this.captchaAfterFailures, 0);
      return threshold == 0 ? true : attempt != null && attempt.fails >= threshold;
   }

   private LoginGuardService.Captcha createCaptcha() {
      if (this.captchas.size() > 2000) {
         this.purge();
      }

      StringBuilder code = new StringBuilder(4);

      for (int i = 0; i < 4; i++) {
         code.append("ABCDEFGHJKLMNPQRSTUVWXYZ23456789".charAt(this.random.nextInt("ABCDEFGHJKLMNPQRSTUVWXYZ23456789".length())));
      }

      String id = UUID.randomUUID().toString().replace("-", "");
      String image = this.renderPng(code.toString());
      LoginGuardService.Captcha captcha = new LoginGuardService.Captcha(id, code.toString(), image, Instant.now().plus(CAPTCHA_TTL));
      this.captchas.put(id, captcha);
      return captcha;
   }

   private String renderPng(String code) {
      int width = 128;
      int height = 40;
      BufferedImage img = new BufferedImage(width, height, 1);
      Graphics2D g = img.createGraphics();

      try {
         g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
         g.setColor(new Color(16, 22, 31));
         g.fillRect(0, 0, width, height);

         for (int i = 0; i < 6; i++) {
            g.setColor(new Color(40 + this.random.nextInt(80), 80 + this.random.nextInt(80), 90 + this.random.nextInt(80)));
            g.drawLine(this.random.nextInt(width), this.random.nextInt(height), this.random.nextInt(width), this.random.nextInt(height));
         }

         g.setFont(new Font("SansSerif", 1, 22));
         FontMetrics fm = g.getFontMetrics();
         int x = 12;

         for (int i = 0; i < code.length(); i++) {
            g.setColor(new Color(180 + this.random.nextInt(50), 200 + this.random.nextInt(40), 220));
            AffineTransform old = g.getTransform();
            double angle = (this.random.nextDouble() - 0.5) * 0.45;
            int y = 28 + this.random.nextInt(4);
            g.rotate(angle, x, y);
            String ch = String.valueOf(code.charAt(i));
            g.drawString(ch, x, y);
            g.setTransform(old);
            x += Math.max(fm.charWidth(code.charAt(i)), 18) + 8;
         }
      } finally {
         g.dispose();
      }

      ByteArrayOutputStream var20 = new ByteArrayOutputStream();

      try {
         ImageIO.write(img, "png", var20);
      } catch (IOException var17) {
         throw new IllegalStateException("无法生成验证码", var17);
      }

      return Base64.getEncoder().encodeToString(var20.toByteArray());
   }

   private void purge() {
      Instant now = Instant.now();
      this.captchas.entrySet().removeIf(e -> now.isAfter(e.getValue().expiresAt));
      Iterator<Entry<String, LoginGuardService.Attempt>> it = this.attempts.entrySet().iterator();

      while (it.hasNext()) {
         LoginGuardService.Attempt a = it.next().getValue();
         if (a.lockedUntil != null && now.isAfter(a.lockedUntil.plus(Duration.ofHours(1L)))) {
            it.remove();
         }
      }
   }

   private String lockMessage(Instant lockedUntil) {
      long minutes = Math.max(1L, Duration.between(Instant.now(), lockedUntil).toMinutes() + 1L);
      return "登录失败次数过多，请 " + minutes + " 分钟后再试";
   }

   private static String attemptKey(String username, String ip) {
      String user = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
      String addr = ip != null && !ip.isBlank() ? ip.trim() : "unknown";
      return addr + "|" + user;
   }

   private static void throwFailure(HttpStatus status, String detail, boolean captchaRequired, boolean locked) {
      throw new LoginDeniedException(status, detail, captchaRequired, locked);
   }

   static {
      System.setProperty("java.awt.headless", "true");
   }

   private record Attempt(int fails, Instant lockedUntil) {
   }

   private record Captcha(String id, String code, String imageBase64, Instant expiresAt) {
   }
}
