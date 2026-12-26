package com.vuln.platform.web;

import com.vuln.platform.domain.SysUser;
import com.vuln.platform.service.MenuPermissionService;
import com.vuln.platform.service.OpLogService;
import com.vuln.platform.service.WorkflowService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/api/v1/system/workflows"})
public class WorkflowController {
   private final WorkflowService workflowService;
   private final CurrentUserResolver currentUserResolver;
   private final OpLogService opLogService;
   private final MenuPermissionService menuPermissionService;

   @GetMapping
   public List<Map<String, Object>> list() {
      return this.workflowService.listWorkflows();
   }

   @GetMapping({"/{id}"})
   public Map<String, Object> get(@PathVariable Long id) {
      return this.workflowService.getWorkflow(id);
   }

   @PostMapping
   public Map<String, Object> create(@RequestBody WorkflowController.WorkflowUpsertBody body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "system.workflows.create");
      Map<String, Object> saved = this.workflowService
         .createWorkflow(body.getCode(), body.getName(), body.getDescription(), body.getEnabled(), body.getIsDefault(), body.getAllowTransitionAttachment());
      this.opLogService.warn("SYSTEM", "WF_CREATE", "新建处置流程", "code=" + body.getCode(), op, request);
      return saved;
   }

   @PutMapping({"/{id}"})
   public Map<String, Object> update(@PathVariable Long id, @RequestBody WorkflowController.WorkflowUpsertBody body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "system.workflows.edit");
      Map<String, Object> saved = this.workflowService
         .updateWorkflow(id, body.getName(), body.getDescription(), body.getEnabled(), body.getIsDefault(), body.getAllowTransitionAttachment());
      this.opLogService.info("SYSTEM", "WF_UPDATE", "更新处置流程", "id=" + id, op, request);
      return saved;
   }

   @DeleteMapping({"/{id}"})
   public Map<String, Object> delete(@PathVariable Long id, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "system.workflows.delete");
      this.workflowService.deleteWorkflow(id);
      this.opLogService.warn("SYSTEM", "WF_DELETE", "删除处置流程", "id=" + id, op, request);
      return Map.of("ok", true);
   }

   @GetMapping({"/{id}/versions"})
   public List<Map<String, Object>> versions(@PathVariable Long id) {
      return this.workflowService.listVersions(id);
   }

   @GetMapping({"/{id}/versions/{versionId}"})
   public Map<String, Object> version(@PathVariable Long id, @PathVariable Long versionId) {
      return this.workflowService.getVersion(id, versionId);
   }

   @GetMapping({"/{id}/draft"})
   public Map<String, Object> draft(@PathVariable Long id) {
      return this.workflowService.getDraft(id);
   }

   @PutMapping({"/{id}/draft"})
   public Map<String, Object> saveDraft(@PathVariable Long id, @RequestBody WorkflowController.DraftBody body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "system.workflows.edit");
      Map<String, Object> saved = this.workflowService.saveDraft(id, body.getSnapshot());
      this.opLogService.info("SYSTEM", "WF_DRAFT_SAVE", "保存流程草稿", "workflowId=" + id, op, request);
      return saved;
   }

   @PostMapping({"/{id}/versions/{versionId}/publish"})
   public Map<String, Object> publish(@PathVariable Long id, @PathVariable Long versionId, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "system.workflows.publish");
      Map<String, Object> saved = this.workflowService.publish(id, versionId);
      this.opLogService.warn("SYSTEM", "WF_PUBLISH", "发布流程版本", "workflowId=" + id + ", versionId=" + versionId, op, request);
      return saved;
   }

   @PostMapping({"/{id}/versions/{versionId}/fork-draft"})
   public Map<String, Object> forkDraft(@PathVariable Long id, @PathVariable Long versionId, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.menuPermissionService.requireAny(op, "system.workflows.edit");
      Map<String, Object> saved = this.workflowService.forkDraft(id, versionId);
      this.opLogService.info("SYSTEM", "WF_FORK_DRAFT", "基于版本新建草稿", "workflowId=" + id + ", fromVersionId=" + versionId, op, request);
      return saved;
   }

   @Generated
   public WorkflowController(
      final WorkflowService workflowService,
      final CurrentUserResolver currentUserResolver,
      final OpLogService opLogService,
      final MenuPermissionService menuPermissionService
   ) {
      this.workflowService = workflowService;
      this.currentUserResolver = currentUserResolver;
      this.opLogService = opLogService;
      this.menuPermissionService = menuPermissionService;
   }

   public static class DraftBody {
      private Object snapshot;

      @Generated
      public Object getSnapshot() {
         return this.snapshot;
      }

      @Generated
      public void setSnapshot(final Object snapshot) {
         this.snapshot = snapshot;
      }
   }

   public static class WorkflowUpsertBody {
      private String code;
      private String name;
      private String description;
      private Boolean enabled;
      private Boolean isDefault;
      private Boolean allowTransitionAttachment;

      @Generated
      public String getCode() {
         return this.code;
      }

      @Generated
      public String getName() {
         return this.name;
      }

      @Generated
      public String getDescription() {
         return this.description;
      }

      @Generated
      public Boolean getEnabled() {
         return this.enabled;
      }

      @Generated
      public Boolean getIsDefault() {
         return this.isDefault;
      }

      @Generated
      public Boolean getAllowTransitionAttachment() {
         return this.allowTransitionAttachment;
      }

      @Generated
      public void setCode(final String code) {
         this.code = code;
      }

      @Generated
      public void setName(final String name) {
         this.name = name;
      }

      @Generated
      public void setDescription(final String description) {
         this.description = description;
      }

      @Generated
      public void setEnabled(final Boolean enabled) {
         this.enabled = enabled;
      }

      @Generated
      public void setIsDefault(final Boolean isDefault) {
         this.isDefault = isDefault;
      }

      @Generated
      public void setAllowTransitionAttachment(final Boolean allowTransitionAttachment) {
         this.allowTransitionAttachment = allowTransitionAttachment;
      }
   }
}
