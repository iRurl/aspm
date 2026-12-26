package com.vuln.platform.discovery;

import java.util.List;
import java.util.Map;

public record AdapterCapability(
   String id,
   String name,
   String description,
   boolean fixed,
   boolean queryConfigurable,
   String httpMethod,
   String path,
   List<String> editableQueryParams,
   Map<String, Object> defaultQuery
) {
}
