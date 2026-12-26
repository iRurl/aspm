package com.vuln.platform.discovery;

import com.vuln.platform.domain.ToolInstance;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class SarifAdapter implements ToolAdapter {
   private final SarifParser sarifParser;

   @Override
   public String adapterCode() {
      return "sarif";
   }

   @Override
   public String supportedSourceType() {
      return "SAST";
   }

   @Override
   public void validateConnection(ToolInstance instance) {
   }

   @Override
   public ToolAdapter.PullResult pull(ToolInstance instance, List<Map<String, Object>> suppliedPayloads) {
      if (suppliedPayloads != null && !suppliedPayloads.isEmpty()) {
         return new ToolAdapter.PullResult(new ArrayList<>(suppliedPayloads), null);
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "SARIF 适配器请使用文件导入或在请求中提供 payloads");
      }
   }

   @Override
   public ToolAdapter.PullResult parseFile(ToolInstance instance, byte[] content, String formatHint) {
      return new ToolAdapter.PullResult(this.sarifParser.parse(content), null);
   }

   @Generated
   public SarifAdapter(final SarifParser sarifParser) {
      this.sarifParser = sarifParser;
   }
}
