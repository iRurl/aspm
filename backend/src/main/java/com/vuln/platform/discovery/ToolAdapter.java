package com.vuln.platform.discovery;

import com.vuln.platform.domain.ToolInstance;
import java.util.List;
import java.util.Map;

public interface ToolAdapter {
   String adapterCode();

   default String supportedSourceType() {
      return "SAST";
   }

   void validateConnection(ToolInstance instance);

   ToolAdapter.PullResult pull(ToolInstance instance, List<Map<String, Object>> suppliedPayloads);

   default ToolAdapter.PullResult parseFile(ToolInstance instance, byte[] content, String formatHint) {
      throw new UnsupportedOperationException(this.adapterCode() + " does not support FILE_IMPORT");
   }

   default ToolAdapter.PullResult parseWebhook(ToolInstance instance, Map<String, String> headers, byte[] body) {
      throw new UnsupportedOperationException(this.adapterCode() + " does not support WEBHOOK");
   }

   default List<Map<String, Object>> listRemoteProjects(ToolInstance instance, String query) {
      throw new UnsupportedOperationException(this.adapterCode() + " does not support remote project listing");
   }

   default List<AdapterCapability> listCapabilities() {
      return List.of();
   }

   default Map<String, Object> createRemoteProject(ToolInstance instance, String projectKey, String projectName) {
      throw new UnsupportedOperationException(this.adapterCode() + " does not support remote project creation");
   }

   public record PullResult(List<Map<String, Object>> payloads, String cursor) {
   }
}
