package com.vuln.platform.web;

import com.vuln.platform.domain.ToolInstance;
import com.vuln.platform.repository.ToolInstanceRepository;
import com.vuln.platform.service.DiscoverySyncService;
import com.vuln.platform.web.dto.OpenBatchIngestRequest;
import com.vuln.platform.web.dto.SyncPullResponseDto;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.Locale;
import java.util.Map;
import lombok.Generated;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping({"/api/v1/open"})
public class OpenApiController {
   private final DiscoverySyncService discoverySyncService;
   private final ToolInstanceRepository toolInstanceRepository;

   @PostMapping({"/vulnerabilities/batch"})
   public SyncPullResponseDto batchIngest(@Valid @RequestBody OpenBatchIngestRequest body, HttpServletRequest request) {
      ToolInstance instance = this.toolInstanceRepository
         .findByCode(body.getToolInstanceCode())
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "tool instance not found"));
      this.assertOpenApiKey(instance, request);
      return this.discoverySyncService
         .ingestNormalizedBatch(
            body.getToolInstanceCode(),
            body.getTaskName(),
            body.getItems(),
            body.getDefaultProjectAssetId(),
            body.getDefaultAppSystemId(),
            body.getDefaultAppSubsystemId()
         );
   }

   @PostMapping({"/gate/check"})
   public Map<String, Object> gateCheck(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      String code = body != null && body.get("toolInstanceCode") != null ? String.valueOf(body.get("toolInstanceCode")).trim() : "";
      if (code.isEmpty()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "需要 toolInstanceCode");
      } else {
         ToolInstance instance = this.toolInstanceRepository
            .findByCode(code)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "tool instance not found"));
         this.assertOpenApiKey(instance, request);
         return Map.of("decision", "pass", "message", "开放接口已校验密钥。门禁结论以该工具实例的任务门禁策略为准", "toolInstanceCode", code);
      }
   }

   private void assertOpenApiKey(ToolInstance instance, HttpServletRequest request) {
      if (request.getAttribute("authUserId") == null) {
         String apiKey = request.getHeader("X-Api-Key");
         if (apiKey == null || apiKey.isBlank()) {
            String auth = request.getHeader("Authorization");
            if (auth != null && auth.toLowerCase(Locale.ROOT).startsWith("bearer ")) {
               apiKey = auth.substring(7).trim();
            }
         }

         Map<String, Object> cfg = instance.getAuthConfig();
         Object expected = cfg == null ? null : cfg.get("apiKey");
         if (expected == null) {
            expected = cfg == null ? null : cfg.get("openApiKey");
         }

         if (expected == null || String.valueOf(expected).isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "需要登录或配置工具实例 apiKey / 提供 X-Api-Key");
         } else if (apiKey == null || !apiKey.equals(String.valueOf(expected))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "无效的 Open API Key");
         }
      }
   }

   @Generated
   public OpenApiController(final DiscoverySyncService discoverySyncService, final ToolInstanceRepository toolInstanceRepository) {
      this.discoverySyncService = discoverySyncService;
      this.toolInstanceRepository = toolInstanceRepository;
   }
}
