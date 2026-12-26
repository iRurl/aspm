package com.vuln.platform.discovery;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.ContentCachingResponseWrapper;

@Component
@Order(-2147483628)
public class ToolOpenApiLogFilter extends OncePerRequestFilter {
   private final ToolExchangeLogger logger;

   public ToolOpenApiLogFilter(ToolExchangeLogger logger) {
      this.logger = logger;
   }

   protected boolean shouldNotFilter(HttpServletRequest request) {
      String uri = request.getRequestURI();
      return uri == null || !uri.startsWith("/api/v1/open");
   }

   protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
      ContentCachingRequestWrapper req = new ContentCachingRequestWrapper(request);
      ContentCachingResponseWrapper resp = new ContentCachingResponseWrapper(response);
      long start = System.nanoTime();
      String error = null;

      try {
         filterChain.doFilter(req, resp);
      } catch (Exception var24) {
         error = var24.getClass().getSimpleName() + ": " + (var24.getMessage() == null ? "" : var24.getMessage());
         throw var24;
      } finally {
         long elapsed = (System.nanoTime() - start) / 1000000L;
         HttpHeaders requestHeaders = new HttpHeaders();
         Collections.<String>list(req.getHeaderNames()).forEach(name -> requestHeaders.addAll(name, Collections.list(req.getHeaders(name))));
         HttpHeaders responseHeaders = new HttpHeaders();
         resp.getHeaderNames().forEach(name -> responseHeaders.addAll(name, new ArrayList(resp.getHeaders(name))));
         String query = req.getQueryString();
         String raw = req.getRequestURL() + (query != null && !query.isBlank() ? "?" + query : "");
         this.logger
            .http(
               req.getMethod(),
               URI.create(raw),
               requestHeaders,
               req.getContentAsByteArray(),
               resp.getStatus(),
               responseHeaders,
               resp.getContentAsByteArray(),
               elapsed,
               error
            );
         resp.copyBodyToResponse();
      }
   }
}
