package com.vuln.platform.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vuln.platform.domain.OrgUnit;
import com.vuln.platform.domain.SourceType;
import com.vuln.platform.domain.Vulnerability;
import com.vuln.platform.domain.Workflow;
import com.vuln.platform.domain.WorkflowBindingRule;
import com.vuln.platform.domain.WorkflowVersion;
import com.vuln.platform.repository.OrgUnitRepository;
import com.vuln.platform.repository.SourceTypeRepository;
import com.vuln.platform.repository.WorkOrderRepository;
import com.vuln.platform.repository.WorkflowBindingRuleRepository;
import com.vuln.platform.repository.WorkflowRepository;
import com.vuln.platform.repository.WorkflowVersionRepository;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.Generated;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class WorkflowService {
   public static final String STATUS_DRAFT = "DRAFT";
   public static final String STATUS_PUBLISHED = "PUBLISHED";
   public static final String STATUS_ARCHIVED = "ARCHIVED";
   private static final String EMPTY_SNAPSHOT = "{\"stages\":[],\"transitions\":[]}";
   private final WorkflowRepository workflowRepository;
   private final WorkflowVersionRepository workflowVersionRepository;
   private final WorkflowBindingRuleRepository bindingRuleRepository;
   private final WorkOrderRepository workOrderRepository;
   private final OrgUnitRepository orgUnitRepository;
   private final SourceTypeRepository sourceTypeRepository;
   private final ObjectMapper objectMapper;

   @Transactional(
      readOnly = true
   )
   public List<Map<String, Object>> listWorkflows() {
      List<Workflow> list = this.workflowRepository.findAll();
      List<Map<String, Object>> out = new ArrayList<>();

      for (Workflow w : list) {
         out.add(this.toWorkflowSummary(w));
      }

      return out;
   }

   @Transactional(
      readOnly = true
   )
   public Map<String, Object> getWorkflow(Long id) {
      return this.toWorkflowSummary(this.requireWorkflow(id));
   }

   @Transactional
   public Map<String, Object> createWorkflow(
      String code, String name, String description, Boolean enabled, Boolean isDefault, Boolean allowTransitionAttachment
   ) {
      requireText(code, "code");
      requireText(name, "name");
      if (this.workflowRepository.findByCode(code.trim()).isPresent()) {
         throw new ResponseStatusException(HttpStatus.CONFLICT, "流程编码已存在");
      } else {
         OffsetDateTime now = OffsetDateTime.now();
         Workflow w = new Workflow();
         w.setCode(code.trim());
         w.setName(name.trim());
         w.setDescription(blankToNull(description));
         w.setEnabled(enabled == null || enabled);
         w.setAllowTransitionAttachment(allowTransitionAttachment == null || allowTransitionAttachment);
         boolean makeDefault = Boolean.TRUE.equals(isDefault) || this.workflowRepository.count() == 0L;
         if (makeDefault) {
            this.workflowRepository.clearAllDefaults();
            w.setIsDefault(true);
         } else {
            w.setIsDefault(false);
         }

         w.setCreatedAt(now);
         w.setUpdatedAt(now);
         Workflow saved = (Workflow)this.workflowRepository.save(w);
         WorkflowVersion draft = new WorkflowVersion();
         draft.setWorkflowId(saved.getId());
         draft.setVersionNo(1);
         draft.setStatus("DRAFT");
         draft.setSnapshotJson(defaultDraftSnapshot());
         draft.setCreatedAt(now);
         draft.setUpdatedAt(now);
         this.workflowVersionRepository.save(draft);
         return this.toWorkflowSummary(saved);
      }
   }

   @Transactional
   public Map<String, Object> updateWorkflow(Long id, String name, String description, Boolean enabled, Boolean isDefault, Boolean allowTransitionAttachment) {
      Workflow w = this.requireWorkflow(id);
      if (name != null && !name.isBlank()) {
         w.setName(name.trim());
      }

      if (description != null) {
         w.setDescription(blankToNull(description));
      }

      if (enabled != null) {
         w.setEnabled(enabled);
      }

      if (allowTransitionAttachment != null) {
         w.setAllowTransitionAttachment(allowTransitionAttachment);
      }

      if (Boolean.TRUE.equals(isDefault)) {
         this.workflowRepository.clearDefaultExcept(id);
         w.setIsDefault(true);
      } else if (Boolean.FALSE.equals(isDefault)) {
         if (Boolean.TRUE.equals(w.getIsDefault())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请先指定其他默认流程后再取消当前默认");
         }

         w.setIsDefault(false);
      }

      w.setUpdatedAt(OffsetDateTime.now());
      return this.toWorkflowSummary((Workflow)this.workflowRepository.save(w));
   }

   @Transactional
   public void deleteWorkflow(Long id) {
      Workflow w = this.requireWorkflow(id);
      if (this.workflowRepository.count() <= 1L) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "至少保留一条流程");
      } else if (Boolean.TRUE.equals(w.getIsDefault())) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请先指定其他默认流程后再删除");
      } else if (this.workOrderRepository.countReferencingWorkflow(id) > 0L) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "有工单使用该流程，无法删除");
      } else {
         this.bindingRuleRepository.deleteByWorkflowId(id);
         this.workflowVersionRepository.deleteByWorkflowId(id);
         this.workflowRepository.delete(w);
      }
   }

   @Transactional(
      readOnly = true
   )
   public List<Map<String, Object>> listVersions(Long workflowId) {
      this.requireWorkflow(workflowId);
      List<Map<String, Object>> out = new ArrayList<>();

      for (WorkflowVersion v : this.workflowVersionRepository.findByWorkflowIdOrderByVersionNoDesc(workflowId)) {
         out.add(this.toVersionView(v));
      }

      return out;
   }

   @Transactional(
      readOnly = true
   )
   public Map<String, Object> getVersion(Long workflowId, Long versionId) {
      this.requireWorkflow(workflowId);
      WorkflowVersion v = this.workflowVersionRepository
         .findByIdAndWorkflowId(versionId, workflowId)
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "版本不存在"));
      return this.toVersionDetail(v);
   }

   @Transactional(
      readOnly = true
   )
   public Map<String, Object> getDraft(Long workflowId) {
      this.requireWorkflow(workflowId);
      WorkflowVersion draft = this.workflowVersionRepository
         .findFirstByWorkflowIdAndStatusOrderByVersionNoDesc(workflowId, "DRAFT")
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "当前无草稿版本"));
      return this.toVersionDetail(draft);
   }

   @Transactional
   public Map<String, Object> saveDraft(Long workflowId, Object snapshot) {
      this.requireWorkflow(workflowId);
      WorkflowVersion draft = this.workflowVersionRepository
         .findFirstByWorkflowIdAndStatusOrderByVersionNoDesc(workflowId, "DRAFT")
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "当前无草稿版本，请先基于已发布版本新建草稿"));
      String json = this.writeSnapshot(snapshot);
      this.validateSnapshot(json, false);
      draft.setSnapshotJson(json);
      draft.setUpdatedAt(OffsetDateTime.now());
      return this.toVersionDetail((WorkflowVersion)this.workflowVersionRepository.save(draft));
   }

   @Transactional
   public Map<String, Object> publish(Long workflowId, Long versionId) {
      this.requireWorkflow(workflowId);
      WorkflowVersion draft = this.workflowVersionRepository
         .findByIdAndWorkflowId(versionId, workflowId)
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "版本不存在"));
      if (!"DRAFT".equals(draft.getStatus())) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "仅草稿版本可发布");
      } else {
         this.validateSnapshot(draft.getSnapshotJson(), true);
         OffsetDateTime now = OffsetDateTime.now();

         for (WorkflowVersion v : this.workflowVersionRepository.findByWorkflowIdOrderByVersionNoDesc(workflowId)) {
            if ("PUBLISHED".equals(v.getStatus())) {
               v.setStatus("ARCHIVED");
               v.setUpdatedAt(now);
               this.workflowVersionRepository.save(v);
            }
         }

         draft.setStatus("PUBLISHED");
         draft.setPublishedAt(now);
         draft.setUpdatedAt(now);
         this.workflowVersionRepository.save(draft);
         return this.toVersionDetail(draft);
      }
   }

   @Transactional
   public Map<String, Object> forkDraft(Long workflowId, Long versionId) {
      this.requireWorkflow(workflowId);
      if (this.workflowVersionRepository.findFirstByWorkflowIdAndStatusOrderByVersionNoDesc(workflowId, "DRAFT").isPresent()) {
         throw new ResponseStatusException(HttpStatus.CONFLICT, "已存在草稿，请先编辑或发布现有草稿");
      } else {
         WorkflowVersion source = this.workflowVersionRepository
            .findByIdAndWorkflowId(versionId, workflowId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "版本不存在"));
         if (!"PUBLISHED".equals(source.getStatus()) && !"ARCHIVED".equals(source.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请基于已发布或已归档版本新建草稿");
         } else {
            int nextNo = this.workflowVersionRepository
                  .findByWorkflowIdOrderByVersionNoDesc(workflowId)
                  .stream()
                  .mapToInt(WorkflowVersion::getVersionNo)
                  .max()
                  .orElse(0)
               + 1;
            OffsetDateTime now = OffsetDateTime.now();
            WorkflowVersion draft = new WorkflowVersion();
            draft.setWorkflowId(workflowId);
            draft.setVersionNo(nextNo);
            draft.setStatus("DRAFT");
            draft.setSnapshotJson(source.getSnapshotJson());
            draft.setCreatedAt(now);
            draft.setUpdatedAt(now);
            return this.toVersionDetail((WorkflowVersion)this.workflowVersionRepository.save(draft));
         }
      }
   }

   @Transactional(
      readOnly = true
   )
   public List<Map<String, Object>> listBindingRules() {
      Map<Long, String> orgNames = new HashMap<>();

      for (OrgUnit o : this.orgUnitRepository.findAll()) {
         orgNames.put(o.getId(), o.getName());
      }

      Map<Long, String> wfNames = new HashMap<>();

      for (Workflow w : this.workflowRepository.findAll()) {
         wfNames.put(w.getId(), w.getName());
      }

      List<Map<String, Object>> out = new ArrayList<>();

      for (WorkflowBindingRule r : this.bindingRuleRepository.findAllByOrderByPriorityAscIdAsc()) {
         out.add(this.toRuleView(r, orgNames, wfNames));
      }

      return out;
   }

   @Transactional(
      readOnly = true
   )
   public WorkflowService.MatchedWorkflow resolveForVulnerability(Vulnerability vuln) {
      String toolType = this.resolveToolTypeCode(vuln);
      Long orgId = vuln == null ? null : vuln.getOrgUnitId();
      Map<Long, Workflow> workflows = new HashMap<>();

      for (Workflow w : this.workflowRepository.findAll()) {
         workflows.put(w.getId(), w);
      }

      WorkflowBindingRule best = null;
      int bestScore = -1;
      int bestPriority = Integer.MAX_VALUE;
      long bestId = Long.MAX_VALUE;

      for (WorkflowBindingRule rule : this.bindingRuleRepository.findAllByOrderByPriorityAscIdAsc()) {
         if (Boolean.TRUE.equals(rule.getEnabled())) {
            Workflow wf = workflows.get(rule.getWorkflowId());
            if (wf != null && Boolean.TRUE.equals(wf.getEnabled())) {
               String ruleTool = blankToNull(rule.getToolTypeCode());
               if ((ruleTool == null || toolType != null && ruleTool.equalsIgnoreCase(toolType))
                  && (rule.getOrgUnitId() == null || rule.getOrgUnitId().equals(orgId))) {
                  int score = 0;
                  if (ruleTool != null) {
                     score += 50;
                  }

                  if (rule.getOrgUnitId() != null) {
                     score += 30;
                  }

                  int pri = rule.getPriority() == null ? 100 : rule.getPriority();
                  long id = rule.getId() == null ? Long.MAX_VALUE : rule.getId();
                  if (best == null || score > bestScore || score == bestScore && pri < bestPriority || score == bestScore && pri == bestPriority && id < bestId
                     )
                   {
                     best = rule;
                     bestScore = score;
                     bestPriority = pri;
                     bestId = id;
                  }
               }
            }
         }
      }

      Workflow workflow;
      String source;
      if (best != null) {
         workflow = workflows.get(best.getWorkflowId());
         source = "BINDING";
      } else {
         workflow = this.workflowRepository.findByIsDefaultTrue().orElseGet(() -> this.workflowRepository.findByCode("STD_DISPOSITION").orElse(null));
         source = "DEFAULT";
      }

      if (workflow == null) {
         return new WorkflowService.MatchedWorkflow(null, null, best, source);
      } else {
         WorkflowVersion published = this.workflowVersionRepository
            .findFirstByWorkflowIdAndStatusOrderByVersionNoDesc(workflow.getId(), "PUBLISHED")
            .orElse(null);
         return new WorkflowService.MatchedWorkflow(workflow, published, best, source);
      }
   }

   private String resolveToolTypeCode(Vulnerability vuln) {
      if (vuln == null) {
         return null;
      } else if (vuln.getSourceTypeCode() != null && !vuln.getSourceTypeCode().isBlank()) {
         return vuln.getSourceTypeCode().trim();
      } else {
         return vuln.getSourceTypeId() == null ? null : this.sourceTypeRepository.findById(vuln.getSourceTypeId()).map(SourceType::getCode).orElse(null);
      }
   }

   @Transactional
   public Map<String, Object> createBindingRule(String name, String toolTypeCode, Long orgUnitId, Long workflowId, Integer priority, Boolean enabled) {
      requireText(name, "name");
      this.requireWorkflow(workflowId);
      if (orgUnitId != null && !this.orgUnitRepository.existsById(orgUnitId)) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "部门不存在");
      } else {
         OffsetDateTime now = OffsetDateTime.now();
         WorkflowBindingRule r = new WorkflowBindingRule();
         r.setName(name.trim());
         r.setToolTypeCode(blankToNull(toolTypeCode));
         r.setOrgUnitId(orgUnitId);
         r.setWorkflowId(workflowId);
         r.setPriority(priority == null ? 100 : priority);
         r.setEnabled(enabled == null || enabled);
         r.setCreatedAt(now);
         r.setUpdatedAt(now);
         return this.toRuleView((WorkflowBindingRule)this.bindingRuleRepository.save(r), this.orgNameMap(), this.workflowNameMap());
      }
   }

   @Transactional
   public Map<String, Object> updateBindingRule(Long id, String name, String toolTypeCode, Long orgUnitId, Long workflowId, Integer priority, Boolean enabled) {
      WorkflowBindingRule r = (WorkflowBindingRule)this.bindingRuleRepository
         .findById(id)
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "绑定规则不存在"));
      if (name != null && !name.isBlank()) {
         r.setName(name.trim());
      }

      if (toolTypeCode != null) {
         r.setToolTypeCode(blankToNull(toolTypeCode));
      }

      if (workflowId != null) {
         this.requireWorkflow(workflowId);
         r.setWorkflowId(workflowId);
      }

      r.setOrgUnitId(orgUnitId);
      if (orgUnitId != null && !this.orgUnitRepository.existsById(orgUnitId)) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "部门不存在");
      } else {
         if (priority != null) {
            r.setPriority(priority);
         }

         if (enabled != null) {
            r.setEnabled(enabled);
         }

         r.setUpdatedAt(OffsetDateTime.now());
         return this.toRuleView((WorkflowBindingRule)this.bindingRuleRepository.save(r), this.orgNameMap(), this.workflowNameMap());
      }
   }

   @Transactional
   public void deleteBindingRule(Long id) {
      if (!this.bindingRuleRepository.existsById(id)) {
         throw new ResponseStatusException(HttpStatus.NOT_FOUND, "绑定规则不存在");
      } else {
         this.bindingRuleRepository.deleteById(id);
      }
   }

   private Map<String, Object> toWorkflowSummary(Workflow w) {
      Optional<WorkflowVersion> published = this.workflowVersionRepository.findFirstByWorkflowIdAndStatusOrderByVersionNoDesc(w.getId(), "PUBLISHED");
      Optional<WorkflowVersion> draft = this.workflowVersionRepository.findFirstByWorkflowIdAndStatusOrderByVersionNoDesc(w.getId(), "DRAFT");
      int stageCount = 0;
      if (published.isPresent()) {
         stageCount = this.countStages(published.get().getSnapshotJson());
      } else if (draft.isPresent()) {
         stageCount = this.countStages(draft.get().getSnapshotJson());
      }

      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", w.getId());
      m.put("code", w.getCode());
      m.put("name", w.getName());
      m.put("description", w.getDescription());
      m.put("enabled", w.getEnabled());
      m.put("isDefault", w.getIsDefault());
      m.put("allowTransitionAttachment", w.getAllowTransitionAttachment());
      m.put("publishedVersionNo", published.map(WorkflowVersion::getVersionNo).orElse(null));
      m.put("draftVersionNo", draft.map(WorkflowVersion::getVersionNo).orElse(null));
      m.put("draftVersionId", draft.map(WorkflowVersion::getId).orElse(null));
      m.put("publishedVersionId", published.map(WorkflowVersion::getId).orElse(null));
      m.put("stageCount", stageCount);
      m.put("createdAt", w.getCreatedAt());
      m.put("updatedAt", w.getUpdatedAt());
      return m;
   }

   private Map<String, Object> toVersionView(WorkflowVersion v) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", v.getId());
      m.put("workflowId", v.getWorkflowId());
      m.put("versionNo", v.getVersionNo());
      m.put("status", v.getStatus());
      m.put("publishedAt", v.getPublishedAt());
      m.put("stageCount", this.countStages(v.getSnapshotJson()));
      m.put("createdAt", v.getCreatedAt());
      m.put("updatedAt", v.getUpdatedAt());
      return m;
   }

   private Map<String, Object> toVersionDetail(WorkflowVersion v) {
      Map<String, Object> m = this.toVersionView(v);

      try {
         m.put("snapshot", this.objectMapper.readTree(v.getSnapshotJson()));
      } catch (Exception var4) {
         m.put("snapshot", Map.of("stages", List.of(), "transitions", List.of()));
      }

      return m;
   }

   private Map<String, Object> toRuleView(WorkflowBindingRule r, Map<Long, String> orgNames, Map<Long, String> wfNames) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", r.getId());
      m.put("name", r.getName());
      m.put("toolTypeCode", r.getToolTypeCode());
      m.put("orgUnitId", r.getOrgUnitId());
      m.put("orgUnitName", r.getOrgUnitId() == null ? null : orgNames.get(r.getOrgUnitId()));
      m.put("workflowId", r.getWorkflowId());
      m.put("workflowName", wfNames.get(r.getWorkflowId()));
      m.put("priority", r.getPriority());
      m.put("enabled", r.getEnabled());
      m.put("createdAt", r.getCreatedAt());
      m.put("updatedAt", r.getUpdatedAt());
      return m;
   }

   private Map<Long, String> orgNameMap() {
      Map<Long, String> m = new HashMap<>();

      for (OrgUnit o : this.orgUnitRepository.findAll()) {
         m.put(o.getId(), o.getName());
      }

      return m;
   }

   private Map<Long, String> workflowNameMap() {
      Map<Long, String> m = new HashMap<>();

      for (Workflow w : this.workflowRepository.findAll()) {
         m.put(w.getId(), w.getName());
      }

      return m;
   }

   private Workflow requireWorkflow(Long id) {
      return (Workflow)this.workflowRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "流程不存在"));
   }

   private String writeSnapshot(Object snapshot) {
      try {
         if (snapshot == null) {
            return "{\"stages\":[],\"transitions\":[]}";
         } else if (snapshot instanceof String s) {
            this.objectMapper.readTree(s);
            return s;
         } else {
            return this.objectMapper.writeValueAsString(snapshot);
         }
      } catch (Exception var3) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "snapshot 格式无效");
      }
   }

   private void validateSnapshot(String json, boolean forPublish) {
      try {
         JsonNode root = this.objectMapper.readTree(json);
         JsonNode stages = root.path("stages");
         JsonNode transitions = root.path("transitions");
         if (stages.isArray() && transitions.isArray()) {
            if (forPublish) {
               if (stages.isEmpty()) {
                  throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "发布前至少配置一个阶段");
               } else {
                  Set<String> codes = new HashSet<>();
                  int initialCount = 0;
                  Set<String> terminals = new HashSet<>();

                  for (JsonNode s : stages) {
                     String code = text(s, "code");
                     String type = text(s, "type");
                     if (code == null || code.isBlank()) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "阶段编码不能为空");
                     }

                     if (!codes.add(code)) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "阶段编码重复：" + code);
                     }

                     if ("INITIAL".equals(type)) {
                        initialCount++;
                     }

                     if ("TERMINAL".equals(type) || "ABNORMAL_TERMINAL".equals(type)) {
                        terminals.add(code);
                     }
                  }

                  if (initialCount != 1) {
                     throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "须且仅有一个初始阶段");
                  } else {
                     for (JsonNode t : transitions) {
                        String from = text(t, "from");
                        String to = text(t, "to");
                        if (from == null || to == null || !codes.contains(from) || !codes.contains(to)) {
                           throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "流转边源/目标阶段无效");
                        }

                        if (terminals.contains(from)) {
                           throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "终态阶段不可配置出边：" + from);
                        }

                        if (t.path("approvalRequired").asBoolean(false)) {
                           JsonNode roles = t.path("approverRoleCodes");
                           JsonNode users = t.path("approverUserIds");
                           boolean hasRole = roles.isArray() && roles.size() > 0;
                           boolean hasUser = users.isArray() && users.size() > 0;
                           if (!hasRole && !hasUser) {
                              throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "需审批的流转边须配置审批人（角色或用户）：" + from + " → " + to);
                           }
                        }
                     }
                  }
               }
            }
         } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "snapshot 须包含 stages/transitions 数组");
         }
      } catch (ResponseStatusException var17) {
         throw var17;
      } catch (Exception var18) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "snapshot 校验失败");
      }
   }

   private int countStages(String json) {
      try {
         JsonNode stages = this.objectMapper.readTree(json).path("stages");
         return stages.isArray() ? stages.size() : 0;
      } catch (Exception var3) {
         return 0;
      }
   }

   private static String defaultDraftSnapshot() {
      return "{\"stages\":[{\"code\":\"PENDING\",\"name\":\"\\u5f85\\u786e\\u8ba4\",\"sortOrder\":1,\"type\":\"INITIAL\",\"allowReassign\":true},{\"code\":\"FIXING\",\"name\":\"\\u4fee\\u590d\\u4e2d\",\"sortOrder\":2,\"type\":\"IN_PROGRESS\",\"allowReassign\":true},{\"code\":\"VERIFIED\",\"name\":\"\\u5df2\\u9a8c\\u8bc1\",\"sortOrder\":3,\"type\":\"IN_PROGRESS\",\"allowReassign\":false},{\"code\":\"CLOSED\",\"name\":\"\\u5df2\\u5173\\u95ed\",\"sortOrder\":4,\"type\":\"TERMINAL\",\"allowReassign\":false},{\"code\":\"FALSE_POSITIVE\",\"name\":\"\\u8bef\\u62a5\",\"sortOrder\":5,\"type\":\"ABNORMAL_TERMINAL\",\"allowReassign\":false}],\"transitions\":[{\"from\":\"PENDING\",\"to\":\"FIXING\",\"type\":\"FORWARD\",\"trigger\":\"MANUAL\",\"condition\":\"\",\"allowedRoleCodes\":[\"APP_OWNER\",\"PLATFORM_ADMIN\"],\"approvalRequired\":false,\"approvalMode\":\"ANY\",\"approverRoleCodes\":[],\"approverUserIds\":[],\"remarkRequired\":\"OPTIONAL\",\"attachmentRequired\":\"NONE\"},{\"from\":\"FIXING\",\"to\":\"VERIFIED\",\"type\":\"FORWARD\",\"trigger\":\"MANUAL\",\"condition\":\"\",\"allowedRoleCodes\":[\"APP_OWNER\",\"SUBSYSTEM_OWNER\",\"PLATFORM_ADMIN\"],\"approvalRequired\":false,\"approvalMode\":\"ANY\",\"approverRoleCodes\":[],\"approverUserIds\":[],\"remarkRequired\":\"OPTIONAL\",\"attachmentRequired\":\"OPTIONAL\"},{\"from\":\"VERIFIED\",\"to\":\"CLOSED\",\"type\":\"FORWARD\",\"trigger\":\"RESCAN_PASS\",\"condition\":\"\",\"allowedRoleCodes\":[],\"approvalRequired\":false,\"approvalMode\":\"ANY\",\"approverRoleCodes\":[],\"approverUserIds\":[],\"remarkRequired\":\"NONE\",\"attachmentRequired\":\"NONE\"},{\"from\":\"VERIFIED\",\"to\":\"FIXING\",\"type\":\"BACKWARD\",\"trigger\":\"RESCAN_FAIL\",\"condition\":\"\",\"allowedRoleCodes\":[\"PLATFORM_ADMIN\"],\"approvalRequired\":true,\"approvalMode\":\"ANY\",\"approverRoleCodes\":[\"PLATFORM_ADMIN\"],\"approverUserIds\":[],\"remarkRequired\":\"REQUIRED\",\"attachmentRequired\":\"REQUIRED\"},{\"from\":\"PENDING\",\"to\":\"FALSE_POSITIVE\",\"type\":\"ABNORMAL\",\"trigger\":\"MANUAL\",\"condition\":\"\",\"allowedRoleCodes\":[\"PLATFORM_ADMIN\"],\"approvalRequired\":true,\"approvalMode\":\"ANY\",\"approverRoleCodes\":[\"PLATFORM_ADMIN\"],\"approverUserIds\":[],\"remarkRequired\":\"REQUIRED\",\"attachmentRequired\":\"OPTIONAL\"}]}";
   }

   private static String text(JsonNode n, String field) {
      JsonNode v = n.get(field);
      return v != null && !v.isNull() ? v.asText() : null;
   }

   private static void requireText(String v, String field) {
      if (v == null || v.isBlank()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " required");
      }
   }

   private static String blankToNull(String v) {
      if (v == null) {
         return null;
      } else {
         String t = v.trim();
         return t.isEmpty() ? null : t;
      }
   }

   @Generated
   public WorkflowService(
      final WorkflowRepository workflowRepository,
      final WorkflowVersionRepository workflowVersionRepository,
      final WorkflowBindingRuleRepository bindingRuleRepository,
      final WorkOrderRepository workOrderRepository,
      final OrgUnitRepository orgUnitRepository,
      final SourceTypeRepository sourceTypeRepository,
      final ObjectMapper objectMapper
   ) {
      this.workflowRepository = workflowRepository;
      this.workflowVersionRepository = workflowVersionRepository;
      this.bindingRuleRepository = bindingRuleRepository;
      this.workOrderRepository = workOrderRepository;
      this.orgUnitRepository = orgUnitRepository;
      this.sourceTypeRepository = sourceTypeRepository;
      this.objectMapper = objectMapper;
   }

   public record MatchedWorkflow(Workflow workflow, WorkflowVersion published, WorkflowBindingRule rule, String source) {
   }
}
