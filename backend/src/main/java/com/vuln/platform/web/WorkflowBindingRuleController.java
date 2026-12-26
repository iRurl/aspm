package com.vuln.platform.web;

import com.vuln.platform.domain.SysUser;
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
@RequestMapping({"/api/v1/system/workflow-binding-rules"})
public class WorkflowBindingRuleController {
   private final WorkflowService workflowService;
   private final CurrentUserResolver currentUserResolver;
   private final OpLogService opLogService;

   @GetMapping
   public List<Map<String, Object>> list() {
      return this.workflowService.listBindingRules();
   }

   @PostMapping
   public Map<String, Object> create(@RequestBody WorkflowBindingRuleController.BindingRuleBody body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      Map<String, Object> saved = this.workflowService
         .createBindingRule(body.getName(), body.getToolTypeCode(), body.getOrgUnitId(), body.getWorkflowId(), body.getPriority(), body.getEnabled());
      this.opLogService.info("SYSTEM", "WF_RULE_CREATE", "新建流程绑定规则", "name=" + body.getName(), op, request);
      return saved;
   }

   @PutMapping({"/{ruleId}"})
   public Map<String, Object> update(@PathVariable Long ruleId, @RequestBody WorkflowBindingRuleController.BindingRuleBody body, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      Map<String, Object> saved = this.workflowService
         .updateBindingRule(ruleId, body.getName(), body.getToolTypeCode(), body.getOrgUnitId(), body.getWorkflowId(), body.getPriority(), body.getEnabled());
      this.opLogService.info("SYSTEM", "WF_RULE_UPDATE", "更新流程绑定规则", "id=" + ruleId, op, request);
      return saved;
   }

   @DeleteMapping({"/{ruleId}"})
   public Map<String, Object> delete(@PathVariable Long ruleId, HttpServletRequest request) {
      SysUser op = this.currentUserResolver.resolve(request);
      this.workflowService.deleteBindingRule(ruleId);
      this.opLogService.warn("SYSTEM", "WF_RULE_DELETE", "删除流程绑定规则", "id=" + ruleId, op, request);
      return Map.of("ok", true);
   }

   @Generated
   public WorkflowBindingRuleController(final WorkflowService workflowService, final CurrentUserResolver currentUserResolver, final OpLogService opLogService) {
      this.workflowService = workflowService;
      this.currentUserResolver = currentUserResolver;
      this.opLogService = opLogService;
   }

   public static class BindingRuleBody {
      private String name;
      private String toolTypeCode;
      private Long orgUnitId;
      private Long workflowId;
      private Integer priority;
      private Boolean enabled;

      @Generated
      public String getName() {
         return this.name;
      }

      @Generated
      public String getToolTypeCode() {
         return this.toolTypeCode;
      }

      @Generated
      public Long getOrgUnitId() {
         return this.orgUnitId;
      }

      @Generated
      public Long getWorkflowId() {
         return this.workflowId;
      }

      @Generated
      public Integer getPriority() {
         return this.priority;
      }

      @Generated
      public Boolean getEnabled() {
         return this.enabled;
      }

      @Generated
      public void setName(final String name) {
         this.name = name;
      }

      @Generated
      public void setToolTypeCode(final String toolTypeCode) {
         this.toolTypeCode = toolTypeCode;
      }

      @Generated
      public void setOrgUnitId(final Long orgUnitId) {
         this.orgUnitId = orgUnitId;
      }

      @Generated
      public void setWorkflowId(final Long workflowId) {
         this.workflowId = workflowId;
      }

      @Generated
      public void setPriority(final Integer priority) {
         this.priority = priority;
      }

      @Generated
      public void setEnabled(final Boolean enabled) {
         this.enabled = enabled;
      }
   }
}
