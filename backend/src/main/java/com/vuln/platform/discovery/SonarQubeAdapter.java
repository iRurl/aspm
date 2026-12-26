package com.vuln.platform.discovery;

import com.vuln.platform.domain.ToolInstance;
import java.net.ConnectException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClient.Builder;
import org.springframework.web.client.RestClient.RequestBodySpec;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriBuilder;

@Component
public class SonarQubeAdapter implements ToolAdapter {
   private final Builder restClientBuilder;

   public SonarQubeAdapter(Builder restClientBuilder) {
      this.restClientBuilder = restClientBuilder;
   }

   @Override
   public String adapterCode() {
      return "sonarqube";
   }

   @Override
   public String supportedSourceType() {
      return "SAST";
   }

   @Override
   public void validateConnection(ToolInstance instance) {
      String base = requireBaseUrl(instance);
      if (!isDemoConfig(instance)) {
         String token = tokenOf(instance);
         if (token != null && !token.isBlank()) {
            try {
               ResponseEntity<Map> resp = this.client(base, token).get().uri("/api/system/status", new Object[0]).retrieve().toEntity(Map.class);
               if (!resp.getStatusCode().is2xxSuccessful()) {
                  throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "SonarQube 连接失败: HTTP " + resp.getStatusCode().value());
               }
            } catch (ResponseStatusException var5) {
               throw var5;
            } catch (RestClientException var6) {
               throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, friendlyConnectError(base, var6));
            } catch (Exception var7) {
               throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, friendlyConnectError(base, var7));
            }
         } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请配置 SonarQube Token（auth_config.token）");
         }
      }
   }

   public static boolean isDemoConfig(ToolInstance instance) {
      Map<String, Object> auth = instance.getAuthConfig();
      if (auth != null) {
         Object demo = auth.get("demo");
         if (Boolean.TRUE.equals(demo) || "true".equalsIgnoreCase(String.valueOf(demo))) {
            return true;
         }
      }

      String token = tokenOf(instance);
      return token != null && "demo".equalsIgnoreCase(token);
   }

   static String friendlyConnectError(String baseUrl, Throwable e) {
      Throwable root = e;

      while (root.getCause() != null && root.getCause() != root) {
         root = root.getCause();
      }

      String detail = root.getMessage() != null ? root.getMessage() : e.getMessage();
      String lower = detail == null ? "" : detail.toLowerCase(Locale.ROOT);
      if (root instanceof ConnectException
         || lower.contains("connection refused")
         || lower.contains("connect timed out")
         || lower.contains("connection timed out")
         || lower.contains("no route to host")
         || lower.contains("i/o error")
         || lower.contains("failed to connect")) {
         return "无法连接到 SonarQube（" + baseUrl + "）。请确认服务已启动，并在「编辑」中填写正确的地址与 Token。";
      } else {
         return detail != null && !detail.isBlank() && !"null".equalsIgnoreCase(detail.trim())
            ? "SonarQube 连接失败: " + detail
            : "无法连接到 SonarQube（" + baseUrl + "）。请检查网络与地址配置。";
      }
   }

   @Override
   public List<Map<String, Object>> listRemoteProjects(ToolInstance instance, String query) {
      if (isDemoConfig(instance)) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "演示配置无法拉取项目列表，请先填写真实 Token");
      } else {
         String base = requireBaseUrl(instance);
         String token = tokenOf(instance);
         if (token != null && !token.isBlank()) {
            RestClient client = this.client(base, token);
            List<Map<String, Object>> out = new ArrayList<>();
            int page = 1;
            int pageSize = 100;
            String q = query == null ? "" : query.trim();

            List<Map<String, Object>> comps;
            int totalCount;
            do {
               int p = page;

               Map<String, Object> body;
               try {
                  body = (Map<String, Object>)client.get().uri(ub -> {
                     UriBuilder b = ub.path("/api/projects/search").queryParam("ps", new Object[]{pageSize}).queryParam("p", new Object[]{p});
                     if (!q.isEmpty()) {
                        b = b.queryParam("q", new Object[]{q});
                     }

                     return b.build(new Object[0]);
                  }).retrieve().body(Map.class);
               } catch (RestClientException var16) {
                  throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "SonarQube 项目列表拉取失败: " + var16.getMessage());
               }

               if (body == null) {
                  break;
               }

               comps = (List<Map<String, Object>>)body.getOrDefault("components", List.of());

               for (Map<String, Object> c : comps) {
                  Map<String, Object> row = new LinkedHashMap<>();
                  row.put("key", str(c.get("key")));
                  row.put("name", str(c.get("name")) != null ? str(c.get("name")) : str(c.get("key")));
                  row.put("qualifier", str(c.get("qualifier")));
                  row.put("visibility", str(c.get("visibility")));
                  out.add(row);
               }

               totalCount = pagingTotal(body) instanceof Number n ? n.intValue() : comps.size();
            } while (page * pageSize < totalCount && !comps.isEmpty() && ++page <= 50);

            return out;
         } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请配置 SonarQube Token（auth_config.token）");
         }
      }
   }

   private static Object pagingTotal(Map<String, Object> body) {
      return body.get("paging") instanceof Map<?, ?> map ? map.get("total") : body.get("total");
   }

   @Override
   public ToolAdapter.PullResult pull(ToolInstance instance, List<Map<String, Object>> suppliedPayloads) {
      if (suppliedPayloads != null && !suppliedPayloads.isEmpty()) {
         Map<String, Object> auth0 = instance.getAuthConfig() == null ? Map.of() : instance.getAuthConfig();
         SonarQubeAdapter.QueryPlan plan0 = resolveQueryPlan(auth0);
         return new ToolAdapter.PullResult(filterByPlatformSeverity(this.normalizeAll(suppliedPayloads), plan0.severities), null);
      } else if (isDemoConfig(instance)) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "演示配置无法拉取 Issue，请先填写真实 Token");
      } else {
         String base = requireBaseUrl(instance);
         String token = tokenOf(instance);
         if (token != null && !token.isBlank()) {
            Map<String, Object> auth = instance.getAuthConfig() == null ? Map.of() : instance.getAuthConfig();
            List<String> projectKeys = stringList(auth.get("projectKeys"));
            String branch = str(auth.get("branch"));
            SonarQubeAdapter.QueryPlan plan = resolveQueryPlan(auth);
            String updatedAfter = instance.getSyncCursor();
            List<Map<String, Object>> all = new ArrayList<>();
            String newestUpdate = updatedAfter;
            RestClient client = this.client(base, token);
            if (!plan.issueTypes.isEmpty()) {
               SonarQubeAdapter.PullSlice issues = this.pullIssues(
                  client, projectKeys, branch, plan.issueTypes, plan.issueStatuses, plan.severities, updatedAfter
               );
               all.addAll(filterByPlatformSeverity(issues.items, plan.severities));
               newestUpdate = maxCursor(updatedAfter, issues.newestUpdate);
            }

            if (plan.includeHotspots) {
               SonarQubeAdapter.PullSlice hotspots = this.pullHotspots(client, projectKeys, branch, plan.hotspotStatuses, updatedAfter);
               all.addAll(filterByPlatformSeverity(hotspots.items, plan.severities));
               newestUpdate = maxCursor(newestUpdate, hotspots.newestUpdate);
            }

            return new ToolAdapter.PullResult(all, newestUpdate);
         } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请配置 SonarQube Token（auth_config.token）");
         }
      }
   }

   @Override
   public List<AdapterCapability> listCapabilities() {
      return List.of(
         new AdapterCapability("testConnection", "试连接", "探测 Sonar 服务状态", true, false, "GET", "/api/system/status", List.of(), Map.of()),
         new AdapterCapability("listProjects", "查询项目", "列出可同步的 Sonar 项目", true, false, "GET", "/api/projects/search", List.of("q"), Map.of()),
         new AdapterCapability(
            "createProject", "创建项目", "按 projectKey/name 创建本地项目（逻辑固定）", true, false, "POST", "/api/projects/create", List.of("project", "name"), Map.of()
         ),
         new AdapterCapability(
            "pullIssues",
            "拉取 Issue",
            "拉取安全类 Issue（查询条件可配）",
            false,
            true,
            "GET",
            "/api/issues/search",
            List.of("types", "statuses", "severities", "includeHotspots"),
            Map.of(
               "types",
               List.of("VULNERABILITY"),
               "statuses",
               List.of("OPEN", "CONFIRMED", "REOPENED"),
               "severities",
               List.of("CRITICAL", "HIGH", "MEDIUM", "LOW"),
               "includeHotspots",
               true
            )
         ),
         new AdapterCapability(
            "pullHotspots",
            "拉取 Hotspot",
            "拉取 Security Hotspot（查询条件可配；级别在拉取后按平台等级二次过滤）",
            false,
            true,
            "GET",
            "/api/hotspots/search",
            List.of("status", "severities"),
            Map.of("status", List.of("TO_REVIEW"), "severities", List.of("CRITICAL", "HIGH", "MEDIUM", "LOW"))
         )
      );
   }

   @Override
   public Map<String, Object> createRemoteProject(ToolInstance instance, String projectKey, String projectName) {
      if (isDemoConfig(instance)) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "演示配置无法创建项目，请先填写真实 Token");
      } else {
         String key = str(projectKey);
         if (key == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "projectKey required");
         } else {
            String name = str(projectName) != null ? str(projectName) : key;
            String base = requireBaseUrl(instance);
            String token = tokenOf(instance);
            if (token != null && !token.isBlank()) {
               try {
                  String form = "project=" + urlEncode(key) + "&name=" + urlEncode(name);
                  ((RequestBodySpec)this.client(base, token).post().uri("/api/projects/create", new Object[0]))
                     .contentType(new MediaType(MediaType.APPLICATION_FORM_URLENCODED, StandardCharsets.UTF_8))
                     .body(form)
                     .retrieve()
                     .toBodilessEntity();
               } catch (RestClientException var10) {
                  String msg = var10.getMessage() == null ? "" : var10.getMessage();
                  if (!msg.toLowerCase(Locale.ROOT).contains("already") && !msg.contains("exists")) {
                     throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "SonarQube 创建项目失败: " + var10.getMessage());
                  }
               }

               Map<String, Object> out = new LinkedHashMap<>();
               out.put("key", key);
               out.put("name", name);
               return out;
            } else {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请配置 SonarQube Token（auth_config.token）");
            }
         }
      }
   }

   public String waitForCeTask(ToolInstance instance, String ceTaskId, long timeoutMs, long pollIntervalMs) {
      if (ceTaskId == null || ceTaskId.isBlank()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "ceTaskId required");
      } else if (isDemoConfig(instance)) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "演示配置无法查询 CE 任务");
      } else {
         String base = requireBaseUrl(instance);
         String token = tokenOf(instance);
         if (token != null && !token.isBlank()) {
            RestClient client = this.client(base, token);
            long deadline = System.currentTimeMillis() + Math.max(timeoutMs, 10000L);
            long interval = Math.max(pollIntervalMs, 2000L);

            while (System.currentTimeMillis() < deadline) {
               try {
                  Map<?, ?> body = (Map<?, ?>)client.get().uri("/api/ce/task?id={id}", new Object[]{ceTaskId.trim()}).retrieve().body(Map.class);
                  if ((body == null ? null : body.get("task")) instanceof Map<?, ?> task) {
                     String status = str(task.get("status"));
                     if (status != null) {
                        String upper = status.toUpperCase(Locale.ROOT);
                        if ("SUCCESS".equals(upper) || "FAILED".equals(upper) || "CANCELED".equals(upper)) {
                           if (!"FAILED".equals(upper) && !"CANCELED".equals(upper)) {
                              return upper;
                           }

                           String err = str(task.get("errorMessage"));
                           throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Sonar CE 任务" + upper + (err != null ? ": " + err : ""));
                        }
                     }
                  }
               } catch (ResponseStatusException var21) {
                  throw var21;
               } catch (RestClientException var22) {
                  throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "查询 CE 任务失败: " + var22.getMessage());
               }

               try {
                  Thread.sleep(interval);
               } catch (InterruptedException var20) {
                  Thread.currentThread().interrupt();
                  throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "等待 CE 任务被中断");
               }
            }

            throw new ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT, "等待 Sonar CE 任务超时（" + timeoutMs / 60000L + " 分钟）");
         } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请配置 SonarQube Token（auth_config.token）");
         }
      }
   }

   static SonarQubeAdapter.QueryPlan resolveQueryPlan(Map<String, Object> auth) {
      Map<String, Object> overrides = Map.of();
      if (auth.get("queryOverrides") instanceof Map<?, ?> m) {
         Map<String, Object> tmp = new LinkedHashMap<>();
         m.forEach((k, v) -> tmp.put(String.valueOf(k), v));
         overrides = tmp;
      }

      Map<String, Object> pullIssues = mapChild(overrides, "pullIssues");
      Map<String, Object> pullHotspots = mapChild(overrides, "pullHotspots");
      Set<String> types = new LinkedHashSet<>();
      Object typesObj = pullIssues.get("types");
      if (typesObj != null) {
         types.addAll(stringList(typesObj).stream().map(s -> s.toUpperCase(Locale.ROOT)).toList());
      } else if (auth.get("issueTypes") != null) {
         types.addAll(parseIssueTypes(str(auth.get("issueTypes"))));
      } else {
         types.add("VULNERABILITY");
      }

      boolean includeHotspots = true;
      if (pullIssues.containsKey("includeHotspots")) {
         Object ih = pullIssues.get("includeHotspots");
         includeHotspots = Boolean.TRUE.equals(ih) || "true".equalsIgnoreCase(String.valueOf(ih));
      } else if (types.contains("SECURITY_HOTSPOT") || types.contains("HOTSPOT")) {
         includeHotspots = true;
      }

      types.remove("SECURITY_HOTSPOT");
      types.remove("HOTSPOT");
      List<String> issueStatuses = stringList(pullIssues.get("statuses"));
      if (issueStatuses.isEmpty()) {
         issueStatuses = List.of("OPEN", "CONFIRMED", "REOPENED");
      } else {
         issueStatuses = issueStatuses.stream().map(s -> s.toUpperCase(Locale.ROOT)).toList();
      }

      List<String> severities = stringList(pullIssues.get("severities"));
      if (severities.isEmpty()) {
         severities = stringList(pullHotspots.get("severities"));
      }

      if (severities.isEmpty()) {
         severities = List.of("CRITICAL", "HIGH", "MEDIUM", "LOW");
      } else {
         severities = severities.stream()
            .map(s -> s.trim().toUpperCase(Locale.ROOT))
            .filter(s -> Set.of("CRITICAL", "HIGH", "MEDIUM", "LOW").contains(s))
            .distinct()
            .toList();
         if (severities.isEmpty()) {
            severities = List.of("CRITICAL", "HIGH", "MEDIUM", "LOW");
         }
      }

      List<String> hotspotStatuses = stringList(pullHotspots.get("status"));
      if (hotspotStatuses.isEmpty()) {
         hotspotStatuses = stringList(pullHotspots.get("statuses"));
      }

      if (hotspotStatuses.isEmpty()) {
         hotspotStatuses = List.of("TO_REVIEW");
      } else {
         hotspotStatuses = hotspotStatuses.stream()
            .flatMap(s -> Arrays.stream(s.split("\\s*,\\s*")))
            .map(s -> s.trim().toUpperCase(Locale.ROOT))
            .filter(s -> "TO_REVIEW".equals(s) || "REVIEWED".equals(s))
            .distinct()
            .toList();
         if (hotspotStatuses.isEmpty()) {
            hotspotStatuses = List.of("TO_REVIEW");
         }
      }

      Set<String> issueTypes = types.stream()
         .filter(t -> "VULNERABILITY".equals(t) || "BUG".equals(t) || "CODE_SMELL".equals(t))
         .collect(Collectors.toCollection(LinkedHashSet::new));
      return new SonarQubeAdapter.QueryPlan(issueTypes, issueStatuses, includeHotspots, hotspotStatuses, severities);
   }

   private static Map<String, Object> mapChild(Map<String, Object> parent, String key) {
      if (parent.get(key) instanceof Map<?, ?> m) {
         LinkedHashMap out = new LinkedHashMap();
         m.forEach((k, val) -> out.put(String.valueOf(k), val));
         return out;
      } else {
         return Map.of();
      }
   }

   private static String issueTypesForSearch(Set<String> typeSet) {
      List<String> types = new ArrayList<>();
      if (typeSet.contains("VULNERABILITY")) {
         types.add("VULNERABILITY");
      }

      if (typeSet.contains("BUG")) {
         types.add("BUG");
      }

      if (typeSet.contains("CODE_SMELL")) {
         types.add("CODE_SMELL");
      }

      return String.join(",", types);
   }

   private static Set<String> parseIssueTypes(String types) {
      return types != null && !types.isBlank()
         ? stringList(types).stream().map(s -> s.trim().toUpperCase(Locale.ROOT)).filter(s -> !s.isEmpty()).collect(Collectors.toSet())
         : Set.of("VULNERABILITY", "SECURITY_HOTSPOT");
   }

   private SonarQubeAdapter.PullSlice pullIssues(
      RestClient client,
      List<String> projectKeys,
      String branch,
      Set<String> types,
      List<String> statuses,
      List<String> platformSeverities,
      String updatedAfter
   ) {
      String typesParam = issueTypesForSearch(types);
      if (typesParam.isEmpty()) {
         return new SonarQubeAdapter.PullSlice(List.of(), updatedAfter);
      } else {
         String statusParam = statuses != null && !statuses.isEmpty() ? String.join(",", statuses) : "OPEN,CONFIRMED,REOPENED";
         List<String> sonarSevs = toSonarSeverities(platformSeverities);
         boolean filterSeverity = !isAllPlatformSeverities(platformSeverities) && !sonarSevs.isEmpty();
         String severityParam = filterSeverity ? String.join(",", sonarSevs) : null;
         int pageSize = 500;
         int page = 1;
         List<Map<String, Object>> all = new ArrayList<>();
         String newestUpdate = updatedAfter;
         boolean omitSeveritiesParam = false;

         List<Map<String, Object>> issues;
         int totalCount;
         do {
            Map<String, Object> body;
            while (true) {
               int p = page;
               boolean omitSev = omitSeveritiesParam;

               try {
                  body = (Map<String, Object>)client.get()
                     .uri(
                        ub -> {
                           UriBuilder b = ub.path("/api/issues/search")
                              .queryParam("ps", new Object[]{pageSize})
                              .queryParam("p", new Object[]{p})
                              .queryParam("types", new Object[]{typesParam})
                              .queryParam("statuses", new Object[]{statusParam});
                           if (!omitSev && severityParam != null) {
                              b = b.queryParam("severities", new Object[]{severityParam});
                           }

                           if (branch != null && !branch.isBlank()) {
                              b = b.queryParam("branch", new Object[]{branch});
                           }

                           if (updatedAfter != null && !updatedAfter.isBlank()) {
                              b = b.queryParam("sinceLeakPeriod", new Object[]{"false"})
                                 .queryParam("createdAfter", new Object[]{updatedAfter.length() >= 10 ? updatedAfter.substring(0, 10) : updatedAfter});
                           }

                           if (!projectKeys.isEmpty()) {
                              b = b.queryParam("componentKeys", new Object[]{String.join(",", projectKeys)});
                           }

                           return b.build(new Object[0]);
                        }
                     )
                     .retrieve()
                     .body(Map.class);
                  break;
               } catch (RestClientException var24) {
                  if (omitSeveritiesParam || severityParam == null) {
                     throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "SonarQube Issue 拉取失败: " + var24.getMessage());
                  }

                  omitSeveritiesParam = true;
                  page = 1;
                  all.clear();
                  newestUpdate = updatedAfter;
               }
            }

            if (body == null) {
               break;
            }

            issues = (List<Map<String, Object>>)body.getOrDefault("issues", List.of());

            for (Map<String, Object> issue : issues) {
               all.add(this.normalizeIssue(issue));
               newestUpdate = maxCursor(newestUpdate, str(issue.get("updateDate")));
            }

            Number total = (Number)body.get("total");
            totalCount = total == null ? issues.size() : total.intValue();
         } while (page * pageSize < totalCount && !issues.isEmpty() && ++page <= 200);

         return new SonarQubeAdapter.PullSlice(all, newestUpdate);
      }
   }

   private SonarQubeAdapter.PullSlice pullHotspots(
      RestClient client, List<String> projectKeys, String branch, List<String> hotspotStatuses, String updatedAfter
   ) {
      List<Map<String, Object>> all = new ArrayList<>();
      String newestUpdate = updatedAfter;
      List<String> keys = new ArrayList<>(projectKeys);
      if (keys.isEmpty()) {
         try {
            for (int page = 1; keys.size() < 50; page++) {
               Map<String, Object> body = (Map<String, Object>)client.get()
                  .uri("/api/projects/search?ps=50&p=" + page, new Object[0])
                  .retrieve()
                  .body(Map.class);
               if (body == null) {
                  break;
               }

               List<Map<String, Object>> comps = (List<Map<String, Object>>)body.getOrDefault("components", List.of());

               for (Map<String, Object> c : comps) {
                  String k = str(c.get("key"));
                  if (k != null) {
                     keys.add(k);
                  }

                  if (keys.size() >= 50) {
                     break;
                  }
               }

               int totalCount = pagingTotal(body) instanceof Number n ? n.intValue() : comps.size();
               if (page * 50 >= totalCount || comps.isEmpty()) {
                  break;
               }
            }
         } catch (RestClientException var25) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "SonarQube Hotspot 拉取前获取项目失败: " + var25.getMessage());
         }
      }

      if (keys.isEmpty()) {
         return new SonarQubeAdapter.PullSlice(all, updatedAfter);
      } else {
         List<String> statuses = hotspotStatuses != null && !hotspotStatuses.isEmpty() ? hotspotStatuses : List.of("TO_REVIEW");

         for (String projectKey : keys) {
            for (String status : statuses) {
               int page = 1;
               int pageSize = 500;

               List<Map<String, Object>> hotspots;
               int totalCount;
               do {
                  int p = page;

                  Map<String, Object> bodyx;
                  try {
                     bodyx = (Map<String, Object>)client.get()
                        .uri(
                           ub -> {
                              UriBuilder b = ub.path("/api/hotspots/search")
                                 .queryParam("ps", new Object[]{pageSize})
                                 .queryParam("p", new Object[]{p})
                                 .queryParam("status", new Object[]{status})
                                 .queryParam("project", new Object[]{projectKey})
                                 .queryParam("projectKey", new Object[]{projectKey});
                              if (branch != null && !branch.isBlank()) {
                                 b = b.queryParam("branch", new Object[]{branch});
                              }

                              return b.build(new Object[0]);
                           }
                        )
                        .retrieve()
                        .body(Map.class);
                  } catch (RestClientException var24) {
                     throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "SonarQube Hotspot 拉取失败: " + var24.getMessage());
                  }

                  if (bodyx == null) {
                     break;
                  }

                  hotspots = (List<Map<String, Object>>)bodyx.getOrDefault("hotspots", List.of());

                  for (Map<String, Object> hs : hotspots) {
                     String created = str(hs.get("creationDate"));
                     String updated = str(hs.get("updateDate"));
                     if (updatedAfter != null && !updatedAfter.isBlank()) {
                        String cmp = updated != null ? updated : created;
                        if (cmp != null && cmp.compareTo(updatedAfter) < 0) {
                           continue;
                        }
                     }

                     all.add(this.normalizeHotspot(hs));
                     newestUpdate = maxCursor(newestUpdate, updated != null ? updated : created);
                  }

                  totalCount = pagingTotal(bodyx) instanceof Number n ? n.intValue() : hotspots.size();
               } while (page * pageSize >= totalCount || hotspots.isEmpty() || ++page > 200);
            }
         }

         return new SonarQubeAdapter.PullSlice(all, newestUpdate);
      }
   }

   private List<Map<String, Object>> normalizeAll(List<Map<String, Object>> raw) {
      List<Map<String, Object>> out = new ArrayList<>();

      for (Map<String, Object> m : raw) {
         if (!"SECURITY_HOTSPOT".equalsIgnoreCase(str(m.get("type"))) && !m.containsKey("vulnerabilityProbability")) {
            out.add(this.normalizeIssue(m));
         } else {
            out.add(this.normalizeHotspot(m));
         }
      }

      return out;
   }

   private Map<String, Object> normalizeIssue(Map<String, Object> issue) {
      Map<String, Object> m = new LinkedHashMap<>();
      String key = str(issue.get("key"));
      String project = str(issue.get("project"));
      m.put("key", project != null && key != null && !key.contains(":") ? project + ":" + key : key);
      m.put("message", str(issue.get("message")) != null ? str(issue.get("message")) : str(issue.get("title")));
      m.put("severity", mapSeverity(str(issue.get("severity"))));
      m.put("rule", str(issue.get("rule")));
      String component = str(issue.get("component"));
      Object line = issue.get("line");
      if (component != null && line != null) {
         m.put("component", component + ":" + line);
      } else if (component != null) {
         m.put("component", component);
      } else {
         m.put("component", str(issue.get("location")));
      }

      m.put("type", str(issue.get("type")) != null ? str(issue.get("type")) : "VULNERABILITY");
      if (project != null) {
         m.put("sonarProjectKey", project);
         m.put("project", project);
      }

      copyAssetRefs(issue, m);
      return m;
   }

   private Map<String, Object> normalizeHotspot(Map<String, Object> hs) {
      Map<String, Object> m = new LinkedHashMap<>();
      String key = str(hs.get("key"));
      String project = str(hs.get("project"));
      m.put("key", project != null && key != null && !key.contains(":") ? project + ":hotspot:" + key : "hotspot:" + key);
      String message = str(hs.get("message"));
      if (message == null) {
         message = str(hs.get("securityCategory"));
      }

      m.put("message", message != null ? message : "Security Hotspot");
      m.put("severity", mapHotspotProbability(str(hs.get("vulnerabilityProbability"))));
      m.put("rule", str(hs.get("ruleKey")) != null ? str(hs.get("ruleKey")) : str(hs.get("rule")));
      String component = str(hs.get("component"));
      Object line = hs.get("line");
      if (component != null && line != null) {
         m.put("component", component + ":" + line);
      } else if (component != null) {
         m.put("component", component);
      }

      m.put("type", "SECURITY_HOTSPOT");
      if (project != null) {
         m.put("sonarProjectKey", project);
         m.put("project", project);
      }

      copyAssetRefs(hs, m);
      return m;
   }

   private static void copyAssetRefs(Map<String, Object> src, Map<String, Object> dest) {
      if (src.get("projectAssetId") != null) {
         dest.put("projectAssetId", src.get("projectAssetId"));
      }

      if (src.get("appSystemId") != null) {
         dest.put("appSystemId", src.get("appSystemId"));
      }

      if (src.get("appSubsystemId") != null) {
         dest.put("appSubsystemId", src.get("appSubsystemId"));
      }
   }

   static String mapSeverity(String raw) {
      if (raw != null && !raw.isBlank()) {
         String var1 = raw.trim().toUpperCase(Locale.ROOT);

         return switch (var1) {
            case "BLOCKER", "CRITICAL" -> "CRITICAL";
            case "MAJOR", "HIGH" -> "HIGH";
            case "MINOR", "MEDIUM" -> "MEDIUM";
            case "INFO", "LOW" -> "LOW";
            default -> raw.trim().toUpperCase(Locale.ROOT);
         };
      } else {
         return "MEDIUM";
      }
   }

   static String mapHotspotProbability(String raw) {
      if (raw != null && !raw.isBlank()) {
         String var1 = raw.trim().toUpperCase(Locale.ROOT);

         return switch (var1) {
            case "HIGH" -> "HIGH";
            case "MEDIUM" -> "MEDIUM";
            case "LOW" -> "LOW";
            default -> "MEDIUM";
         };
      } else {
         return "MEDIUM";
      }
   }

   static List<String> toSonarSeverities(List<String> platformLevels) {
      if (platformLevels != null && !platformLevels.isEmpty()) {
         Set<String> out = new LinkedHashSet<>();

         for (String p : platformLevels) {
            if (p != null && !p.isBlank()) {
               String var4 = p.trim().toUpperCase(Locale.ROOT);
               switch (var4) {
                  case "CRITICAL":
                     out.add("BLOCKER");
                     out.add("CRITICAL");
                     break;
                  case "HIGH":
                     out.add("MAJOR");
                     out.add("HIGH");
                     break;
                  case "MEDIUM":
                     out.add("MINOR");
                     out.add("MEDIUM");
                     break;
                  case "LOW":
                     out.add("INFO");
                     out.add("LOW");
               }
            }
         }

         return new ArrayList<>(out);
      } else {
         return List.of();
      }
   }

   static boolean isAllPlatformSeverities(List<String> levels) {
      if (levels != null && !levels.isEmpty()) {
         Set<String> set = levels.stream().filter(Objects::nonNull).map(s -> s.trim().toUpperCase(Locale.ROOT)).collect(Collectors.toSet());
         return set.containsAll(Set.of("CRITICAL", "HIGH", "MEDIUM", "LOW"));
      } else {
         return true;
      }
   }

   static List<Map<String, Object>> filterByPlatformSeverity(List<Map<String, Object>> items, List<String> platformSeverities) {
      if (items != null && !items.isEmpty() && !isAllPlatformSeverities(platformSeverities)) {
         Set<String> allow = platformSeverities.stream()
            .filter(Objects::nonNull)
            .map(s -> s.trim().toUpperCase(Locale.ROOT))
            .collect(Collectors.toCollection(LinkedHashSet::new));
         List<Map<String, Object>> out = new ArrayList<>();

         for (Map<String, Object> m : items) {
            String sev = str(m.get("severity"));
            if (sev != null && allow.contains(sev.toUpperCase(Locale.ROOT))) {
               out.add(m);
            }
         }

         return out;
      } else {
         return items == null ? List.of() : items;
      }
   }

   private RestClient client(String baseUrl, String token) {
      Builder b = this.restClientBuilder.baseUrl(trimSlash(baseUrl)).defaultHeader("Accept", new String[]{"application/json"});
      if (token != null && !token.isBlank()) {
         String basic = Base64.getEncoder().encodeToString((token + ":").getBytes(StandardCharsets.UTF_8));
         b = b.defaultHeader("Authorization", new String[]{"Basic " + basic});
      }

      return b.build();
   }

   private static String requireBaseUrl(ToolInstance instance) {
      if (instance.getBaseUrl() != null && !instance.getBaseUrl().isBlank()) {
         return instance.getBaseUrl().trim();
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "SonarQube baseUrl required");
      }
   }

   private static String tokenOf(ToolInstance instance) {
      Map<String, Object> auth = instance.getAuthConfig();
      if (auth == null) {
         return null;
      } else {
         Object t = auth.get("token");
         if (t == null) {
            t = auth.get("apiToken");
         }

         return t == null ? null : String.valueOf(t).trim();
      }
   }

   private static String trimSlash(String url) {
      String u = url.trim();

      while (u.endsWith("/")) {
         u = u.substring(0, u.length() - 1);
      }

      return u;
   }

   private static String str(Object o) {
      if (o == null) {
         return null;
      } else {
         String s = String.valueOf(o).trim();
         return s.isEmpty() ? null : s;
      }
   }

   private static String urlEncode(String value) {
      return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
   }

   private static String maxCursor(String a, String b) {
      if (b == null || b.isBlank()) {
         return a;
      } else {
         return a != null && !a.isBlank() && b.compareTo(a) <= 0 ? a : b;
      }
   }

   private static List<String> stringList(Object o) {
      if (o == null) {
         return List.of();
      } else if (o instanceof List<?> list) {
         List<String> out = new ArrayList<>();

         for (Object x : list) {
            if (x != null && !String.valueOf(x).isBlank()) {
               out.add(String.valueOf(x).trim());
            }
         }

         return out;
      } else {
         String s = String.valueOf(o).trim();
         return s.isEmpty() ? List.of() : List.of(s.split("\\s*,\\s*"));
      }
   }

   private record PullSlice(List<Map<String, Object>> items, String newestUpdate) {
   }

   record QueryPlan(Set<String> issueTypes, List<String> issueStatuses, boolean includeHotspots, List<String> hotspotStatuses, List<String> severities) {
   }
}
