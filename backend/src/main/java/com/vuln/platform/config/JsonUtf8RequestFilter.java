package com.vuln.platform.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Integer.MIN_VALUE)
public class JsonUtf8RequestFilter extends OncePerRequestFilter {
   protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
      HttpServletRequest wrapped = request;
      String contentType = request.getContentType();
      if (contentType != null && contentType.toLowerCase().contains("application/json")) {
         wrapped = new HttpServletRequestWrapper(request) {
            public String getCharacterEncoding() {
               return StandardCharsets.UTF_8.name();
            }

            public String getContentType() {
               String ct = super.getContentType();
               if (ct == null) {
                  return "application/json;charset=UTF-8";
               } else {
                  return ct.toLowerCase().contains("charset=") ? ct.replaceAll("(?i)charset=[^;]+", "charset=UTF-8") : ct + ";charset=UTF-8";
               }
            }
         };
         response.setCharacterEncoding(StandardCharsets.UTF_8.name());
      }

      filterChain.doFilter(wrapped, response);
   }
}
