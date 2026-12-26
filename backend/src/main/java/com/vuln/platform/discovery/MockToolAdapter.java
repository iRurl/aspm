package com.vuln.platform.discovery;

import com.vuln.platform.domain.ToolInstance;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class MockToolAdapter implements ToolAdapter {
   @Override
   public String adapterCode() {
      return "mock";
   }

   @Override
   public void validateConnection(ToolInstance instance) {
   }

   @Override
   public ToolAdapter.PullResult pull(ToolInstance instance, List<Map<String, Object>> suppliedPayloads) {
      if (suppliedPayloads != null && !suppliedPayloads.isEmpty()) {
         return new ToolAdapter.PullResult(new ArrayList<>(suppliedPayloads), null);
      } else {
         List<Map<String, Object>> demo = List.of(
            Map.of(
               "key",
               "mock-issue-1",
               "message",
               "Mock SQL Injection",
               "severity",
               "HIGH",
               "rule",
               "MOCK-SQL-01",
               "component",
               "com.demo.TransferService",
               "type",
               "VULNERABILITY",
               "projectAssetId",
               1,
               "appSystemId",
               1,
               "appSubsystemId",
               1
            )
         );
         return new ToolAdapter.PullResult(demo, null);
      }
   }
}
