package com.vuln.platform.ops;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.Locale;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;

@Component
@Order(Integer.MIN_VALUE)
public class OpsSuccessLogFilter extends OncePerRequestFilter {
   private static final int MAX_CHARS = 12000;
   private final OpsFileLogger opsFileLogger;

   public OpsSuccessLogFilter(OpsFileLogger opsFileLogger) {
      this.opsFileLogger = opsFileLogger;
   }

   protected boolean shouldNotFilter(HttpServletRequest request) {
      String path = pathOf(request);
      String method = request.getMethod();
      if (!path.startsWith("/api/") || "OPTIONS".equalsIgnoreCase(method)) {
         return true;
      } else if (!path.startsWith("/api/v1/system/ops-logs")
         && !path.startsWith("/api/v1/auth/captcha")
         && !path.startsWith("/api/v1/auth/me")
         && !path.startsWith("/actuator")) {
         String category = categoryOf(method, path);
         return category == null;
      } else {
         return true;
      }
   }

   protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {
      ContentCachingRequestWrapper wrappedRequest = new ContentCachingRequestWrapper(request, 65536);
      OpsSuccessLogFilter.CappedResponse wrappedResponse = new OpsSuccessLogFilter.CappedResponse(response, 65536);
      long started = System.currentTimeMillis();

      try {
         chain.doFilter(wrappedRequest, wrappedResponse);
      } finally {
         wrappedResponse.finish();
         int status = wrappedResponse.getStatus();
         if (status >= 200 && status < 300) {
            try {
               this.write(wrappedRequest, wrappedResponse, status, System.currentTimeMillis() - started);
            } catch (RuntimeException var16) {
            }
         }
      }
   }

   private void write(ContentCachingRequestWrapper request, OpsSuccessLogFilter.CappedResponse response, int status, long elapsedMs) {
      String path = pathOf(request);
      String method = request.getMethod();
      String category = categoryOf(method, path);
      if (category != null) {
         Object username = request.getAttribute("authUsername");
         StringBuilder out = new StringBuilder();
         out.append("----- ").append(OffsetDateTime.now(OpsFileLogger.ZONE)).append(" -----\n");
         out.append("类别 ").append(OpsCategories.label(category)).append('\n');
         out.append("结果 成功\n");
         out.append("操作人 ").append(username == null ? "未登录" : username).append('\n');
         out.append("来源 ").append(clientIp(request)).append('\n');
         out.append("请求 ").append(method).append(' ').append(path).append('\n');
         String query = request.getQueryString();
         out.append("查询参数\n").append(query != null && !query.isBlank() ? redact(query) : "(无)").append('\n');
         out.append("请求参数\n").append(requestText(request)).append('\n');
         out.append("响应 ").append(status).append(" 耗时 ").append(elapsedMs).append("ms\n");
         out.append("响应内容\n").append(responseText(response)).append('\n');
         this.opsFileLogger.append(category, out.toString());
      }
   }

   static String categoryOf(String method, String path) {
      String p = path.toLowerCase(Locale.ROOT);
      String category;
      if (p.contains("/import")) {
         category = "import";
      } else if (p.contains("/export") || p.contains("/download") || p.contains("/report")) {
         category = "export";
      } else if (p.contains("/query") || p.contains("/search")) {
         category = "query";
      } else if (p.contains("/discovery")
         || p.contains("/scan")
         || p.contains("/sonar")
         || p.contains("/ingest")
         || p.contains("/webhook")
         || p.contains("/open/")
         || p.contains("/gate")) {
         category = "tool";
      } else if (p.contains("/ai") || p.contains("/llm")) {
         category = "ai";
      } else if (p.contains("/work-order") || p.contains("/todo")) {
         category = "workorder";
      } else if (p.contains("/asset") || p.contains("/project") || p.contains("/app-system") || p.contains("/repo") || p.contains("/component")) {
         category = "asset";
      } else if (p.contains("/vuln") || p.contains("/campaign") || p.contains("/regulatory") || p.contains("/whitelist") || p.contains("/baseline")) {
         category = "vuln";
      } else if (p.contains("/auth")) {
         category = "auth";
      } else {
         category = "system";
      }

      return "GET".equalsIgnoreCase(method) && !"export".equals(category) && !"query".equals(category) ? null : category;
   }

   private static String requestText(ContentCachingRequestWrapper request) {
      String type = request.getContentType();
      if (type != null && type.toLowerCase(Locale.ROOT).startsWith("multipart/")) {
         return "[上传文件，约 " + Math.max(request.getContentLengthLong(), 0L) + " 字节]";
      } else {
         byte[] body = request.getContentAsByteArray();
         return body.length == 0 ? "(无请求体)" : clip(redact(new String(body, charset(request.getCharacterEncoding()))));
      }
   }

   private static String responseText(OpsSuccessLogFilter.CappedResponse response) {
      String type = response.getContentType();
      if (type != null) {
         String lower = type.toLowerCase(Locale.ROOT);
         if (lower.contains("octet-stream")
            || lower.contains("spreadsheet")
            || lower.contains("zip")
            || lower.contains("pdf")
            || lower.contains("csv")
            || lower.startsWith("image/")
            || lower.contains("application/vnd")) {
            return "[文件 " + type + "，" + response.total + " 字节]";
         }
      }

      if (response.total == 0L) {
         return "(空)";
      } else {
         String text = new String(response.copy(), StandardCharsets.UTF_8);
         if (response.overflow) {
            text = text + "\n…(响应共 " + response.total + " 字节，日志只保留开头)";
         }

         return clip(redact(text));
      }
   }

   private static String redact(String text) {
      String masked = text.replaceAll(
         "(?i)(\"(?:password|oldPassword|newPassword|token|apiKey|api_key|secret|authorization|access_token|refresh_token|client_secret|defaultPasswordHint)\"\\s*:\\s*\")[^\"]*",
         "$1***"
      );
      return masked.replaceAll("(?i)([?&](?:token|password|access_token|refresh_token|api_key|apikey|secret)=)[^&\\s]*", "$1***");
   }

   private static String clip(String text) {
      return text.length() <= 12000 ? text : text.substring(0, 12000) + "\n…(已截断，原文 " + text.length() + " 字符)";
   }

   private static Charset charset(String encoding) {
      if (encoding != null && !encoding.isBlank()) {
         try {
            return Charset.forName(encoding);
         } catch (Exception var2) {
            return StandardCharsets.UTF_8;
         }
      } else {
         return StandardCharsets.UTF_8;
      }
   }

   private static String pathOf(HttpServletRequest request) {
      String uri = request.getRequestURI();
      String context = request.getContextPath();
      return context != null && !context.isEmpty() && uri.startsWith(context) ? uri.substring(context.length()) : uri;
   }

   private static String clientIp(HttpServletRequest request) {
      String forwarded = request.getHeader("X-Forwarded-For");
      if (forwarded != null && !forwarded.isBlank()) {
         int comma = forwarded.indexOf(44);
         return (comma < 0 ? forwarded : forwarded.substring(0, comma)).trim();
      } else {
         return request.getRemoteAddr();
      }
   }

   private static final class CappedResponse extends HttpServletResponseWrapper {
      private final int max;
      private final ByteArrayOutputStream kept = new ByteArrayOutputStream();
      private long total;
      private boolean overflow;
      private ServletOutputStream stream;
      private PrintWriter writer;

      private CappedResponse(HttpServletResponse response, int max) {
         super(response);
         this.max = max;
      }

      public ServletOutputStream getOutputStream() throws IOException {
         if (this.stream == null) {
            final ServletOutputStream raw = super.getOutputStream();
            this.stream = new ServletOutputStream() {
               public boolean isReady() {
                  return true;
               }

               public void setWriteListener(WriteListener listener) {
               }

               public void write(int b) throws IOException {
                  raw.write(b);
                  CappedResponse.this.total++;
                  if (CappedResponse.this.kept.size() < CappedResponse.this.max) {
                     CappedResponse.this.kept.write(b);
                  } else {
                     CappedResponse.this.overflow = true;
                  }
               }
            };
         }

         return this.stream;
      }

      public PrintWriter getWriter() throws IOException {
         if (this.writer == null) {
            this.writer = new PrintWriter(new OutputStreamWriter(this.getOutputStream(), StandardCharsets.UTF_8));
         }

         return this.writer;
      }

      private void finish() {
         if (this.writer != null) {
            this.writer.flush();
         }
      }

      private byte[] copy() {
         return this.kept.toByteArray();
      }
   }
}
