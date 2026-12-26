package com.vuln.platform.web;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.ResponseEntity.BodyBuilder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class UiRedirectController {
   @Value("${vuln.ui.static-dir:}")
   private String staticDir;
   @Value("${vuln.ui.url:http://127.0.0.1:5173}")
   private String uiUrl;

   @GetMapping({"/"})
   public ResponseEntity<?> home() {
      Resource index = this.packagedIndex();
      if (index != null) {
         return ResponseEntity.ok().contentType(MediaType.TEXT_HTML).body(index);
      } else {
         String target = this.uiUrl.endsWith("/") ? this.uiUrl : this.uiUrl + "/";
         return ((BodyBuilder)ResponseEntity.status(HttpStatus.FOUND).location(URI.create(target))).build();
      }
   }

   private Resource packagedIndex() {
      if (this.staticDir != null && !this.staticDir.isBlank()) {
         Path index = Path.of(this.staticDir.trim()).toAbsolutePath().normalize().resolve("index.html");
         return !Files.isRegularFile(index) ? null : new FileSystemResource(index);
      } else {
         return null;
      }
   }
}
