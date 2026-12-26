package com.vuln.platform.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

@Configuration
public class UiStaticConfig implements WebMvcConfigurer {
   @Value("${vuln.ui.static-dir:}")
   private String staticDir;

   public void addResourceHandlers(ResourceHandlerRegistry registry) {
      Path dir = this.resolveDir();
      if (dir != null) {
         String location = dir.toUri().toString();
         if (!location.endsWith("/")) {
            location = location + "/";
         }

         registry.addResourceHandler(new String[]{"/**"})
            .addResourceLocations(new String[]{location})
            .resourceChain(true)
            .addResolver(new PathResourceResolver() {
               protected Resource getResource(String resourcePath, Resource locationx) throws IOException {
                  if (UiStaticConfig.reserved(resourcePath)) {
                     return null;
                  } else {
                     String path = resourcePath == null ? "" : resourcePath.replace('\\', '/');
                     if (!path.isBlank() && !"/".equals(path)) {
                        Resource resolved = super.getResource(resourcePath, locationx);
                        if (resolved != null && resolved.exists() && resolved.isReadable()) {
                           try {
                              if (resolved.getFile().isDirectory()) {
                                 return locationx.createRelative("index.html");
                              }
                           } catch (IOException var6) {
                           }

                           return resolved;
                        } else {
                           return locationx.createRelative("index.html");
                        }
                     } else {
                        return locationx.createRelative("index.html");
                     }
                  }
               }
            });
      }
   }

   private Path resolveDir() {
      if (this.staticDir != null && !this.staticDir.isBlank()) {
         Path dir = Path.of(this.staticDir.trim()).toAbsolutePath().normalize();
         return Files.isDirectory(dir) && Files.isRegularFile(dir.resolve("index.html")) ? dir : null;
      } else {
         return null;
      }
   }

   private static boolean reserved(String resourcePath) {
      String p = resourcePath == null ? "" : resourcePath.replace('\\', '/').toLowerCase();
      return p.startsWith("api/")
         || p.equals("api")
         || p.startsWith("actuator")
         || p.startsWith("swagger")
         || p.startsWith("api-docs")
         || p.startsWith("v3/api-docs");
   }
}
