package com.vuln.platform.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vuln.platform.auth.AuthInterceptor;
import java.nio.charset.StandardCharsets;
import java.util.List;
import lombok.Generated;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {
   private final AuthInterceptor authInterceptor;
   private final ObjectMapper objectMapper;

   public void addInterceptors(InterceptorRegistry registry) {
      registry.addInterceptor(this.authInterceptor).addPathPatterns(new String[]{"/api/**"});
   }

   public void extendMessageConverters(List<HttpMessageConverter<?>> converters) {
      for (int i = 0; i < converters.size(); i++) {
         HttpMessageConverter<?> converter = converters.get(i);
         if (converter instanceof MappingJackson2HttpMessageConverter) {
            converters.set(i, new Utf8Jackson2HttpMessageConverter(this.objectMapper));
         } else if (converter instanceof StringHttpMessageConverter stringConverter) {
            stringConverter.setDefaultCharset(StandardCharsets.UTF_8);
         }
      }
   }

   @Bean
   public CorsFilter corsFilter() {
      CorsConfiguration config = new CorsConfiguration();
      config.setAllowCredentials(true);
      config.setAllowedOriginPatterns(List.of("http://127.0.0.1:*", "http://localhost:*"));
      config.setAllowedHeaders(List.of("*"));
      config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
      UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
      source.registerCorsConfiguration("/**", config);
      return new CorsFilter(source);
   }

   @Generated
   public WebConfig(final AuthInterceptor authInterceptor, final ObjectMapper objectMapper) {
      this.authInterceptor = authInterceptor;
      this.objectMapper = objectMapper;
   }
}
