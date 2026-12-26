package com.vuln.platform.discovery;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vuln.platform.domain.ToolInstance;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.xml.parsers.DocumentBuilderFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestClient.Builder;
import org.springframework.web.client.RestClient.RequestBodySpec;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriUtils;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

@Component
public class DependencyTrackAdapter implements ToolAdapter {
   private static final ParameterizedTypeReference<Map<String, Object>> MAP = new ParameterizedTypeReference<Map<String, Object>>() {};
   private static final ParameterizedTypeReference<List<Map<String, Object>>> LIST = new ParameterizedTypeReference<List<Map<String, Object>>>() {};
   private final Builder restClientBuilder;

   public DependencyTrackAdapter(Builder restClientBuilder) {
      this.restClientBuilder = restClientBuilder;
   }

   @Override
   public String adapterCode() {
      return "dependency-track";
   }

   @Override
   public String supportedSourceType() {
      return "SCA";
   }

   @Override
   public void validateConnection(ToolInstance instance) {
      this.client(instance).get().uri("/api/v1/project?pageNumber=1&pageSize=1", new Object[0]).retrieve().toBodilessEntity();
   }

   @Override
   public List<Map<String, Object>> listRemoteProjects(ToolInstance instance, String query) {
      RestClient http = this.client(instance);
      List<Map<String, Object>> out = new ArrayList<>();
      int page = 1;

      for (int total = Integer.MAX_VALUE; out.size() < total && page <= 20; page++) {
         ResponseEntity<List<Map<String, Object>>> response = http.get()
            .uri("/api/v1/project?pageNumber=" + page + "&pageSize=100", new Object[0])
            .retrieve()
            .toEntity(LIST);
         List<Map<String, Object>> batch = response.getBody() == null ? List.of() : (List)response.getBody();
         String totalHeader = response.getHeaders().getFirst("X-Total-Count");
         if (totalHeader != null && !totalHeader.isBlank()) {
            try {
               total = Integer.parseInt(totalHeader.trim());
            } catch (NumberFormatException var17) {
               total = out.size() + batch.size();
            }
         } else {
            total = out.size() + batch.size();
         }

         for (Map<String, Object> project : batch) {
            String name = text(project.get("name"));
            String version = text(project.get("version"));
            String label = version == null ? name : name + " " + version;
            if (query == null || query.isBlank() || label != null && label.toLowerCase(Locale.ROOT).contains(query.trim().toLowerCase(Locale.ROOT))) {
               Map<String, Object> row = new LinkedHashMap<>();
               row.put("key", text(project.get("uuid")));
               row.put("name", label);
               out.add(row);
            }
         }

         if (batch.isEmpty()) {
            break;
         }
      }

      return out;
   }

   @Override
   public List<AdapterCapability> listCapabilities() {
      return List.of(
         new AdapterCapability("testConnection", "试连接", "用 API Key 读取项目列表", true, false, "GET", "/api/v1/project", List.of(), Map.of()),
         new AdapterCapability(
            "lookupProject", "按模块定位项目", "名称是模块名称（模块编码），版本是模块版本", true, false, "GET", "/api/v1/project/lookup", List.of("name", "version"), Map.of()
         ),
         new AdapterCapability("createProject", "创建项目", "找不到同名同版本项目时创建，并用模块编码打标签", true, false, "PUT", "/api/v1/project", List.of(), Map.of()),
         new AdapterCapability("uploadBom", "上传 SBOM", "把 CycloneDX 物料清单传到模块对应的项目", true, false, "POST", "/api/v1/bom", List.of(), Map.of()),
         new AdapterCapability("pullFindings", "拉取发现", "跳过误报、不受影响、已抑制和 INFO", true, false, "GET", "/api/v1/finding/project/{uuid}", List.of(), Map.of())
      );
   }

   @Override
   public ToolAdapter.PullResult pull(ToolInstance instance, List<Map<String, Object>> suppliedPayloads) {
      if (suppliedPayloads != null && !suppliedPayloads.isEmpty()) {
         return new ToolAdapter.PullResult(new ArrayList<>(suppliedPayloads), null);
      } else {
         String projectName = authText(instance, "dtProjectName");
         String version = authText(instance, "dtProjectVersion");
         String moduleCode = authText(instance, "dtModuleCode");
         if (projectName != null && version != null && moduleCode != null) {
            RestClient http = this.client(instance);
            Map<String, Object> project = this.findOrCreate(http, projectName, version, moduleCode);
            String uuid = text(project.get("uuid"));
            if (uuid == null) {
               throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Dependency-Track 未返回项目编号");
            } else {
               this.writeProperties(http, uuid, instance);
               List<Map<String, Object>> findings = (List<Map<String, Object>>)http.get()
                  .uri("/api/v1/finding/project/" + UriUtils.encodePathSegment(uuid, StandardCharsets.UTF_8), new Object[0])
                  .retrieve()
                  .body(LIST);
               List<Map<String, Object>> payloads = new ArrayList<>();
               if (findings != null) {
                  for (Map<String, Object> finding : findings) {
                     Map<String, Object> payload = this.toPayload(uuid, finding, instance);
                     if (payload != null) {
                        payloads.add(payload);
                     }
                  }
               }

               return new ToolAdapter.PullResult(payloads, null);
            }
         } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择系统模块及其版本");
         }
      }
   }

   public void uploadBom(ToolInstance instance, byte[] content, String filename) {
      if (content != null && content.length != 0) {
         String safeName = filename != null && !filename.isBlank() ? filename.trim() : "bom.json";
         byte[] bom = content;
         if (isMavenPom(content, safeName)) {
            bom = pomToCycloneDx(content);
            safeName = "bom.json";
         } else if (isSpdx(content)) {
            bom = spdxToCycloneDx(content);
            safeName = "bom.json";
         }

         String lower = safeName.toLowerCase(Locale.ROOT);
         if (!lower.endsWith(".json") && !lower.endsWith(".xml") && !lower.endsWith(".spdx")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请上传 CycloneDX 的 JSON、XML，或带依赖版本的 pom.xml");
         } else {
            String projectName = authText(instance, "dtProjectName");
            String version = authText(instance, "dtProjectVersion");
            String moduleCode = authText(instance, "dtModuleCode");
            if (projectName != null && version != null && moduleCode != null) {
               RestClient http = this.client(instance);
               Map<String, Object> project = this.findOrCreate(http, projectName, version, moduleCode);
               String uuid = text(project.get("uuid"));
               if (uuid == null) {
                  throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Dependency-Track 未返回项目编号");
               } else {
                  this.writeProperties(http, uuid, instance);
                  final String uploadName = safeName;
                  ByteArrayResource resource = new ByteArrayResource(bom) {
                     public String getFilename() {
                        return uploadName;
                     }
                  };
                  MultiValueMap<String, Object> form = new LinkedMultiValueMap();
                  form.add("project", uuid);
                  form.add("bom", resource);

                  Map<String, Object> accepted;
                  try {
                     accepted = (Map<String, Object>)((RequestBodySpec)http.post().uri("/api/v1/bom", new Object[0]))
                        .contentType(MediaType.MULTIPART_FORM_DATA)
                        .body(form)
                        .retrieve()
                        .body(MAP);
                  } catch (RestClientResponseException var18) {
                     throw dependencyTrackError(var18);
                  }

                  String token = accepted == null ? null : text(accepted.get("token"));
                  if (token == null) {
                     throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Dependency-Track 未返回 SBOM 处理编号");
                  } else {
                     this.waitUntilProcessed(http, token);
                     this.waitForAnalysis(http, uuid);
                  }
               }
            } else {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择系统模块及其版本");
            }
         }
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择 SBOM 文件");
      }
   }

   private static boolean isMavenPom(byte[] content, String filename) {
      String lower = filename.toLowerCase(Locale.ROOT);
      if (!lower.endsWith("pom.xml") && !lower.equals("pom.xml")) {
         String head = new String(content, 0, Math.min(content.length, 800), StandardCharsets.UTF_8);
         return head.contains("<project") && head.contains("<modelVersion>") && !head.contains("CycloneDX");
      } else {
         return true;
      }
   }

   private static boolean isSpdx(byte[] content) {
      String head = new String(content, 0, Math.min(content.length, 4000), StandardCharsets.UTF_8);
      return head.contains("spdxVersion") && !head.contains("\"bomFormat\"");
   }

   private static byte[] spdxToCycloneDx(byte[] spdx) {
      JsonNode root;
      try {
         root = new ObjectMapper().readTree(spdx);
      } catch (Exception var16) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "SPDX JSON 无法解析");
      }

      JsonNode packages = root.get("packages");
      List<Map<String, Object>> components = new ArrayList<>();
      if (packages != null && packages.isArray()) {
         for (JsonNode pkg : packages) {
            String name = jsonText(pkg.get("name"));
            String version = jsonText(pkg.get("versionInfo"));
            if (name != null && version != null) {
               String purl = null;
               String cpe = null;
               JsonNode refs = pkg.get("externalRefs");
               if (refs != null && refs.isArray()) {
                  for (JsonNode ref : refs) {
                     String type = jsonText(ref.get("referenceType"));
                     String locator = jsonText(ref.get("referenceLocator"));
                     if (type != null && locator != null) {
                        if ("purl".equalsIgnoreCase(type)) {
                           purl = locator;
                        } else if (type.toLowerCase(Locale.ROOT).contains("cpe23")) {
                           cpe = locator;
                        }
                     }
                  }
               }

               Map<String, Object> component = new LinkedHashMap<>();
               component.put("type", "library");
               component.put("name", name);
               component.put("version", version);
               component.put("bom-ref", purl != null ? purl : name + "@" + version);
               if (purl != null) {
                  component.put("purl", purl);
               }

               if (cpe != null) {
                  component.put("cpe", cpe);
               }

               components.add(component);
            }
         }
      }

      if (components.isEmpty()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "SPDX 里没有带版本号的组件");
      } else {
         Map<String, Object> bom = new LinkedHashMap<>();
         bom.put("bomFormat", "CycloneDX");
         bom.put("specVersion", "1.5");
         bom.put("version", 1);
         bom.put("components", components);

         try {
            return new ObjectMapper().writeValueAsBytes(bom);
         } catch (Exception var15) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "SPDX 无法转成 CycloneDX");
         }
      }
   }

   private static String jsonText(JsonNode node) {
      if (node != null && !node.isNull()) {
         String text = node.asText().trim();
         return text.isEmpty() ? null : text;
      } else {
         return null;
      }
   }

   private static byte[] pomToCycloneDx(byte[] pom) {
      Document document;
      try {
         DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
         factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
         factory.setExpandEntityReferences(false);
         document = factory.newDocumentBuilder().parse(new ByteArrayInputStream(pom));
      } catch (Exception var13) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "pom.xml 无法解析");
      }

      NodeList dependencies = document.getElementsByTagName("dependency");
      StringBuilder json = new StringBuilder();
      json.append("{\"bomFormat\":\"CycloneDX\",\"specVersion\":\"1.5\",\"version\":1,\"components\":[");
      Map<String, String> properties = pomProperties(document);
      int count = 0;

      for (int i = 0; i < dependencies.getLength(); i++) {
         if (dependencies.item(i) instanceof Element dependency && !insideDependencyManagement(dependency)) {
            String group = childText(dependency, "groupId");
            String artifact = childText(dependency, "artifactId");
            String version = resolveProperty(childText(dependency, "version"), properties);
            if (group != null && artifact != null && version != null && !version.startsWith("${")) {
               if (count > 0) {
                  json.append(',');
               }

               String purl = "pkg:maven/" + group + "/" + artifact + "@" + version;
               String cpe = "cpe:2.3:a:*:" + cpePart(artifact) + ":" + cpePart(version) + ":*:*:*:*:*:*:*";
               json.append("{\"type\":\"library\",\"group\":")
                  .append(jsonString(group))
                  .append(",\"name\":")
                  .append(jsonString(artifact))
                  .append(",\"version\":")
                  .append(jsonString(version))
                  .append(",\"purl\":")
                  .append(jsonString(purl))
                  .append(",\"cpe\":")
                  .append(jsonString(cpe))
                  .append(",\"bom-ref\":")
                  .append(jsonString(purl))
                  .append('}');
               count++;
            }
         }
      }

      if (count == 0) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "pom.xml 里没有带具体版本号的依赖");
      } else {
         json.append("]}");
         return json.toString().getBytes(StandardCharsets.UTF_8);
      }
   }

   private static boolean insideDependencyManagement(Element dependency) {
      for (Node node = dependency.getParentNode(); node != null; node = node.getParentNode()) {
         if (node instanceof Element element && "dependencyManagement".equals(element.getTagName())) {
            return true;
         }
      }

      return false;
   }

   private static String childText(Element parent, String tag) {
      NodeList nodes = parent.getElementsByTagName(tag);
      if (nodes.getLength() != 0 && nodes.item(0).getTextContent() != null) {
         String text = nodes.item(0).getTextContent().trim();
         return text.isEmpty() ? null : text;
      } else {
         return null;
      }
   }

   private static String jsonString(String value) {
      return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
   }

   private static ResponseStatusException dependencyTrackError(RestClientResponseException e) {
      String body = e.getResponseBodyAsString();
      String detail = body == null ? "" : body.replaceAll("\\s+", " ").trim();
      if (detail.length() > 240) {
         detail = detail.substring(0, 240);
      }

      String message = "Dependency-Track 拒绝了物料清单";
      if (!detail.isEmpty()) {
         message = message + "：" + detail;
      }

      return new ResponseStatusException(HttpStatus.BAD_GATEWAY, message);
   }

   private void waitUntilProcessed(RestClient http, String token) {
      String uri = "/api/v1/bom/token/" + UriUtils.encodePathSegment(token, StandardCharsets.UTF_8);

      for (int i = 0; i < 40; i++) {
         Map<String, Object> status = (Map<String, Object>)http.get().uri(uri, new Object[0]).retrieve().body(MAP);
         if (status != null && Boolean.FALSE.equals(status.get("processing"))) {
            return;
         }

         try {
            Thread.sleep(2000L);
         } catch (InterruptedException var7) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "等待 SBOM 处理时被中断");
         }
      }

      throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "SBOM 仍在处理，请稍后重新执行以拉取漏洞");
   }

   private void waitForAnalysis(RestClient http, String projectUuid) {
      String project = UriUtils.encodePathSegment(projectUuid, StandardCharsets.UTF_8);

      try {
         ((RequestBodySpec)http.post().uri("/api/v1/finding/project/" + project + "/analyze", new Object[0])).retrieve().toBodilessEntity();
      } catch (RestClientResponseException var8) {
      }

      int previous = -1;
      int stable = 0;

      for (int i = 0; i < 20; i++) {
         sleepQuietly();
         int count = vulnerabilityCount(http, project);
         if (count > 0 && count == previous) {
            if (++stable >= 2) {
               return;
            }
         } else {
            stable = 0;
         }

         previous = count;
      }
   }

   private static int vulnerabilityCount(RestClient http, String encodedProjectUuid) {
      try {
         Map<String, Object> metrics = (Map<String, Object>)http.get()
            .uri("/api/v1/metrics/project/" + encodedProjectUuid + "/current", new Object[0])
            .retrieve()
            .body(MAP);
         return metrics != null && metrics.get("vulnerabilities") != null ? Integer.parseInt(String.valueOf(metrics.get("vulnerabilities"))) : 0;
      } catch (RuntimeException var3) {
         return 0;
      }
   }

   private static void sleepQuietly() {
      try {
         Thread.sleep(3000L);
      } catch (InterruptedException var1) {
         Thread.currentThread().interrupt();
         throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "等待漏洞分析时被中断");
      }
   }

   private static Map<String, String> pomProperties(Document document) {
      Map<String, String> properties = new LinkedHashMap<>();
      NodeList blocks = document.getElementsByTagName("properties");

      for (int i = 0; i < blocks.getLength(); i++) {
         if (blocks.item(i) instanceof Element block) {
            for (Node child = block.getFirstChild(); child != null; child = child.getNextSibling()) {
               if (child instanceof Element property && property.getTextContent() != null) {
                  String value = property.getTextContent().trim();
                  if (!value.isEmpty()) {
                     properties.put(property.getTagName(), value);
                  }
               }
            }
         }
      }

      return properties;
   }

   private static String resolveProperty(String value, Map<String, String> properties) {
      if (value != null && value.startsWith("${") && value.endsWith("}")) {
         String key = value.substring(2, value.length() - 1).trim();
         String resolved = properties.get(key);
         return resolved != null && !resolved.isBlank() ? resolved.trim() : value;
      } else {
         return value;
      }
   }

   private static String cpePart(String raw) {
      StringBuilder out = new StringBuilder();

      for (int i = 0; i < raw.length(); i++) {
         char c = Character.toLowerCase(raw.charAt(i));
         if (!Character.isLetterOrDigit(c) && c != '.' && c != '_' && c != '-') {
            out.append('_');
         } else {
            out.append(c);
         }
      }

      return out.toString();
   }

   private Map<String, Object> findOrCreate(RestClient http, String name, String version, String moduleCode) {
      Map<String, Object> found = this.lookup(http, name, version);
      if (found != null) {
         return found;
      } else {
         Map<String, Object> tagged = this.findByTag(http, moduleCode, version);
         if (tagged != null) {
            String currentName = text(tagged.get("name"));
            if (currentName != null && currentName.equals(name)) {
               return tagged;
            } else {
               Map<String, Object> update = new LinkedHashMap<>();
               update.put("uuid", tagged.get("uuid"));
               update.put("name", name);
               update.put("version", version);
               Map<String, Object> updated = (Map<String, Object>)((RequestBodySpec)http.post().uri("/api/v1/project", new Object[0]))
                  .contentType(MediaType.APPLICATION_JSON)
                  .body(update)
                  .retrieve()
                  .body(MAP);
               return updated == null ? tagged : updated;
            }
         } else {
            Map<String, Object> create = new LinkedHashMap<>();
            create.put("name", name);
            create.put("version", version);
            create.put("classifier", "APPLICATION");
            create.put("active", true);
            create.put("tags", List.of(Map.of("name", moduleCode)));
            Map<String, Object> created = (Map<String, Object>)((RequestBodySpec)http.put().uri("/api/v1/project", new Object[0]))
               .contentType(MediaType.APPLICATION_JSON)
               .body(create)
               .retrieve()
               .body(MAP);
            if (created != null && text(created.get("uuid")) != null) {
               return created;
            } else {
               throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "创建 Dependency-Track 项目失败");
            }
         }
      }
   }

   private Map<String, Object> lookup(RestClient http, String name, String version) {
      String uri = "/api/v1/project/lookup?name="
         + UriUtils.encodeQueryParam(name, StandardCharsets.UTF_8)
         + "&version="
         + UriUtils.encodeQueryParam(version, StandardCharsets.UTF_8);

      try {
         return (Map<String, Object>)http.get().uri(uri, new Object[0]).retrieve().body(MAP);
      } catch (RestClientResponseException var6) {
         if (var6.getStatusCode().value() == 404) {
            return null;
         } else {
            throw var6;
         }
      }
   }

   private Map<String, Object> findByTag(RestClient http, String moduleCode, String version) {
      String uri = "/api/v1/project/tag/" + UriUtils.encodePathSegment(moduleCode, StandardCharsets.UTF_8) + "?pageNumber=1&pageSize=100";

      List<Map<String, Object>> projects;
      try {
         projects = (List<Map<String, Object>>)http.get().uri(uri, new Object[0]).retrieve().body(LIST);
      } catch (RestClientResponseException var9) {
         if (var9.getStatusCode().value() == 404) {
            return null;
         }

         throw var9;
      }

      if (projects == null) {
         return null;
      } else {
         for (Map<String, Object> project : projects) {
            String remoteVersion = text(project.get("version"));
            if (version.equals(remoteVersion == null ? "" : remoteVersion)) {
               return project;
            }
         }

         return null;
      }
   }

   private void writeProperties(RestClient http, String uuid, ToolInstance instance) {
      this.putProperty(http, uuid, "appSystemId", authText(instance, "appSystemId"));
      this.putProperty(http, uuid, "appSubsystemId", authText(instance, "appSubsystemId"));
      this.putProperty(http, uuid, "projectAssetId", authText(instance, "projectAssetId"));
   }

   private void putProperty(RestClient http, String uuid, String name, String value) {
      if (value != null) {
         Map<String, Object> body = new LinkedHashMap<>();
         body.put("groupName", "buque");
         body.put("propertyName", name);
         body.put("propertyValue", value);
         body.put("propertyType", "STRING");

         try {
            ((RequestBodySpec)http.post().uri("/api/v1/project/" + UriUtils.encodePathSegment(uuid, StandardCharsets.UTF_8) + "/property", new Object[0]))
               .contentType(MediaType.APPLICATION_JSON)
               .body(body)
               .retrieve()
               .toBodilessEntity();
         } catch (RestClientResponseException var7) {
         }
      }
   }

   private Map<String, Object> toPayload(String projectUuid, Map<String, Object> finding, ToolInstance instance) {
      Map<String, Object> analysis = map(finding.get("analysis"));
      if (analysis != null) {
         if (Boolean.TRUE.equals(analysis.get("isSuppressed"))) {
            return null;
         }

         String state = text(analysis.get("state"));
         if ("FALSE_POSITIVE".equalsIgnoreCase(state) || "NOT_AFFECTED".equalsIgnoreCase(state)) {
            return null;
         }
      }

      Map<String, Object> vulnerability = map(finding.get("vulnerability"));
      Map<String, Object> component = map(finding.get("component"));
      if (vulnerability == null) {
         return null;
      } else {
         String severity = text(vulnerability.get("severity"));
         if (severity != null && "INFO".equalsIgnoreCase(severity)) {
            return null;
         } else {
            String vulnId = text(vulnerability.get("vulnId"));
            String source = text(vulnerability.get("source"));
            if (vulnId == null) {
               return null;
            } else {
               String compName = component == null ? null : text(component.get("name"));
               String compVersion = component == null ? null : text(component.get("version"));
               String purl = component == null ? null : text(component.get("purl"));
               String identity = purl != null ? purl : (compName == null ? "component" : compName) + "@" + (compVersion == null ? "" : compVersion);
               Map<String, Object> payload = new LinkedHashMap<>();
               payload.put("key", projectUuid + ":" + identity + ":" + (source == null ? "" : source) + ":" + vulnId);
               payload.put("message", compName == null ? vulnId : vulnId + " " + compName);
               payload.put("severity", !"UNASSIGNED".equalsIgnoreCase(severity) && severity != null ? severity : "LOW");
               payload.put("rule", source == null ? vulnId : source + ":" + vulnId);
               payload.put("cveId", vulnId.startsWith("CVE-") ? vulnId : null);
               payload.put("ghsaId", ghsaOf(vulnId, vulnerability));
               payload.put("component", purl != null ? purl : identity);
               payload.put("componentName", compName);
               payload.put("affectedVersionRange", compVersion);
               payload.put("fingerprint", purl);
               payload.put("description", text(vulnerability.get("description")));
               payload.put("remediation", text(vulnerability.get("recommendation")));
               payload.put("cweId", cweOf(vulnerability.get("cwe")));
               Object cvss = vulnerability.get("cvssV3BaseScore");
               if (cvss == null) {
                  cvss = vulnerability.get("cvssV2BaseScore");
               }

               payload.put("cvssScore", cvss);
               payload.put("type", "SCA");
               payload.put("sourceTypeCode", "SCA");
               payload.put("projectAssetId", authText(instance, "projectAssetId"));
               payload.put("appSystemId", authText(instance, "appSystemId"));
               payload.put("appSubsystemId", authText(instance, "appSubsystemId"));
               return payload;
            }
         }
      }
   }

   private static String ghsaOf(String vulnId, Map<String, Object> vulnerability) {
      if (vulnId.startsWith("GHSA-")) {
         return vulnId;
      } else {
         Object aliases = vulnerability.get("aliases");
         if (aliases instanceof List) {
            for (Object item : (List)aliases) {
               if (item instanceof Map<?, ?> alias) {
                  String id = text(alias.get("vulnId"));
                  if (id != null && id.startsWith("GHSA-")) {
                     return id;
                  }
               }
            }

            return null;
         } else {
            return null;
         }
      }
   }

   private static String cweOf(Object cwe) {
      if (cwe == null) {
         return null;
      } else if (cwe instanceof Map<?, ?> map) {
         Object id = map.get("cweId");
         if (id == null) {
            return null;
         } else {
            String text = String.valueOf(id).trim();
            if (text.isEmpty()) {
               return null;
            } else {
               return text.startsWith("CWE-") ? text : "CWE-" + text;
            }
         }
      } else {
         String text = String.valueOf(cwe).trim();
         return text.isEmpty() ? null : text;
      }
   }

   private RestClient client(ToolInstance instance) {
      String base = instance.getBaseUrl() == null ? "" : instance.getBaseUrl().trim();
      if (base.isEmpty()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请填写 Dependency-Track 地址");
      } else {
         while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
         }

         String apiKey = authText(instance, "apiKey");
         if (apiKey == null) {
            apiKey = authText(instance, "token");
         }

         if (apiKey != null && !"******".equals(apiKey)) {
            return this.restClientBuilder.baseUrl(base).defaultHeader("X-Api-Key", new String[]{apiKey}).build();
         } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请配置 Dependency-Track API Key（auth_config.apiKey）");
         }
      }
   }

   private static String authText(ToolInstance instance, String key) {
      Map<String, Object> auth = instance.getAuthConfig();
      return auth == null ? null : text(auth.get(key));
   }

   private static Map<String, Object> map(Object value) {
      return (Map<String, Object>)(value instanceof Map<?, ?> map ? map : null);
   }

   private static String text(Object value) {
      if (value == null) {
         return null;
      } else {
         String s = String.valueOf(value).trim();
         return !s.isEmpty() && !"null".equals(s) ? s : null;
      }
   }
}
