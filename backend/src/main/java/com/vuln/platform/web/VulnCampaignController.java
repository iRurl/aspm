package com.vuln.platform.web;

import com.vuln.platform.domain.SysUser;
import com.vuln.platform.service.OpLogService;
import com.vuln.platform.service.VulnCampaignService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/api/v1/vuln-campaigns"})
public class VulnCampaignController {
   private final VulnCampaignService campaignService;
   private final CurrentUserResolver currentUserResolver;
   private final OpLogService opLogService;

   @GetMapping
   public Page<Map<String, Object>> list(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      return this.campaignService.list(page, size, user);
   }

   @PostMapping({"/preview"})
   public Map<String, Object> preview(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      return this.campaignService.preview(body, user);
   }

   @PostMapping
   public Map<String, Object> create(@RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      Map<String, Object> created = this.campaignService.create(body, user);
      this.opLogService
         .info(
            "VULN",
            "CREATE_VULN_CAMPAIGN",
            "创建漏洞战役",
            "id=" + created.get("id") + ", name=" + created.get("name") + ", total=" + created.get("total"),
            user,
            request
         );
      return created;
   }

   @GetMapping({"/summary"})
   public Map<String, Object> summary(HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      return this.campaignService.summary(user);
   }

   @GetMapping({"/{id}"})
   public Map<String, Object> detail(@PathVariable Long id, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      this.campaignService.consolidate(id, user);
      return this.campaignService.detail(id, user);
   }

   @PostMapping({"/{id}/close"})
   public Map<String, Object> close(@PathVariable Long id, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      Map<String, Object> closed = this.campaignService.close(id, user);
      this.opLogService.info("VULN", "CLOSE_VULN_CAMPAIGN", "结束漏洞战役", "id=" + id, user, request);
      return closed;
   }

   @PostMapping({"/{id}/items"})
   public Map<String, Object> addItems(@PathVariable Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      List<Long> ids = new ArrayList<>();
      Object raw = body.get("vulnerabilityIds");
      if (raw instanceof List) {
         for (Object item : (List)raw) {
            if (item instanceof Number number) {
               ids.add(number.longValue());
            }
         }
      }

      Map<String, Object> added = this.campaignService.addItems(id, ids, user);
      this.opLogService.info("VULN", "ADD_CAMPAIGN_VULN", "战役添加漏洞", "id=" + id + ", added=" + added.get("added"), user, request);
      return added;
   }

   @DeleteMapping({"/{id}/items/{vulnerabilityId}"})
   public Map<String, Object> removeItem(@PathVariable Long id, @PathVariable Long vulnerabilityId, HttpServletRequest request) {
      SysUser user = this.currentUserResolver.resolve(request);
      Map<String, Object> removed = this.campaignService.removeItem(id, vulnerabilityId, user);
      this.opLogService.info("VULN", "REMOVE_CAMPAIGN_VULN", "战役移出漏洞", "id=" + id + ", vulnerabilityId=" + vulnerabilityId, user, request);
      return removed;
   }

   @Generated
   public VulnCampaignController(final VulnCampaignService campaignService, final CurrentUserResolver currentUserResolver, final OpLogService opLogService) {
      this.campaignService = campaignService;
      this.currentUserResolver = currentUserResolver;
      this.opLogService = opLogService;
   }
}
