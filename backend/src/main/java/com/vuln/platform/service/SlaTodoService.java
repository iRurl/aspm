package com.vuln.platform.service;

import com.vuln.platform.domain.AppSubsystem;
import com.vuln.platform.domain.VptModel;
import com.vuln.platform.domain.Vulnerability;
import com.vuln.platform.repository.AppSubsystemRepository;
import com.vuln.platform.repository.VulnCampaignItemRepository;
import com.vuln.platform.repository.VulnerabilityRepository;
import com.vuln.platform.repository.WorkOrderRepository;
import java.sql.Date;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SlaTodoService {
   @Generated
   private static final Logger log = LoggerFactory.getLogger(SlaTodoService.class);
   private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
   private final VptModelService vptModelService;
   private final VulnerabilityRepository vulnerabilityRepository;
   private final VulnCampaignItemRepository campaignItemRepository;
   private final WorkOrderRepository workOrderRepository;
   private final WorkOrderService workOrderService;
   private final WorkflowService workflowService;
   private final AppSubsystemRepository appSubsystemRepository;

   @Scheduled(
      cron = "0 5 * * * *",
      zone = "Asia/Shanghai"
   )
   public void tick() {
      try {
         int created = this.pushDue();
         if (created > 0) {
            log.info("SLA todo push created {} work orders", created);
         }
      } catch (Exception var2) {
         log.error("SLA todo push failed", var2);
      }
   }

   @Transactional
   public int pushDue() {
      VptModel model = this.vptModelService.current();
      if (model != null && model.isSlaPushEnabled()) {
         List<Vulnerability> candidates = this.vulnerabilityRepository.findSlaPushCandidates();
         if (candidates.isEmpty()) {
            return 0;
         } else {
            LocalDate today = LocalDate.now(ZONE);
            Map<Long, LocalDate> campaignDue = this.campaignDeadlines(candidates);
            List<Vulnerability> due = new ArrayList<>();

            for (Vulnerability vuln : candidates) {
               LocalDate effective = vuln.getSlaDueAt();
               LocalDate campaign = campaignDue.get(vuln.getId());
               if (campaign != null && campaign.isBefore(effective)) {
                  effective = campaign;
               }

               if (!effective.isAfter(today)) {
                  due.add(vuln);
               }
            }

            if (due.isEmpty()) {
               return 0;
            } else {
               Map<Long, List<Vulnerability>> byModule = new LinkedHashMap<>();
               List<Vulnerability> solo = new ArrayList<>();
               int created = 0;

               for (Vulnerability vuln : due) {
                  if (!this.workOrderRepository.findActiveByItemVulnerabilityId(vuln.getId()).filter(wo -> wo.isSuspended()).isPresent()) {
                     if (this.workOrderRepository.findActiveByItemVulnerabilityId(vuln.getId()).isPresent()) {
                        this.markPushed(vuln);
                     } else if (vuln.getAppSubsystemId() == null) {
                        solo.add(vuln);
                     } else {
                        byModule.computeIfAbsent(vuln.getAppSubsystemId(), key -> new ArrayList<>()).add(vuln);
                     }
                  }
               }

               for (Entry<Long, List<Vulnerability>> entry : byModule.entrySet()) {
                  this.openAndMark(entry.getValue(), this.moduleTitle(entry.getKey(), entry.getValue().size()));
                  created++;
               }

               for (Vulnerability vulnx : solo) {
                  this.openAndMark(List.of(vulnx), "时限催办 · " + (vulnx.getTitle() == null ? "漏洞" : vulnx.getTitle()));
                  created++;
               }

               return created;
            }
         }
      } else {
         return 0;
      }
   }

   private void openAndMark(List<Vulnerability> vulns, String title) {
      Vulnerability first = vulns.get(0);
      WorkflowService.MatchedWorkflow matched = null;

      try {
         matched = this.workflowLookup(first);
      } catch (RuntimeException var9) {
         matched = null;
      }

      Long workflowId = matched != null && matched.workflow() != null ? matched.workflow().getId() : null;
      Long versionId = matched != null && matched.published() != null ? matched.published().getId() : null;
      this.workOrderService.createBatch(vulns, title, workflowId, versionId, null, null);

      for (Vulnerability vuln : vulns) {
         this.markPushed(vuln);
      }
   }

   private void markPushed(Vulnerability vuln) {
      vuln.setSlaTodoPushed(true);
      this.vulnerabilityRepository.save(vuln);
   }

   private WorkflowService.MatchedWorkflow workflowLookup(Vulnerability vuln) {
      return this.workflowService.resolveForVulnerability(vuln);
   }

   private Map<Long, LocalDate> campaignDeadlines(List<Vulnerability> vulns) {
      List<Long> ids = vulns.stream().map(Vulnerability::getId).toList();
      Map<Long, LocalDate> out = new HashMap<>();
      if (ids.isEmpty()) {
         return out;
      } else {
         for (Object[] row : this.campaignItemRepository.findOpenCampaignDeadlines(ids)) {
            Long vulnId = (Long)row[0];
            LocalDate deadline;
            if (row[1] instanceof LocalDate date) {
               deadline = date;
            } else {
               if (!(row[1] instanceof Date sqlDate)) {
                  continue;
               }

               deadline = sqlDate.toLocalDate();
            }

            LocalDate current = out.get(vulnId);
            if (current == null || deadline.isBefore(current)) {
               out.put(vulnId, deadline);
            }
         }

         return out;
      }
   }

   private String moduleTitle(Long subsystemId, int count) {
      String module = this.appSubsystemRepository.findById(subsystemId).map(AppSubsystem::getName).orElse("模块");
      return "时限催办 · " + module + " · " + count + " 条";
   }

   @Generated
   public SlaTodoService(
      final VptModelService vptModelService,
      final VulnerabilityRepository vulnerabilityRepository,
      final VulnCampaignItemRepository campaignItemRepository,
      final WorkOrderRepository workOrderRepository,
      final WorkOrderService workOrderService,
      final WorkflowService workflowService,
      final AppSubsystemRepository appSubsystemRepository
   ) {
      this.vptModelService = vptModelService;
      this.vulnerabilityRepository = vulnerabilityRepository;
      this.campaignItemRepository = campaignItemRepository;
      this.workOrderRepository = workOrderRepository;
      this.workOrderService = workOrderService;
      this.workflowService = workflowService;
      this.appSubsystemRepository = appSubsystemRepository;
   }
}
