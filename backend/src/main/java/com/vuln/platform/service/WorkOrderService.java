package com.vuln.platform.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.vuln.platform.domain.AppSubsystem;
import com.vuln.platform.domain.AppSystem;
import com.vuln.platform.domain.Role;
import com.vuln.platform.domain.SysUser;
import com.vuln.platform.domain.UserRole;
import com.vuln.platform.domain.Vulnerability;
import com.vuln.platform.domain.WorkOrder;
import com.vuln.platform.domain.WorkOrderApproval;
import com.vuln.platform.domain.WorkOrderAttachment;
import com.vuln.platform.domain.WorkOrderHandlerLog;
import com.vuln.platform.domain.WorkOrderItem;
import com.vuln.platform.domain.WorkflowVersion;
import com.vuln.platform.repository.AppSubsystemRepository;
import com.vuln.platform.repository.AppSystemRepository;
import com.vuln.platform.repository.RoleRepository;
import com.vuln.platform.repository.SysUserRepository;
import com.vuln.platform.repository.UserRoleRepository;
import com.vuln.platform.repository.VulnerabilityRepository;
import com.vuln.platform.repository.WorkOrderApprovalRepository;
import com.vuln.platform.repository.WorkOrderAttachmentRepository;
import com.vuln.platform.repository.WorkOrderHandlerLogRepository;
import com.vuln.platform.repository.WorkOrderItemRepository;
import com.vuln.platform.repository.WorkOrderRepository;
import com.vuln.platform.repository.WorkflowRepository;
import com.vuln.platform.repository.WorkflowVersionRepository;
import com.vuln.platform.util.UserLabels;
import com.vuln.platform.web.dto.WorkOrderApprovalDecisionRequest;
import com.vuln.platform.web.dto.WorkOrderItemOutcomesRequest;
import com.vuln.platform.web.dto.WorkOrderReassignRequest;
import com.vuln.platform.web.dto.WorkOrderTransitionRequest;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;
import lombok.Generated;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class WorkOrderService {
   private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
   private final WorkOrderRepository workOrderRepository;
   private final WorkOrderItemRepository workOrderItemRepository;
   private final WorkOrderApprovalRepository approvalRepository;
   private final VulnerabilityRepository vulnerabilityRepository;
   private final WorkflowRepository workflowRepository;
   private final WorkflowVersionRepository workflowVersionRepository;
   private final AppSubsystemRepository appSubsystemRepository;
   private final AppSystemRepository appSystemRepository;
   private final SysUserRepository sysUserRepository;
   private final UserRoleRepository userRoleRepository;
   private final RoleRepository roleRepository;
   private final DataScopeService dataScopeService;
   private final VulnManagementService vulnManagementService;
   private final ObjectMapper objectMapper;
   private final WorkOrderHandlerLogRepository handlerLogRepository;
   private final WorkOrderAttachmentRepository attachmentRepository;
   private final WorkOrderChecklistService workOrderChecklistService;
   private final InAppNotificationService inAppNotificationService;
   @Value("${vuln.storage.dir:./data}")
   private String storageDir;
   private static final long MAX_ATTACH_BYTES = 20971520L;
   private static final Set<String> ATTACH_EXT = Set.of(
      "pdf", "png", "jpg", "jpeg", "gif", "webp", "doc", "docx", "xls", "xlsx", "txt", "log", "zip", "7z", "rar"
   );
   private static final Set<String> ITEM_OUTCOMES = Set.of("FOLLOW", "DEFER", "CLOSE_NOW", "FALSE_POSITIVE", "ACCEPTED");

   @Transactional
   public WorkOrder createForLaunch(
      Vulnerability vuln, Long reportId, Long workflowId, Long workflowVersionId, String launchType, SysUser actor, Long preferredAssigneeId
   ) {
      if (vuln == null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "漏洞不存在");
      } else {
         this.assertNoActiveItem(vuln.getId());
         OffsetDateTime now = OffsetDateTime.now();
         Long assigneeId = preferredAssigneeId != null ? preferredAssigneeId : this.resolveAssignee(vuln, actor);
         WorkOrder wo = new WorkOrder();
         wo.setTicketNo(nextTicketNo(now));
         wo.setTitle(vuln.getTitle() == null ? "漏洞#" + vuln.getId() : vuln.getTitle());
         wo.setVulnerabilityId(vuln.getId());
         wo.setRemediationReportId(reportId);
         WorkOrderService.StageRef start = this.progressStage(workflowVersionId);
         wo.setWorkflowId(workflowId);
         wo.setWorkflowVersionId(workflowVersionId);
         wo.setCurrentStageCode(start.code());
         wo.setDispositionStatus(dispositionFor(start.code(), start.type()));
         wo.setAssigneeId(assigneeId);
         wo.setStatus("ACTIVE");
         wo.setLaunchType(launchType == null ? "MANUAL" : launchType);
         wo.setCreatedBy(actor != null ? actor.getId() : null);
         wo.setCreatedAt(now);
         wo.setUpdatedAt(now);
         WorkOrder saved = (WorkOrder)this.workOrderRepository.save(wo);
         this.addItem(saved.getId(), vuln.getId(), now);
         this.recordHandler(saved.getId(), "CREATE", actor, null, assigneeId, null, start.code(), "创建处置工单", now);
         if (assigneeId != null) {
            this.recordHandler(saved.getId(), "ASSIGN", actor, null, assigneeId, null, start.code(), "指定当前处理人", now);
         }

         this.workOrderChecklistService.generateAndStore(saved, List.of(vuln), actor);
         this.notifyWorkOrder("WORK_ORDER_NEW", saved.getAssigneeId(), actor, saved, Map.of());
         return saved;
      }
   }

   @Transactional
   public WorkOrder createBatch(List<Vulnerability> vulns, String title, Long workflowId, Long workflowVersionId, SysUser actor, Long preferredAssigneeId) {
      return this.createBatchForReport(vulns, null, title, workflowId, workflowVersionId, actor, preferredAssigneeId);
   }

   /** @deprecated */
   @Transactional
   public WorkOrder createBatchForReport(
      List<Vulnerability> vulns, Long reportId, String title, Long workflowId, Long workflowVersionId, SysUser actor, Long preferredAssigneeId
   ) {
      if (vulns != null && !vulns.isEmpty()) {
         for (Vulnerability v : vulns) {
            this.assertNoActiveItem(v.getId());
         }

         Vulnerability first = vulns.get(0);
         OffsetDateTime now = OffsetDateTime.now();
         Long assigneeId = preferredAssigneeId != null ? preferredAssigneeId : this.resolveAssignee(first, actor);
         WorkOrder wo = new WorkOrder();
         wo.setTicketNo(nextTicketNo(now));
         String t = blankToNull(title);
         if (t == null) {
            t = "处置工单 · " + vulns.size() + " 条";
         }

         wo.setTitle(t);
         wo.setVulnerabilityId(first.getId());
         wo.setRemediationReportId(reportId);
         WorkOrderService.StageRef start = this.initialStage(workflowVersionId);
         wo.setWorkflowId(workflowId);
         wo.setWorkflowVersionId(workflowVersionId);
         wo.setCurrentStageCode(start.code());
         wo.setDispositionStatus(dispositionFor(start.code(), start.type()));
         wo.setAssigneeId(assigneeId);
         wo.setStatus("ACTIVE");
         wo.setLaunchType("BATCH");
         wo.setCreatedBy(actor != null ? actor.getId() : null);
         wo.setCreatedAt(now);
         wo.setUpdatedAt(now);
         WorkOrder saved = (WorkOrder)this.workOrderRepository.save(wo);

         for (Vulnerability v : vulns) {
            this.addItem(saved.getId(), v.getId(), now);
         }

         this.recordHandler(saved.getId(), "CREATE", actor, null, assigneeId, null, start.code(), "批量发起处置工单（" + vulns.size() + " 条）", now);
         if (assigneeId != null) {
            this.recordHandler(saved.getId(), "ASSIGN", actor, null, assigneeId, null, start.code(), "指定当前处理人", now);
         }

         this.workOrderChecklistService.generateAndStore(saved, List.copyOf(vulns), actor);
         this.notifyWorkOrder("WORK_ORDER_NEW", saved.getAssigneeId(), actor, saved, Map.of());
         return saved;
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "没有可纳入工单的漏洞");
      }
   }

   private void recordHandler(
      Long workOrderId,
      String eventType,
      SysUser actor,
      Long fromAssigneeId,
      Long toAssigneeId,
      String fromStage,
      String toStage,
      String remark,
      OffsetDateTime at
   ) {
      WorkOrderHandlerLog log = new WorkOrderHandlerLog();
      log.setWorkOrderId(workOrderId);
      log.setEventType(eventType);
      log.setActorId(actor == null ? null : actor.getId());
      log.setFromAssigneeId(fromAssigneeId);
      log.setToAssigneeId(toAssigneeId);
      log.setFromStage(fromStage);
      log.setToStage(toStage);
      log.setRemark(remark);
      log.setCreatedAt(at != null ? at : OffsetDateTime.now());
      this.handlerLogRepository.save(log);
   }

   private void assertNoActiveItem(Long vulnerabilityId) {
      this.workOrderRepository.findActiveByItemVulnerabilityId(vulnerabilityId).ifPresent(wo -> {
         throw new ResponseStatusException(HttpStatus.CONFLICT, "漏洞已有活跃工单：" + wo.getTicketNo());
      });
      this.workOrderRepository.findFirstByVulnerabilityIdAndStatus(vulnerabilityId, "ACTIVE").ifPresent(wo -> {
         if (this.workOrderItemRepository.findByWorkOrderIdOrderByIdAsc(wo.getId()).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "漏洞已有活跃工单：" + wo.getTicketNo());
         }
      });
   }

   private void addItem(Long workOrderId, Long vulnerabilityId, OffsetDateTime now) {
      WorkOrderItem item = new WorkOrderItem();
      item.setWorkOrderId(workOrderId);
      item.setVulnerabilityId(vulnerabilityId);
      item.setActive(true);
      item.setOutcome("FOLLOW");
      item.setCreatedAt(now);
      this.workOrderItemRepository.save(item);
   }

   @Transactional
   public void appendVulnerability(Long workOrderId, Vulnerability vuln, SysUser actor) {
      if (vuln == null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "漏洞不存在");
      } else {
         this.assertNoActiveItem(vuln.getId());
         WorkOrder target = (WorkOrder)this.workOrderRepository
            .findById(workOrderId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "工单不存在"));
         if (!"ACTIVE".equals(target.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "工单已结束");
         } else {
            OffsetDateTime now = OffsetDateTime.now();
            this.addItem(workOrderId, vuln.getId(), now);
            this.recordHandler(workOrderId, "ASSIGN", actor, null, target.getAssigneeId(), null, target.getCurrentStageCode(), "同模块漏洞并入本工单", now);
         }
      }
   }

   @Transactional
   public void rehomeActiveItem(Long vulnerabilityId, Long targetWorkOrderId, SysUser actor) {
      WorkOrderItem current = this.workOrderItemRepository.findFirstByVulnerabilityIdAndActiveTrue(vulnerabilityId).orElse(null);
      if (current != null && !Objects.equals(current.getWorkOrderId(), targetWorkOrderId)) {
         Long sourceId = current.getWorkOrderId();
         current.setActive(false);
         this.workOrderItemRepository.save(current);
         WorkOrder source = (WorkOrder)this.workOrderRepository.findById(sourceId).orElse(null);
         if (source != null) {
            this.closeIfNoActiveItems(source, actor, "同模块漏洞并入其他工单");
         }

         OffsetDateTime now = OffsetDateTime.now();
         this.addItem(targetWorkOrderId, vulnerabilityId, now);
         WorkOrder target = (WorkOrder)this.workOrderRepository.findById(targetWorkOrderId).orElse(null);
         if (target != null) {
            this.recordHandler(targetWorkOrderId, "ASSIGN", actor, null, target.getAssigneeId(), null, target.getCurrentStageCode(), "同模块漏洞并入本工单", now);
         }
      }
   }

   public Long resolveAssignee(Vulnerability vuln, SysUser actor) {
      if (vuln.getAppSubsystemId() != null) {
         Long owner = this.appSubsystemRepository.findById(vuln.getAppSubsystemId()).map(AppSubsystem::getOwnerUserId).orElse(null);
         if (owner != null) {
            return owner;
         }
      }

      if (vuln.getAppSystemId() != null) {
         Long owner = this.appSystemRepository.findById(vuln.getAppSystemId()).map(AppSystem::getOwnerUserId).orElse(null);
         if (owner != null) {
            return owner;
         }
      }

      return actor != null ? actor.getId() : null;
   }

   @Transactional(
      readOnly = true
   )
   public Optional<String> findActiveTicketNo(Long vulnerabilityId) {
      return this.workOrderRepository
         .findActiveByItemVulnerabilityId(vulnerabilityId)
         .or(() -> this.workOrderRepository.findFirstByVulnerabilityIdAndStatus(vulnerabilityId, "ACTIVE"))
         .map(WorkOrder::getTicketNo);
   }

   @Transactional(
      readOnly = true
   )
   public Page<Map<String, Object>> listTodos(String view, int page, int size, SysUser user) {
      Pageable pr = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
      String v = view == null ? "TODO" : view.trim().toUpperCase(Locale.ROOT);
      String json = "[" + user.getId() + "]";
      Page<WorkOrder> pg;
      if ("CREATED".equals(v)) {
         pg = this.workOrderRepository.findByCreatedByOrderByUpdatedAtDesc(user.getId(), pr);
      } else if ("PARTICIPATED".equals(v)) {
         pg = this.workOrderRepository.findParticipatedByUser(user.getId(), json, pr);
      } else if ("OVERDUE".equals(v)) {
         pg = this.overdueTodos(user, pr);
      } else if ("SUSPENDED".equals(v)) {
         pg = this.suspendedTodos(user, pr);
      } else if (("ALL".equals(v) || "ACTIVE".equals(v)) && this.isPlatformAdmin(user.getId())) {
         pg = this.workOrderRepository.findByStatusOrderByUpdatedAtDesc("ACTIVE", pr);
      } else {
         pg = this.workOrderRepository.findTodosForUser(user.getId(), json, pr);
      }

      return pg.map(wo -> this.toSummary(wo, user));
   }

   private Page<WorkOrder> overdueTodos(SysUser user, Pageable pr) {
      OffsetDateTime before = LocalDate.now(ZoneId.of("Asia/Shanghai")).minusDays(7L).atStartOfDay().atOffset(ZoneOffset.ofHours(8));
      DataScopeService.EffectiveScope scope = this.dataScopeService.resolveForUser(user.getId());
      List<WorkOrder> matched = new ArrayList<>();

      for (WorkOrder wo : this.workOrderRepository.findByStatusAndCreatedAtBeforeOrderByUpdatedAtDesc("ACTIVE", before)) {
         if (!wo.isSuspended() && this.overdueVisible(wo, scope)) {
            matched.add(wo);
         }
      }

      int start = (int)Math.min(pr.getOffset(), (long)matched.size());
      int end = Math.min(start + pr.getPageSize(), matched.size());
      return new PageImpl(matched.subList(start, end), pr, matched.size());
   }

   private boolean overdueVisible(WorkOrder wo, DataScopeService.EffectiveScope scope) {
      if (scope.all()) {
         return true;
      } else {
         for (WorkOrderItem item : this.workOrderItemRepository.findByWorkOrderIdAndActiveTrueOrderByIdAsc(wo.getId())) {
            Vulnerability vuln = (Vulnerability)this.vulnerabilityRepository.findById(item.getVulnerabilityId()).orElse(null);
            if (vuln != null && this.dataScopeService.isVisible(vuln, scope)) {
               return true;
            }
         }

         Vulnerability primary = wo.getVulnerabilityId() == null
            ? null
            : (Vulnerability)this.vulnerabilityRepository.findById(wo.getVulnerabilityId()).orElse(null);
         return primary != null && this.dataScopeService.isVisible(primary, scope);
      }
   }

   @Transactional(
      readOnly = true
   )
   public Map<String, Object> detail(Long id, SysUser user) {
      WorkOrder wo = this.requireVisible(id, user);
      return this.toDetail(wo, user);
   }

   @Transactional
   public byte[] downloadChecklist(Long id, SysUser user) {
      WorkOrder wo = this.requireVisible(id, user);
      return this.workOrderChecklistService.readStored(wo, user);
   }

   public String checklistDownloadFilename(Long id) {
      return this.workOrderRepository.findById(id).map(this.workOrderChecklistService::downloadFilename).orElse("漏洞整改清单.xlsx");
   }

   @Transactional(
      readOnly = true
   )
   public Map<String, Object> detailByVuln(Long vulnId, SysUser user) {
      WorkOrder wo = this.workOrderRepository
         .findActiveByItemVulnerabilityId(vulnId)
         .or(() -> this.workOrderRepository.findFirstByVulnerabilityIdAndStatus(vulnId, "ACTIVE"))
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "无活跃工单"));
      this.requireVisible(wo, user);
      return this.toDetail(wo, user);
   }

   @Transactional
   public Map<String, Object> transition(Long id, WorkOrderTransitionRequest req, SysUser user) {
      WorkOrder wo = this.requireVisible(id, user);
      this.assertActive(wo);
      if (wo.getPendingApprovalId() != null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "存在待审批流转，请先完成审批或驳回");
      } else {
         this.assertNotSuspended(wo);
         if (req != null && req.getToStage() != null && !req.getToStage().isBlank()) {
            String toStage = req.getToStage().trim();
            JsonNode transition = this.findTransition(wo, wo.getCurrentStageCode(), toStage);
            if (transition == null) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "当前阶段不可流转至 " + toStage);
            } else {
               this.assertRoleAllowed(user.getId(), transition.path("allowedRoleCodes"));
               String type = text(transition, "type");
               if (type == null) {
                  type = "FORWARD";
               }

               String remark = blankToNull(req.getRemark());
               String remarkReq = text(transition, "remarkRequired");
               if ("REQUIRED".equalsIgnoreCase(remarkReq) && remark == null) {
                  throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "该流转须填写备注");
               } else {
                  this.assertAttachmentReady(wo, transition);
                  this.saveItemOutcomes(wo, req.getItemOutcomes());
                  Map<String, Object> fpWait = this.submitFalsePositiveApprovalIfNeeded(wo, transition, toStage, type, remark, user);
                  if (fpWait != null) {
                     return fpWait;
                  } else if (transition.path("approvalRequired").asBoolean(false)) {
                     WorkOrderApproval approval = this.createPendingApproval(wo, transition, type, remark, user);
                     wo.setPendingApprovalId(approval.getId());
                     wo.setUpdatedAt(OffsetDateTime.now());
                     this.workOrderRepository.save(wo);
                     this.notifyApprovalPending(wo, approval, user, remark);
                     Map<String, Object> out = this.toDetail(wo, user);
                     out.put("pendingApproval", true);
                     out.put("message", "已提交审批，等待审批人处理");
                     return out;
                  } else {
                     WorkOrder splitTo = this.prepareItemsForTransition(wo, type, remark, user, true);
                     if ("CLOSED".equals(wo.getStatus())) {
                        return this.detailWithSplit(wo, user, splitTo, "子项已全部处理，工单已结束");
                     } else {
                        this.applyStageChange(wo, toStage, type, remark, user, "TRANSITION", "流程流转 " + wo.getCurrentStageCode() + " → " + toStage);
                        return this.detailWithSplit(wo, user, splitTo, null);
                     }
                  }
               }
            }
         } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请指定目标阶段 toStage");
         }
      }
   }

   @Transactional
   public Map<String, Object> applyItemOutcomes(Long id, WorkOrderItemOutcomesRequest req, SysUser user) {
      WorkOrder wo = this.requireVisible(id, user);
      this.assertActive(wo);
      if (wo.getPendingApprovalId() != null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "存在待审批流转，暂不可改子项结论");
      } else {
         this.assertNotSuspended(wo);
         if (!this.isAssigneeOrAdmin(wo, user.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "仅当前处理人或管理员可改子项结论");
         } else {
            this.saveItemOutcomes(wo, req == null ? null : req.getItems());
            String remark = req == null ? null : blankToNull(req.getRemark());
            Map<String, Object> fpWait = this.submitFalsePositiveApprovalIfNeeded(wo, null, wo.getCurrentStageCode(), "FORWARD", remark, user);
            if (fpWait != null) {
               return fpWait;
            } else {
               this.prepareItemsForTransition(wo, "BACKWARD", remark, user, false);
               Map<String, Object> out = this.toDetail(wo, user);
               out.put("message", "CLOSED".equals(wo.getStatus()) ? "子项已处理，工单已结束" : "已应用子项结论");
               return out;
            }
         }
      }
   }

   @Transactional
   public Map<String, Object> reassign(Long id, WorkOrderReassignRequest req, SysUser user) {
      WorkOrder wo = this.requireVisible(id, user);
      this.assertActive(wo);
      if (wo.getPendingApprovalId() != null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "存在待审批流转，暂不可转派");
      } else {
         this.assertNotSuspended(wo);
         JsonNode stage = this.findStage(wo, wo.getCurrentStageCode());
         if (stage != null && !stage.path("allowReassign").asBoolean(true)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "当前阶段不允许转派");
         } else if (!this.isAssigneeOrAdmin(wo, user.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "仅当前负责人或管理员可转派");
         } else if (req != null && req.getAssigneeId() != null) {
            SysUser target = (SysUser)this.sysUserRepository
               .findById(req.getAssigneeId())
               .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "目标用户不存在"));
            Long from = wo.getAssigneeId();
            wo.setAssigneeId(target.getId());
            wo.setUpdatedAt(OffsetDateTime.now());
            this.workOrderRepository.save(wo);
            String remark = blankToNull(req.getRemark());
            if (remark == null) {
               remark = "转派给 " + UserLabels.format(target);
            }

            this.recordHandler(
               wo.getId(), "REASSIGN", user, from, target.getId(), wo.getCurrentStageCode(), wo.getCurrentStageCode(), remark, OffsetDateTime.now()
            );

            for (Vulnerability vuln : this.loadActiveVulns(wo)) {
               this.vulnManagementService
                  .recordWorkOrderEvent(
                     vuln,
                     wo.getDispositionStatus(),
                     wo.getDispositionStatus(),
                     "REASSIGN",
                     "转派工单",
                     remark,
                     user,
                     wo.getCurrentStageCode(),
                     wo.getWorkflowVersionId()
                  );
            }

            Map<String, String> extra = new LinkedHashMap<>();
            extra.put("newAssigneeName", Optional.ofNullable(UserLabels.format(target)).orElse(""));
            extra.put("remark", remark);
            extra.put("remarkLine", remarkLine(remark));
            this.notifyWorkOrder("WORK_ORDER_REASSIGN", target.getId(), user, wo, extra);
            if (from != null && !from.equals(target.getId())) {
               this.notifyWorkOrder("WORK_ORDER_REASSIGN_FROM", from, user, wo, extra);
            }

            Map<String, Object> out = this.toDetail(wo, user);
            out.put("previousAssigneeId", from);
            return out;
         } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请指定新负责人");
         }
      }
   }

   @Transactional
   public Map<String, Object> approve(Long id, WorkOrderApprovalDecisionRequest req, SysUser user) {
      return this.decideApproval(id, true, req, user);
   }

   @Transactional
   public Map<String, Object> reject(Long id, WorkOrderApprovalDecisionRequest req, SysUser user) {
      return this.decideApproval(id, false, req, user);
   }

   private Map<String, Object> decideApproval(Long id, boolean approved, WorkOrderApprovalDecisionRequest req, SysUser user) {
      WorkOrder wo = this.requireVisible(id, user);
      this.assertActive(wo);
      if (wo.getPendingApprovalId() == null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "当前无待审批流转");
      } else {
         WorkOrderApproval approval = (WorkOrderApproval)this.approvalRepository
            .findById(wo.getPendingApprovalId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "审批单不存在"));
         if (!"PENDING".equals(approval.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "审批已结束");
         } else {
            List<Long> approvers = approval.getApproverUserIds() == null ? List.of() : approval.getApproverUserIds();
            if (!approvers.contains(user.getId()) && !this.isPlatformAdmin(user.getId())) {
               throw new ResponseStatusException(HttpStatus.FORBIDDEN, "您不在审批人列表中");
            } else {
               OffsetDateTime now = OffsetDateTime.now();
               String decisionRemark = req == null ? null : blankToNull(req.getRemark());
               if (!approved) {
                  approval.setStatus("REJECTED");
                  approval.setDecidedBy(user.getId());
                  approval.setDecidedAt(now);
                  approval.setDecisionRemark(decisionRemark);
                  this.approvalRepository.save(approval);
                  wo.setPendingApprovalId(null);
                  wo.setUpdatedAt(now);
                  this.workOrderRepository.save(wo);
                  String rejectRemark = decisionRemark != null ? decisionRemark : "驳回 " + approval.getFromStage() + " → " + approval.getToStage();
                  this.recordHandler(
                     wo.getId(),
                     "APPROVAL_REJECT",
                     user,
                     wo.getAssigneeId(),
                     wo.getAssigneeId(),
                     approval.getFromStage(),
                     approval.getToStage(),
                     rejectRemark,
                     now
                  );

                  for (Vulnerability vuln : this.loadActiveVulns(wo)) {
                     this.vulnManagementService
                        .recordWorkOrderEvent(
                           vuln,
                           wo.getDispositionStatus(),
                           wo.getDispositionStatus(),
                           "APPROVAL_REJECTED",
                           "审批驳回",
                           rejectRemark,
                           user,
                           wo.getCurrentStageCode(),
                           wo.getWorkflowVersionId()
                        );
                  }

                  this.notifyApprovalResult(wo, approval, user, false, decisionRemark);
                  return this.toDetail(wo, user);
               } else {
                  List<Long> approvedIds = new ArrayList<>(approval.getApprovedUserIds() == null ? List.of() : approval.getApprovedUserIds());
                  if (!approvedIds.contains(user.getId())) {
                     approvedIds.add(user.getId());
                  }

                  approval.setApprovedUserIds(approvedIds);
                  List<Long> countersign = approval.getCountersignUserIds() == null ? List.of() : approval.getCountersignUserIds();
                  Set<Long> approvedSet = new HashSet<>(approvedIds);
                  Set<Long> original = new LinkedHashSet<>(approvers);
                  original.removeAll(countersign);
                  boolean originalDone;
                  if (original.isEmpty()) {
                     originalDone = true;
                  } else if ("ALL".equalsIgnoreCase(approval.getApprovalMode())) {
                     originalDone = approvedSet.containsAll(original);
                  } else {
                     boolean adminVote = this.isPlatformAdmin(user.getId()) && approvedSet.contains(user.getId()) && !countersign.contains(user.getId());
                     originalDone = original.stream().anyMatch(approvedSet::contains) || adminVote;
                  }

                  boolean countersignDone = approvedSet.containsAll(countersign);
                  boolean done = originalDone && countersignDone;
                  if (!done) {
                     this.approvalRepository.save(approval);
                     Map<String, Object> out = this.toDetail(wo, user);
                     out.put("message", countersignDone ? "已记录您的同意，等待其他审批人" : "已记录您的同意，等待加签人");
                     return out;
                  } else {
                     approval.setStatus("APPROVED");
                     approval.setDecidedBy(user.getId());
                     approval.setDecidedAt(now);
                     approval.setDecisionRemark(decisionRemark);
                     this.approvalRepository.save(approval);
                     wo.setPendingApprovalId(null);
                     this.workOrderRepository.save(wo);
                     String remark = decisionRemark;
                     if (decisionRemark == null) {
                        remark = approval.getRemark();
                     }

                     WorkOrder splitTo = this.prepareItemsForTransition(wo, approval.getTransitionType(), remark, user, true);
                     if (!"CLOSED".equals(wo.getStatus()) && approval.getToStage() != null && !approval.getToStage().equals(wo.getCurrentStageCode())) {
                        this.applyStageChange(
                           wo,
                           approval.getToStage(),
                           approval.getTransitionType(),
                           remark,
                           user,
                           "APPROVAL_PASSED",
                           "审批通过 " + approval.getFromStage() + " → " + approval.getToStage()
                        );
                     }

                     this.recordHandler(
                        wo.getId(),
                        "APPROVAL_PASS",
                        user,
                        wo.getAssigneeId(),
                        wo.getAssigneeId(),
                        approval.getFromStage(),
                        approval.getToStage(),
                        remark != null ? remark : "审批通过",
                        OffsetDateTime.now()
                     );
                     this.notifyApprovalResult(wo, approval, user, true, decisionRemark);
                     return this.detailWithSplit(wo, user, splitTo, null);
                  }
               }
            }
         }
      }
   }

   private void applyStageChange(WorkOrder wo, String toStage, String transitionType, String remark, SysUser user, String actionCode, String actionTitle) {
      JsonNode stageNode = this.findStage(wo, toStage);
      String stageType = stageNode == null ? "IN_PROGRESS" : text(stageNode, "type");
      if (stageType == null) {
         stageType = "IN_PROGRESS";
      }

      String fromDisp = wo.getDispositionStatus();
      String toDisp = dispositionFromStage(toStage, stageType);
      boolean markFp = "FALSE_POSITIVE".equals(toStage) || "ABNORMAL_TERMINAL".equals(stageType);
      boolean terminal = "TERMINAL".equals(stageType) || "ABNORMAL_TERMINAL".equals(stageType);
      List<Vulnerability> vulns = this.loadActiveVulns(wo);
      if (vulns.isEmpty()) {
         throw new ResponseStatusException(HttpStatus.NOT_FOUND, "关联漏洞不存在");
      } else {
         String fromStage = wo.getCurrentStageCode();
         wo.setCurrentStageCode(toStage);
         wo.setDispositionStatus(toDisp);
         OffsetDateTime now = OffsetDateTime.now();
         wo.setUpdatedAt(now);
         if (terminal) {
            wo.setStatus("CLOSED");
            wo.setClosedAt(now);
         }

         this.workOrderRepository.save(wo);
         this.recordHandler(wo.getId(), "TRANSITION", user, wo.getAssigneeId(), wo.getAssigneeId(), fromStage, toStage, remark, now);

         for (Vulnerability vuln : vulns) {
            this.vulnManagementService
               .applyFromWorkOrder(vuln, fromDisp, toDisp, actionCode, actionTitle, remark, user, toStage, wo.getWorkflowVersionId(), markFp, terminal);
         }

         if (terminal) {
            this.deactivateItems(wo.getId());
         } else {
            this.autoAssignForStage(wo, toStage, user, now);
         }
      }
   }

   private void autoAssignForStage(WorkOrder wo, String stageCode, SysUser actor, OffsetDateTime now) {
      Long next = this.resolveHandlerForStage(wo, stageCode);
      if (next != null && !Objects.equals(next, wo.getAssigneeId())) {
         Long from = wo.getAssigneeId();
         wo.setAssigneeId(next);
         wo.setUpdatedAt(now);
         this.workOrderRepository.save(wo);
         String stageName = Optional.ofNullable(this.findStage(wo, stageCode)).map(s -> text(s, "name")).orElse(stageCode);
         this.recordHandler(wo.getId(), "AUTO_ASSIGN", actor, from, next, stageCode, stageCode, "进入「" + stageName + "」，自动指定当前处理人", now);

         for (Vulnerability vuln : this.loadActiveVulns(wo)) {
            this.vulnManagementService
               .recordWorkOrderEvent(
                  vuln,
                  wo.getDispositionStatus(),
                  wo.getDispositionStatus(),
                  "AUTO_ASSIGN",
                  "自动指定处理人",
                  "进入阶段「" + stageName + "」",
                  actor,
                  stageCode,
                  wo.getWorkflowVersionId()
               );
         }
      }
   }

   private Long resolveHandlerForStage(WorkOrder wo, String stageCode) {
      WorkOrderService.StageHandlerPolicy policy = this.stageHandlerPolicy(wo, stageCode);
      if (!policy.unrestricted() && !policy.roleCodes().isEmpty()) {
         List<Long> preferred = this.usersWithRoles(policy.preferredRoleCodes());
         List<Long> pool = preferred.isEmpty() ? this.usersWithRoles(policy.roleCodes()) : preferred;
         if (pool.isEmpty()) {
            return wo.getAssigneeId();
         } else {
            Long previous = this.lastAssigneeForStage(wo.getId(), stageCode);
            if (previous != null && pool.contains(previous)) {
               return previous;
            } else {
               return wo.getAssigneeId() != null && pool.contains(wo.getAssigneeId()) ? wo.getAssigneeId() : pool.get(0);
            }
         }
      } else {
         return wo.getAssigneeId();
      }
   }

   private WorkOrderService.StageHandlerPolicy stageHandlerPolicy(WorkOrder wo, String stageCode) {
      JsonNode snap = this.loadSnapshot(wo);
      if (snap != null && snap.path("transitions").isArray()) {
         List<JsonNode> outgoing = new ArrayList<>();
         List<JsonNode> forward = new ArrayList<>();

         for (JsonNode t : snap.path("transitions")) {
            if (stageCode.equals(text(t, "from"))) {
               outgoing.add(t);
               String type = text(t, "type");
               if (type == null || type.isBlank() || "FORWARD".equalsIgnoreCase(type)) {
                  forward.add(t);
               }
            }
         }

         List<JsonNode> use = forward.isEmpty() ? outgoing : forward;
         if (use.isEmpty()) {
            return new WorkOrderService.StageHandlerPolicy(true, Set.of());
         } else {
            LinkedHashSet<String> roles = new LinkedHashSet<>();

            for (JsonNode tx : use) {
               JsonNode allowed = tx.path("allowedRoleCodes");
               if (!allowed.isArray() || allowed.size() == 0) {
                  return new WorkOrderService.StageHandlerPolicy(true, Set.of());
               }

               for (JsonNode r : allowed) {
                  String c = r.asText(null);
                  if (c != null && !c.isBlank()) {
                     roles.add(c.trim());
                  }
               }
            }

            return new WorkOrderService.StageHandlerPolicy(false, roles);
         }
      } else {
         return new WorkOrderService.StageHandlerPolicy(true, Set.of());
      }
   }

   private Long lastAssigneeForStage(Long workOrderId, String stageCode) {
      Long last = null;

      for (WorkOrderHandlerLog h : this.handlerLogRepository.findByWorkOrderIdOrderByCreatedAtAscIdAsc(workOrderId)) {
         if (h.getToAssigneeId() != null && stageCode != null) {
            String et = h.getEventType();
            boolean assignLike = "CREATE".equals(et) || "ASSIGN".equals(et) || "REASSIGN".equals(et) || "AUTO_ASSIGN".equals(et);
            if (assignLike && stageCode.equals(h.getToStage())) {
               last = h.getToAssigneeId();
            }
         }
      }

      return last;
   }

   private List<Long> usersWithRoles(Collection<String> roleCodes) {
      LinkedHashSet<Long> ids = new LinkedHashSet<>();
      if (roleCodes == null) {
         return List.of();
      } else {
         for (String code : roleCodes) {
            this.roleRepository.findByCode(code).ifPresent(role -> {
               for (UserRole ur : this.userRoleRepository.findByRoleId(role.getId())) {
                  this.sysUserRepository.findById(ur.getUserId()).ifPresent(u -> {
                     if ("ACTIVE".equals(u.getStatus())) {
                        ids.add(u.getId());
                     }
                  });
               }
            });
         }

         return ids.stream().sorted().toList();
      }
   }

   private List<Vulnerability> loadActiveVulns(WorkOrder wo) {
      List<WorkOrderItem> items = this.workOrderItemRepository.findByWorkOrderIdAndActiveTrueOrderByIdAsc(wo.getId());
      List<Vulnerability> out = new ArrayList<>();
      if (items.isEmpty()) {
         this.vulnerabilityRepository.findById(wo.getVulnerabilityId()).ifPresent(out::add);
         return out;
      } else {
         for (WorkOrderItem item : items) {
            this.vulnerabilityRepository.findById(item.getVulnerabilityId()).ifPresent(out::add);
         }

         return out;
      }
   }

   private void deactivateItems(Long workOrderId) {
      for (WorkOrderItem item : this.workOrderItemRepository.findByWorkOrderIdAndActiveTrueOrderByIdAsc(workOrderId)) {
         item.setActive(false);
         this.workOrderItemRepository.save(item);
      }
   }

   private void saveItemOutcomes(WorkOrder wo, List<WorkOrderItemOutcomesRequest.ItemOutcome> outcomes) {
      if (outcomes != null && !outcomes.isEmpty()) {
         Map<Long, WorkOrderItem> byId = this.workOrderItemRepository
            .findByWorkOrderIdOrderByIdAsc(wo.getId())
            .stream()
            .collect(Collectors.toMap(WorkOrderItem::getId, it -> (WorkOrderItem)it, (a, b) -> a));

         for (WorkOrderItemOutcomesRequest.ItemOutcome row : outcomes) {
            if (row != null && row.getItemId() != null) {
               WorkOrderItem item = byId.get(row.getItemId());
               if (item == null) {
                  throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "子项不属于本工单：" + row.getItemId());
               }

               if (item.isActive()) {
                  item.setOutcome(normalizeOutcome(row.getOutcome()));
                  this.workOrderItemRepository.save(item);
               }
            }
         }
      }
   }

   private WorkOrder prepareItemsForTransition(WorkOrder wo, String transitionType, String remark, SysUser user, boolean splitDefer) {
      this.applyImmediateItemOutcomes(wo, user, remark);
      WorkOrder followUp = null;
      boolean forward = "FORWARD".equalsIgnoreCase(transitionType) || "ABNORMAL".equalsIgnoreCase(transitionType);
      if (splitDefer && forward) {
         List<WorkOrderItem> active = this.workOrderItemRepository.findByWorkOrderIdAndActiveTrueOrderByIdAsc(wo.getId());
         List<WorkOrderItem> defer = new ArrayList<>();
         List<WorkOrderItem> follow = new ArrayList<>();

         for (WorkOrderItem it : active) {
            if ("DEFER".equals(lenientOutcome(it.getOutcome()))) {
               defer.add(it);
            } else {
               follow.add(it);
            }
         }

         if (!defer.isEmpty() && follow.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "没有可随工单推进的漏洞。请至少将一条设为「随工单推进」，或先点「应用子项结论」关闭已完成项。");
         }

         if (!defer.isEmpty()) {
            followUp = this.splitDeferredItems(wo, defer, user, remark);
         }
      }

      this.closeIfNoActiveItems(wo, user, remark);
      return followUp;
   }

   private void applyImmediateItemOutcomes(WorkOrder wo, SysUser user, String remark) {
      List<WorkOrderItem> active = this.workOrderItemRepository.findByWorkOrderIdAndActiveTrueOrderByIdAsc(wo.getId());
      int closed = 0;

      for (WorkOrderItem it : active) {
         String o = lenientOutcome(it.getOutcome());
         if (!"FOLLOW".equals(o) && !"DEFER".equals(o)) {
            Vulnerability vuln = (Vulnerability)this.vulnerabilityRepository
               .findById(it.getVulnerabilityId())
               .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "关联漏洞不存在"));
            boolean fp = "FALSE_POSITIVE".equals(o);
            boolean ra = "ACCEPTED".equals(o);
            String actionTitle = fp ? "子项关闭·误报" : (ra ? "子项关闭·风险接受" : "子项关闭·已修复");
            this.vulnManagementService
               .applyFromWorkOrder(
                  vuln,
                  vuln.getDispositionStatus(),
                  "CLOSED",
                  "ITEM_CLOSE",
                  actionTitle,
                  remark,
                  user,
                  wo.getCurrentStageCode(),
                  wo.getWorkflowVersionId(),
                  fp,
                  ra,
                  true
               );
            it.setActive(false);
            this.workOrderItemRepository.save(it);
            closed++;
         }
      }

      if (closed > 0) {
         String note = "本单关闭 " + closed + " 条";
         if (remark != null) {
            note = remark + "；" + note;
         }

         this.recordHandler(
            wo.getId(),
            "ITEM_CLOSE",
            user,
            wo.getAssigneeId(),
            wo.getAssigneeId(),
            wo.getCurrentStageCode(),
            wo.getCurrentStageCode(),
            note,
            OffsetDateTime.now()
         );
      }
   }

   private WorkOrder splitDeferredItems(WorkOrder wo, List<WorkOrderItem> defer, SysUser user, String remark) {
      this.workOrderItemRepository
         .findByWorkOrderIdAndActiveTrueOrderByIdAsc(wo.getId())
         .stream()
         .filter(it -> !"DEFER".equals(lenientOutcome(it.getOutcome())))
         .findFirst()
         .ifPresent(keep -> {
            wo.setVulnerabilityId(keep.getVulnerabilityId());
            wo.setUpdatedAt(OffsetDateTime.now());
            this.workOrderRepository.save(wo);
         });
      List<Vulnerability> vulns = new ArrayList<>();

      for (WorkOrderItem it : defer) {
         Vulnerability v = (Vulnerability)this.vulnerabilityRepository
            .findById(it.getVulnerabilityId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "关联漏洞不存在"));
         vulns.add(v);
         it.setActive(false);
         it.setOutcome("DEFER");
      }

      this.workOrderItemRepository.saveAll(defer);
      String title = wo.getTicketNo() + " · 未完成 " + defer.size() + " 条";
      WorkOrder follow = this.createBatchForReport(
         vulns, wo.getRemediationReportId(), title, wo.getWorkflowId(), wo.getWorkflowVersionId(), user, wo.getAssigneeId()
      );
      follow.setLaunchType("SPLIT");
      follow.setSplitFromWorkOrderId(wo.getId());
      this.workOrderRepository.save(follow);

      for (WorkOrderItem it : defer) {
         it.setSplitToWorkOrderId(follow.getId());
      }

      this.workOrderItemRepository.saveAll(defer);
      OffsetDateTime now = OffsetDateTime.now();
      String note = "拆出后续工单 " + follow.getTicketNo() + "（" + defer.size() + " 条未完成）";
      if (remark != null) {
         note = remark + "；" + note;
      }

      this.recordHandler(wo.getId(), "SPLIT_OUT", user, wo.getAssigneeId(), wo.getAssigneeId(), wo.getCurrentStageCode(), wo.getCurrentStageCode(), note, now);
      this.recordHandler(
         follow.getId(), "SPLIT_IN", user, null, follow.getAssigneeId(), null, follow.getCurrentStageCode(), "由 " + wo.getTicketNo() + " 拆出", now
      );
      return follow;
   }

   private void closeIfNoActiveItems(WorkOrder wo, SysUser user, String remark) {
      List<WorkOrderItem> remaining = this.workOrderItemRepository.findByWorkOrderIdAndActiveTrueOrderByIdAsc(wo.getId());
      if (!remaining.isEmpty()) {
         Long header = remaining.get(0).getVulnerabilityId();
         if (!Objects.equals(wo.getVulnerabilityId(), header)) {
            wo.setVulnerabilityId(header);
         }

         wo.setUpdatedAt(OffsetDateTime.now());
         this.workOrderRepository.save(wo);
      } else if (!"CLOSED".equals(wo.getStatus())) {
         OffsetDateTime now = OffsetDateTime.now();
         String fromStage = wo.getCurrentStageCode();
         String toStage = this.resolveTerminalStageCode(wo);
         wo.setStatus("CLOSED");
         wo.setDispositionStatus("CLOSED");
         wo.setCurrentStageCode(toStage);
         wo.setClosedAt(now);
         wo.setUpdatedAt(now);
         this.workOrderRepository.save(wo);
         String note = "子项已全部处理，工单结束";
         if (remark != null) {
            note = remark + "；" + note;
         }

         this.recordHandler(wo.getId(), "ITEM_CLOSE", user, wo.getAssigneeId(), wo.getAssigneeId(), fromStage, toStage, note, now);
      }
   }

   private Map<String, Object> detailWithSplit(WorkOrder wo, SysUser user, WorkOrder splitTo, String message) {
      Map<String, Object> out = this.toDetail(wo, user);
      if (splitTo != null) {
         out.put("splitToWorkOrderId", splitTo.getId());
         out.put("splitToTicketNo", splitTo.getTicketNo());
         String splitMsg = "已拆出后续工单 " + splitTo.getTicketNo();
         out.put("message", message != null && !message.isBlank() ? message + "；" + splitMsg : splitMsg);
      } else if (message != null && !message.isBlank()) {
         out.put("message", message);
      }

      return out;
   }

   private static String normalizeOutcome(String raw) {
      String o = lenientOutcome(raw);
      if (!ITEM_OUTCOMES.contains(o)) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "无效的子项结论: " + raw);
      } else {
         return o;
      }
   }

   private static String lenientOutcome(String raw) {
      return raw != null && !raw.isBlank() ? raw.trim().toUpperCase(Locale.ROOT) : "FOLLOW";
   }

   private boolean hasActiveOutcome(WorkOrder wo, String outcome) {
      for (WorkOrderItem it : this.workOrderItemRepository.findByWorkOrderIdAndActiveTrueOrderByIdAsc(wo.getId())) {
         if (outcome.equals(lenientOutcome(it.getOutcome()))) {
            return true;
         }
      }

      return false;
   }

   private JsonNode findFalsePositiveTransition(WorkOrder wo) {
      JsonNode snap = this.loadSnapshot(wo);
      if (snap != null && snap.path("transitions").isArray()) {
         String from = wo.getCurrentStageCode();
         JsonNode fallback = null;

         for (JsonNode t : snap.path("transitions")) {
            if (from.equals(text(t, "from"))) {
               String to = text(t, "to");
               if ("FALSE_POSITIVE".equals(to)) {
                  return t;
               }

               JsonNode stage = this.findStage(wo, to);
               if (stage != null && "ABNORMAL_TERMINAL".equals(text(stage, "type"))) {
                  String name = text(stage, "name");
                  if (name != null && name.contains("误报")) {
                     return t;
                  }

                  if (fallback == null) {
                     fallback = t;
                  }
               }
            }
         }

         return fallback;
      } else {
         return null;
      }
   }

   private JsonNode falsePositiveApprovalSpec(WorkOrder wo, String intendedToStage) {
      JsonNode configured = this.findFalsePositiveTransition(wo);
      if (configured != null) {
         return configured;
      } else {
         ObjectNode n = this.objectMapper.createObjectNode();
         n.put("to", intendedToStage);
         n.put("approvalRequired", true);
         n.put("approvalMode", "ANY");
         n.put("remarkRequired", "REQUIRED");
         n.putArray("approverRoleCodes").add("PLATFORM_ADMIN");
         n.putArray("approverUserIds");
         return n;
      }
   }

   private Map<String, Object> submitFalsePositiveApprovalIfNeeded(
      WorkOrder wo, JsonNode currentTransition, String intendedToStage, String type, String remark, SysUser user
   ) {
      if (!this.hasActiveOutcome(wo, "FALSE_POSITIVE")) {
         return null;
      } else if (currentTransition != null && currentTransition.path("approvalRequired").asBoolean(false)) {
         return null;
      } else {
         JsonNode spec = this.falsePositiveApprovalSpec(wo, intendedToStage);
         if (!spec.path("approvalRequired").asBoolean(true)) {
            return null;
         } else if ("REQUIRED".equalsIgnoreCase(text(spec, "remarkRequired")) && remark == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "误报须填写备注");
         } else {
            JsonNode used = spec;
            if (spec.isObject()) {
               ObjectNode copy = (ObjectNode)spec.deepCopy();
               copy.put("to", intendedToStage);
               used = copy;
            }

            WorkOrderApproval approval = this.createPendingApproval(wo, used, type, remark, user);
            wo.setPendingApprovalId(approval.getId());
            wo.setUpdatedAt(OffsetDateTime.now());
            this.workOrderRepository.save(wo);
            this.notifyApprovalPending(wo, approval, user, remark);
            Map<String, Object> out = this.toDetail(wo, user);
            out.put("pendingApproval", true);
            out.put("message", "误报已提交审批，通过后才会关闭对应漏洞");
            return out;
         }
      }
   }

   private WorkOrderApproval createPendingApproval(WorkOrder wo, JsonNode transition, String type, String remark, SysUser user) {
      List<Long> approverIds = this.resolveApprovers(transition);
      if (approverIds.isEmpty()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "未解析到审批人，请检查流程配置");
      } else {
         WorkOrderApproval a = new WorkOrderApproval();
         a.setWorkOrderId(wo.getId());
         a.setFromStage(wo.getCurrentStageCode());
         a.setToStage(text(transition, "to"));
         a.setTransitionType(type);
         a.setStatus("PENDING");
         String mode = text(transition, "approvalMode");
         a.setApprovalMode(mode != null && !mode.isBlank() ? mode : "ANY");
         a.setRemark(remark);
         a.setApproverUserIds(approverIds);
         a.setApprovedUserIds(new ArrayList<>());
         a.setCountersignUserIds(new ArrayList<>());
         a.setCreatedBy(user.getId());
         a.setCreatedAt(OffsetDateTime.now());
         return (WorkOrderApproval)this.approvalRepository.save(a);
      }
   }

   private List<Long> resolveApprovers(JsonNode transition) {
      LinkedHashSet<Long> ids = new LinkedHashSet<>();
      JsonNode users = transition.path("approverUserIds");
      if (users.isArray()) {
         for (JsonNode n : users) {
            if (n.isNumber()) {
               ids.add(n.asLong());
            }
         }
      }

      JsonNode roles = transition.path("approverRoleCodes");
      if (roles.isArray()) {
         for (JsonNode nx : roles) {
            String code = nx.asText(null);
            if (code != null && !code.isBlank()) {
               this.roleRepository.findByCode(code.trim()).ifPresent(role -> {
                  for (UserRole ur : this.userRoleRepository.findByRoleId(role.getId())) {
                     ids.add(ur.getUserId());
                  }
               });
            }
         }
      }

      return new ArrayList<>(ids);
   }

   private JsonNode findTransition(WorkOrder wo, String from, String to) {
      JsonNode snap = this.loadSnapshot(wo);
      if (snap == null) {
         return null;
      } else {
         JsonNode transitions = snap.path("transitions");
         if (!transitions.isArray()) {
            return null;
         } else {
            for (JsonNode t : transitions) {
               if (from.equals(text(t, "from")) && to.equals(text(t, "to"))) {
                  return t;
               }
            }

            return null;
         }
      }
   }

   private String effectiveStageCode(WorkOrder wo) {
      String current = wo.getCurrentStageCode();
      if (!"CLOSED".equals(wo.getStatus())) {
         return current;
      } else {
         JsonNode cur = current == null ? null : this.findStage(wo, current);
         String type = cur == null ? null : text(cur, "type");
         return !"TERMINAL".equals(type) && !"ABNORMAL_TERMINAL".equals(type) ? this.resolveTerminalStageCode(wo) : current;
      }
   }

   private String resolveTerminalStageCode(WorkOrder wo) {
      JsonNode snap = this.loadSnapshot(wo);
      if (snap != null && snap.path("stages").isArray()) {
         String anyTerminal = null;
         List<JsonNode> nodes = new ArrayList<>();
         snap.path("stages").forEach(nodes::add);
         nodes.sort(Comparator.comparingInt(nx -> nx.path("sortOrder").asInt(0)));

         for (JsonNode n : nodes) {
            String code = text(n, "code");
            if (code != null && !code.isBlank() && "TERMINAL".equals(text(n, "type"))) {
               if ("CLOSED".equals(code)) {
                  return code;
               }

               if (anyTerminal == null) {
                  anyTerminal = code;
               }
            }
         }

         return anyTerminal != null ? anyTerminal : currentOrClosed(wo);
      } else {
         return currentOrClosed(wo);
      }
   }

   private static String currentOrClosed(WorkOrder wo) {
      String current = wo.getCurrentStageCode();
      return current != null && !current.isBlank() ? current : "CLOSED";
   }

   private JsonNode findStage(WorkOrder wo, String code) {
      if (code != null && !code.isBlank()) {
         JsonNode snap = this.loadSnapshot(wo);
         if (snap == null) {
            return null;
         } else {
            JsonNode stages = snap.path("stages");
            if (!stages.isArray()) {
               return null;
            } else {
               for (JsonNode s : stages) {
                  if (code.equals(text(s, "code"))) {
                     return s;
                  }
               }

               return null;
            }
         }
      } else {
         return null;
      }
   }

   private JsonNode loadSnapshot(WorkOrder wo) {
      return wo.getWorkflowVersionId() == null ? null : this.workflowVersionRepository.findById(wo.getWorkflowVersionId()).map(v -> {
         try {
            return this.objectMapper.readTree(v.getSnapshotJson());
         } catch (Exception var3) {
            return null;
         }
      }).orElse(null);
   }

   private List<Map<String, Object>> availableTransitions(WorkOrder wo, SysUser user) {
      List<Map<String, Object>> out = new ArrayList<>();
      if ("ACTIVE".equals(wo.getStatus()) && wo.getPendingApprovalId() == null) {
         JsonNode snap = this.loadSnapshot(wo);
         if (snap == null) {
            return out;
         } else {
            Set<String> myRoles = this.roleCodesOf(user.getId());
            boolean admin = myRoles.contains("PLATFORM_ADMIN");
            JsonNode transitions = snap.path("transitions");
            if (!transitions.isArray()) {
               return out;
            } else {
               Iterator var8 = transitions.iterator();

               while (true) {
                  JsonNode t;
                  while (true) {
                     if (!var8.hasNext()) {
                        return out;
                     }

                     t = (JsonNode)var8.next();
                     if (wo.getCurrentStageCode().equals(text(t, "from"))) {
                        String trigger = text(t, "trigger");
                        if (trigger == null
                           || "MANUAL".equalsIgnoreCase(trigger)
                           || "RESCAN_PASS".equalsIgnoreCase(trigger)
                           || "RESCAN_FAIL".equalsIgnoreCase(trigger)) {
                           JsonNode allowed = t.path("allowedRoleCodes");
                           if (!allowed.isArray() || allowed.size() <= 0 || admin) {
                              break;
                           }

                           boolean ok = false;

                           for (JsonNode r : allowed) {
                              if (myRoles.contains(r.asText())) {
                                 ok = true;
                                 break;
                              }
                           }

                           if (ok) {
                              break;
                           }
                        }
                     }
                  }

                  Map<String, Object> row = new LinkedHashMap<>();
                  row.put("from", text(t, "from"));
                  row.put("to", text(t, "to"));
                  row.put("type", text(t, "type"));
                  row.put("approvalRequired", t.path("approvalRequired").asBoolean(false));
                  row.put("remarkRequired", text(t, "remarkRequired"));
                  row.put("attachmentRequired", text(t, "attachmentRequired"));
                  JsonNode toStage = this.findStage(wo, text(t, "to"));
                  row.put("toName", toStage == null ? text(t, "to") : text(toStage, "name"));
                  out.add(row);
               }
            }
         }
      } else {
         return out;
      }
   }

   private void assertRoleAllowed(Long userId, JsonNode allowedRoleCodes) {
      if (allowedRoleCodes != null && allowedRoleCodes.isArray() && allowedRoleCodes.size() != 0) {
         if (!this.isPlatformAdmin(userId)) {
            Set<String> mine = this.roleCodesOf(userId);

            for (JsonNode r : allowedRoleCodes) {
               if (mine.contains(r.asText())) {
                  return;
               }
            }

            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "当前角色无权执行该流转");
         }
      }
   }

   private Set<String> roleCodesOf(Long userId) {
      List<UserRole> links = this.userRoleRepository.findByUserId(userId);
      if (links.isEmpty()) {
         return Set.of();
      } else {
         Map<Long, String> codeById = this.roleRepository.findAll().stream().collect(Collectors.toMap(Role::getId, Role::getCode, (a, b) -> a));
         Set<String> out = new HashSet<>();

         for (UserRole ur : links) {
            String c = codeById.get(ur.getRoleId());
            if (c != null) {
               out.add(c);
            }
         }

         return out;
      }
   }

   private boolean isPlatformAdmin(Long userId) {
      return this.roleCodesOf(userId).contains("PLATFORM_ADMIN");
   }

   private boolean isAssigneeOrAdmin(WorkOrder wo, Long userId) {
      return Objects.equals(wo.getAssigneeId(), userId) || this.isPlatformAdmin(userId);
   }

   private WorkOrder requireVisible(Long id, SysUser user) {
      WorkOrder wo = (WorkOrder)this.workOrderRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "工单不存在"));
      this.requireVisible(wo, user);
      return wo;
   }

   private void requireVisible(WorkOrder wo, SysUser user) {
      if (!this.isWorkOrderParticipant(wo, user.getId())) {
         DataScopeService.EffectiveScope scope = this.dataScopeService.resolveForUser(user.getId());
         List<Vulnerability> vulns = this.loadActiveVulns(wo);
         if (vulns.isEmpty()) {
            this.vulnerabilityRepository.findById(wo.getVulnerabilityId()).ifPresent(vulns::add);
         }

         boolean visible = vulns.stream().anyMatch(v -> this.dataScopeService.isVisible(v, scope));
         if (!visible) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "工单不存在");
         }
      }
   }

   public boolean userCanAccessVulnerabilityViaWorkOrder(Long vulnId, SysUser user) {
      if (vulnId != null && user != null && user.getId() != null) {
         for (Long woId : this.workOrderItemRepository.findWorkOrderIdsByVulnerabilityId(vulnId)) {
            WorkOrder wo = (WorkOrder)this.workOrderRepository.findById(woId).orElse(null);
            if (wo != null && this.isWorkOrderParticipant(wo, user.getId())) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   private boolean isWorkOrderParticipant(WorkOrder wo, Long userId) {
      if (userId == null) {
         return false;
      } else if (this.isPlatformAdmin(userId)) {
         return true;
      } else if (Objects.equals(wo.getAssigneeId(), userId) || Objects.equals(wo.getCreatedBy(), userId)) {
         return true;
      } else {
         return !this.canApprove(wo, userId) && !this.wasApprover(wo.getId(), userId)
            ? this.handlerLogRepository
               .findByWorkOrderIdOrderByCreatedAtAscIdAsc(wo.getId())
               .stream()
               .anyMatch(
                  h -> Objects.equals(h.getActorId(), userId) || Objects.equals(h.getToAssigneeId(), userId) || Objects.equals(h.getFromAssigneeId(), userId)
               )
            : true;
      }
   }

   private void assertActive(WorkOrder wo) {
      if (!"ACTIVE".equals(wo.getStatus())) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "工单已结束");
      }
   }

   private void assertNotSuspended(WorkOrder wo) {
      if (wo.isSuspended()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "工单已挂起，请先恢复");
      }
   }

   @Transactional
   public Map<String, Object> suspend(Long id, String remark, String resumePlan, LocalDate resumeDueOn, SysUser user) {
      WorkOrder wo = this.requireVisible(id, user);
      this.assertActive(wo);
      if (wo.getPendingApprovalId() != null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "存在待审批流转，请先完成审批或驳回");
      } else if (wo.isSuspended()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "工单已挂起");
      } else if (!this.isAssigneeOrAdmin(wo, user.getId())) {
         throw new ResponseStatusException(HttpStatus.FORBIDDEN, "仅当前处理人或管理员可挂起");
      } else {
         String note = blankToNull(remark);
         if (note == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请填写挂起备注");
         } else {
            String plan = resumePlan == null ? "" : resumePlan.trim().toUpperCase(Locale.ROOT);
            if (!"DATE".equals(plan) && !"TBD".equals(plan)) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择预计恢复日，或选择待定");
            } else {
               if ("DATE".equals(plan)) {
                  if (resumeDueOn == null) {
                     throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择预计恢复日");
                  }

                  if (resumeDueOn.isBefore(LocalDate.now(ZoneId.of("Asia/Shanghai")))) {
                     throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "预计恢复日不能早于今天");
                  }
               } else {
                  resumeDueOn = null;
               }

               OffsetDateTime now = OffsetDateTime.now();
               wo.setSuspended(true);
               wo.setSuspendRemark(note);
               wo.setSuspendedAt(now);
               wo.setSuspendedBy(user.getId());
               wo.setResumePlan(plan);
               wo.setResumeDueOn(resumeDueOn);
               wo.setUpdatedAt(now);
               this.workOrderRepository.save(wo);
               this.markItemsOnHold(wo, true);
               String planText = "TBD".equals(plan) ? "预计恢复日待定" : "预计恢复日 " + resumeDueOn;
               this.recordHandler(
                  wo.getId(),
                  "SUSPEND",
                  user,
                  wo.getAssigneeId(),
                  wo.getAssigneeId(),
                  wo.getCurrentStageCode(),
                  wo.getCurrentStageCode(),
                  note + "；" + planText,
                  now
               );
               return this.toDetail(wo, user);
            }
         }
      }
   }

   @Transactional
   public Map<String, Object> resume(Long id, SysUser user) {
      WorkOrder wo = this.requireVisible(id, user);
      this.assertActive(wo);
      if (!wo.isSuspended()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "工单未挂起");
      } else if (!this.isAssigneeOrAdmin(wo, user.getId())) {
         throw new ResponseStatusException(HttpStatus.FORBIDDEN, "仅当前处理人或管理员可恢复");
      } else {
         LocalDate start = wo.getSuspendedAt() == null
            ? LocalDate.now(ZoneId.of("Asia/Shanghai"))
            : wo.getSuspendedAt().atZoneSameInstant(ZoneId.of("Asia/Shanghai")).toLocalDate();
         LocalDate today = LocalDate.now(ZoneId.of("Asia/Shanghai"));
         int days = (int)Math.max(0L, ChronoUnit.DAYS.between(start, today));
         this.extendSlaForItems(wo, days);
         wo.setSuspendExtendedDays(wo.getSuspendExtendedDays() + days);
         wo.setSuspended(false);
         wo.setUpdatedAt(OffsetDateTime.now());
         this.workOrderRepository.save(wo);
         this.markItemsOnHold(wo, false);
         this.recordHandler(
            wo.getId(),
            "RESUME",
            user,
            wo.getAssigneeId(),
            wo.getAssigneeId(),
            wo.getCurrentStageCode(),
            wo.getCurrentStageCode(),
            "恢复办理，因挂起顺延 " + days + " 天",
            OffsetDateTime.now()
         );
         return this.toDetail(wo, user);
      }
   }

   @Transactional
   public Map<String, Object> countersign(Long id, String remark, String toStage, List<Long> userIds, SysUser user) {
      WorkOrder wo = this.requireVisible(id, user);
      this.assertActive(wo);
      if (wo.isSuspended()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "工单已挂起，不能加签");
      } else {
         String note = blankToNull(remark);
         if (note == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "加签必须填写备注");
         } else {
            List<Long> added = this.normalizeCountersignUsers(userIds, user);
            OffsetDateTime now = OffsetDateTime.now();
            if (wo.getPendingApprovalId() != null) {
               WorkOrderApproval approval = (WorkOrderApproval)this.approvalRepository
                  .findById(wo.getPendingApprovalId())
                  .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "审批单不存在"));
               if (!"PENDING".equals(approval.getStatus())) {
                  throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "审批已结束，不能加签");
               } else if (!this.canActOnCountersign(wo, approval, user)) {
                  throw new ResponseStatusException(HttpStatus.FORBIDDEN, "仅当前处理人、尚未表态的审批人或管理员可加签");
               } else {
                  List<Long> approvers = new ArrayList<>(approval.getApproverUserIds() == null ? List.of() : approval.getApproverUserIds());
                  List<Long> countersignIds = new ArrayList<>(approval.getCountersignUserIds() == null ? List.of() : approval.getCountersignUserIds());

                  for (Long uid : added) {
                     if (approvers.contains(uid)) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不能加签已在审批名单中的人");
                     }

                     approvers.add(uid);
                     countersignIds.add(uid);
                  }

                  approval.setApproverUserIds(approvers);
                  approval.setCountersignUserIds(countersignIds);
                  String merged = approval.getRemark() != null && !approval.getRemark().isBlank() ? approval.getRemark() + "\n加签：" + note : "加签：" + note;
                  approval.setRemark(merged);
                  this.approvalRepository.save(approval);
                  this.recordHandler(
                     wo.getId(),
                     "COUNTERSIGN",
                     user,
                     wo.getAssigneeId(),
                     wo.getAssigneeId(),
                     approval.getFromStage(),
                     approval.getToStage(),
                     "加签：" + this.namesOf(added) + "。" + note,
                     now
                  );
                  this.notifyApprovalPendingTo(wo, approval, user, note, added);
                  Map<String, Object> out = this.toDetail(wo, user);
                  out.put("message", "已加签，须加签人全部同意后才会继续");
                  return out;
               }
            } else if (!this.isAssigneeOrAdmin(wo, user.getId())) {
               throw new ResponseStatusException(HttpStatus.FORBIDDEN, "仅当前处理人或管理员可加签");
            } else if (toStage != null && !toStage.isBlank()) {
               JsonNode transition = this.findTransition(wo, wo.getCurrentStageCode(), toStage.trim());
               if (transition == null) {
                  throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "当前阶段不能流转到该目标");
               } else {
                  this.assertRoleAllowed(user.getId(), transition.path("allowedRoleCodes"));
                  if (transition.path("approvalRequired").asBoolean(false)) {
                     throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "该流转已配置审批，请先提交流转，待审批生成后再加签");
                  } else {
                     String type = text(transition, "type");
                     WorkOrderApproval approval = new WorkOrderApproval();
                     approval.setWorkOrderId(wo.getId());
                     approval.setFromStage(wo.getCurrentStageCode());
                     approval.setToStage(toStage.trim());
                     approval.setTransitionType(type != null && !type.isBlank() ? type : "FORWARD");
                     approval.setStatus("PENDING");
                     approval.setApprovalMode("ALL");
                     approval.setRemark(note);
                     approval.setApproverUserIds(new ArrayList<>(added));
                     approval.setApprovedUserIds(new ArrayList<>());
                     approval.setCountersignUserIds(new ArrayList<>(added));
                     approval.setCreatedBy(user.getId());
                     approval.setCreatedAt(now);
                     this.approvalRepository.save(approval);
                     wo.setPendingApprovalId(approval.getId());
                     wo.setUpdatedAt(now);
                     this.workOrderRepository.save(wo);
                     this.recordHandler(
                        wo.getId(),
                        "COUNTERSIGN",
                        user,
                        wo.getAssigneeId(),
                        wo.getAssigneeId(),
                        approval.getFromStage(),
                        approval.getToStage(),
                        "临时加签：" + this.namesOf(added) + "。" + note,
                        now
                     );
                     this.notifyApprovalPendingTo(wo, approval, user, note, added);
                     Map<String, Object> out = this.toDetail(wo, user);
                     out.put("message", "已发起临时加签，全部同意后进入下一步");
                     return out;
                  }
               }
            } else {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择加签通过后要进入的阶段");
            }
         }
      }
   }

   private List<Long> normalizeCountersignUsers(List<Long> userIds, SysUser operator) {
      if (userIds != null && !userIds.isEmpty()) {
         LinkedHashSet<Long> ids = new LinkedHashSet<>();

         for (Long uid : userIds) {
            if (uid != null) {
               if (operator != null && uid.equals(operator.getId())) {
                  throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不能加签自己");
               }

               if (this.sysUserRepository.findById(uid).isEmpty()) {
                  throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "加签人不存在");
               }

               ids.add(uid);
            }
         }

         if (ids.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择加签人");
         } else {
            return new ArrayList<>(ids);
         }
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择加签人");
      }
   }

   private boolean canActOnCountersign(WorkOrder wo, WorkOrderApproval approval, SysUser user) {
      if (!this.isAssigneeOrAdmin(wo, user.getId()) && !this.isPlatformAdmin(user.getId())) {
         List<Long> approvers = approval.getApproverUserIds() == null ? List.of() : approval.getApproverUserIds();
         List<Long> approved = approval.getApprovedUserIds() == null ? List.of() : approval.getApprovedUserIds();
         return approvers.contains(user.getId()) && !approved.contains(user.getId());
      } else {
         return true;
      }
   }

   private boolean canCountersign(WorkOrder wo, SysUser user) {
      if (!"ACTIVE".equals(wo.getStatus()) || wo.isSuspended()) {
         return false;
      } else {
         return wo.getPendingApprovalId() == null
            ? this.isAssigneeOrAdmin(wo, user.getId())
            : this.approvalRepository
               .findById(wo.getPendingApprovalId())
               .filter(a -> "PENDING".equals(a.getStatus()))
               .map(a -> this.canActOnCountersign(wo, a, user))
               .orElse(false);
      }
   }

   private String namesOf(List<Long> userIds) {
      return userIds.stream().map(this::displayName).collect(Collectors.joining("、"));
   }

   private void markItemsOnHold(WorkOrder wo, boolean onHold) {
      for (WorkOrderItem item : this.workOrderItemRepository.findByWorkOrderIdAndActiveTrueOrderByIdAsc(wo.getId())) {
         this.vulnerabilityRepository.findById(item.getVulnerabilityId()).ifPresent(vuln -> {
            if (onHold && vuln.getSlaDueAt() != null && vuln.getSlaDueOriginal() == null) {
               vuln.setSlaDueOriginal(vuln.getSlaDueAt());
            }

            vuln.setSlaOnHold(onHold);
            this.vulnerabilityRepository.save(vuln);
         });
      }
   }

   private void extendSlaForItems(WorkOrder wo, int days) {
      if (days > 0) {
         for (WorkOrderItem item : this.workOrderItemRepository.findByWorkOrderIdAndActiveTrueOrderByIdAsc(wo.getId())) {
            this.vulnerabilityRepository.findById(item.getVulnerabilityId()).ifPresent(vuln -> {
               if (vuln.getSlaDueAt() != null) {
                  if (vuln.getSlaDueOriginal() == null) {
                     vuln.setSlaDueOriginal(vuln.getSlaDueAt());
                  }

                  vuln.setSlaDueAt(vuln.getSlaDueAt().plusDays(days));
                  this.vulnerabilityRepository.save(vuln);
               }
            });
         }
      }
   }

   private Page<WorkOrder> suspendedTodos(SysUser user, Pageable pr) {
      List<WorkOrder> matched = new ArrayList<>();
      DataScopeService.EffectiveScope scope = this.dataScopeService.resolveForUser(user.getId());
      boolean admin = this.isPlatformAdmin(user.getId());

      for (WorkOrder wo : this.workOrderRepository.findByStatusAndSuspendedTrueOrderByUpdatedAtDesc("ACTIVE")) {
         if ((admin || wo.getAssigneeId() != null && wo.getAssigneeId().equals(user.getId())) && this.overdueVisible(wo, scope)) {
            matched.add(wo);
         }
      }

      int start = (int)Math.min(pr.getOffset(), (long)matched.size());
      int end = Math.min(start + pr.getPageSize(), matched.size());
      return new PageImpl(matched.subList(start, end), pr, matched.size());
   }

   private Map<String, Object> toSummary(WorkOrder wo, SysUser user) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", wo.getId());
      m.put("ticketNo", wo.getTicketNo());
      m.put("title", wo.getTitle());
      m.put("vulnerabilityId", wo.getVulnerabilityId());
      m.put("remediationReportId", wo.getRemediationReportId());
      String stageCode = this.effectiveStageCode(wo);
      m.put("currentStageCode", stageCode);
      m.put("dispositionStatus", wo.getDispositionStatus());
      m.put("assigneeId", wo.getAssigneeId());
      m.put("assigneeName", this.displayName(wo.getAssigneeId()));
      m.put("status", wo.getStatus());
      m.put("launchType", wo.getLaunchType());
      m.put("pendingApprovalId", wo.getPendingApprovalId());
      m.put("createdBy", wo.getCreatedBy());
      m.put("createdAt", wo.getCreatedAt());
      m.put("updatedAt", wo.getUpdatedAt());
      m.put("todoType", this.todoType(wo, user));
      List<WorkOrderItem> items = this.workOrderItemRepository.findByWorkOrderIdOrderByIdAsc(wo.getId());
      m.put("itemCount", items.isEmpty() ? 1 : items.size());
      if (wo.getPendingApprovalId() != null) {
         Map<String, Object> preview = this.itemOutcomePreviewFrom(items);
         m.put("itemChangePreview", preview);
         if (Boolean.TRUE.equals(preview.get("willSplit"))) {
            m.put("pendingSplitHint", preview.get("summary"));
         }
      }

      JsonNode stage = this.findStage(wo, stageCode);
      m.put("currentStageName", stage == null ? stageCode : text(stage, "name"));
      m.put("suspended", wo.isSuspended());
      m.put("suspendRemark", wo.getSuspendRemark());
      m.put("suspendedAt", wo.getSuspendedAt());
      m.put("resumePlan", wo.getResumePlan());
      m.put("resumeDueOn", wo.getResumeDueOn());
      m.put("suspendExtendedDays", wo.getSuspendExtendedDays());
      return m;
   }

   private Map<String, Object> toDetail(WorkOrder wo, SysUser user) {
      Map<String, Object> m = this.toSummary(wo, user);
      m.put("workflowId", wo.getWorkflowId());
      m.put("workflowVersionId", wo.getWorkflowVersionId());
      if (wo.getWorkflowId() != null) {
         this.workflowRepository.findById(wo.getWorkflowId()).ifPresent(wf -> m.put("workflowName", wf.getName()));
      }

      if (wo.getWorkflowVersionId() != null) {
         this.workflowVersionRepository.findById(wo.getWorkflowVersionId()).ifPresent(v -> m.put("workflowVersionNo", v.getVersionNo()));
      }

      m.put("flowStages", this.buildFlowStages(wo));
      m.put("nextActions", this.buildNextActions(wo));
      m.put("createdByName", this.displayName(wo.getCreatedBy()));
      m.put("closedAt", wo.getClosedAt());
      m.put("availableTransitions", wo.isSuspended() ? List.of() : this.availableTransitions(wo, user));
      m.put(
         "canReassign",
         "ACTIVE".equals(wo.getStatus())
            && !wo.isSuspended()
            && wo.getPendingApprovalId() == null
            && this.isAssigneeOrAdmin(wo, user.getId())
            && Optional.ofNullable(this.findStage(wo, wo.getCurrentStageCode())).map(s -> s.path("allowReassign").asBoolean(true)).orElse(true)
      );
      m.put("canSuspend", "ACTIVE".equals(wo.getStatus()) && !wo.isSuspended() && wo.getPendingApprovalId() == null && this.isAssigneeOrAdmin(wo, user.getId()));
      m.put("canResume", "ACTIVE".equals(wo.getStatus()) && wo.isSuspended() && this.isAssigneeOrAdmin(wo, user.getId()));
      m.put("canApprove", this.canApprove(wo, user.getId()));
      m.put("canCountersign", this.canCountersign(wo, user));
      m.put("canEditItems", "ACTIVE".equals(wo.getStatus()) && wo.getPendingApprovalId() == null && this.isAssigneeOrAdmin(wo, user.getId()));
      m.put("splitFromWorkOrderId", wo.getSplitFromWorkOrderId());
      if (wo.getSplitFromWorkOrderId() != null) {
         this.workOrderRepository.findById(wo.getSplitFromWorkOrderId()).ifPresent(p -> m.put("splitFromTicketNo", p.getTicketNo()));
      }

      if (wo.getPendingApprovalId() != null) {
         this.approvalRepository.findById(wo.getPendingApprovalId()).ifPresent(ax -> {
            Map<String, Object> ap = new LinkedHashMap<>();
            ap.put("id", ax.getId());
            ap.put("fromStage", ax.getFromStage());
            ap.put("toStage", ax.getToStage());
            ap.put("status", ax.getStatus());
            ap.put("approvalMode", ax.getApprovalMode());
            ap.put("remark", ax.getRemark());
            ap.put("approverUserIds", ax.getApproverUserIds());
            ap.put("approvedUserIds", ax.getApprovedUserIds());
            ap.put("approverNames", (ax.getApproverUserIds() == null ? List.<Long>of() : ax.getApproverUserIds()).stream().map(this::displayName).toList());
            List<Long> countersignIds = ax.getCountersignUserIds() == null ? List.of() : ax.getCountersignUserIds();
            ap.put("countersignUserIds", countersignIds);
            ap.put("countersignNames", countersignIds.stream().map(this::displayName).toList());
            if (m.get("itemChangePreview") instanceof Map<?, ?> previewMap) {
               ap.put("itemChange", previewMap);
               ap.put("changeSummary", previewMap.get("summary"));
            }

            m.put("pendingApproval", ap);
         });
      }

      List<Map<String, Object>> approvals = new ArrayList<>();

      for (WorkOrderApproval a : this.approvalRepository.findByWorkOrderIdOrderByCreatedAtDesc(wo.getId())) {
         Map<String, Object> row = new LinkedHashMap<>();
         row.put("id", a.getId());
         row.put("fromStage", a.getFromStage());
         row.put("toStage", a.getToStage());
         row.put("status", a.getStatus());
         row.put("remark", a.getRemark());
         row.put("decisionRemark", a.getDecisionRemark());
         row.put("createdAt", a.getCreatedAt());
         row.put("decidedAt", a.getDecidedAt());
         row.put("decidedByName", this.displayName(a.getDecidedBy()));
         approvals.add(row);
      }

      m.put("approvals", approvals);
      List<Map<String, Object>> itemRows = new ArrayList<>();
      List<WorkOrderItem> items = this.workOrderItemRepository.findByWorkOrderIdOrderByIdAsc(wo.getId());
      if (items.isEmpty()) {
         this.vulnerabilityRepository.findById(wo.getVulnerabilityId()).ifPresent(v -> itemRows.add(this.vulnItemRow(v, true)));
      } else {
         for (WorkOrderItem item : items) {
            this.vulnerabilityRepository.findById(item.getVulnerabilityId()).ifPresent(v -> itemRows.add(this.vulnItemRow(v, item)));
         }
      }

      m.put("items", itemRows);
      m.put("itemCount", itemRows.size());
      this.vulnerabilityRepository.findById(wo.getVulnerabilityId()).ifPresent(v -> {
         m.put("vulnTitle", v.getTitle());
         m.put("severityLevel", v.getSeverityLevel());
         m.put("appSubsystemId", v.getAppSubsystemId());
      });
      List<WorkOrderHandlerLog> logs = this.handlerLogRepository.findByWorkOrderIdOrderByCreatedAtAscIdAsc(wo.getId());
      List<Map<String, Object>> logRows = new ArrayList<>();
      LinkedHashMap<Long, Map<String, Object>> processHandlers = new LinkedHashMap<>();

      for (WorkOrderHandlerLog h : logs) {
         Map<String, Object> row = new LinkedHashMap<>();
         row.put("id", h.getId());
         row.put("eventType", h.getEventType());
         row.put("eventTypeLabel", handlerEventLabel(h.getEventType()));
         row.put("actorId", h.getActorId());
         row.put("actorName", this.displayName(h.getActorId()));
         row.put("fromAssigneeId", h.getFromAssigneeId());
         row.put("fromAssigneeName", this.displayName(h.getFromAssigneeId()));
         row.put("toAssigneeId", h.getToAssigneeId());
         row.put("toAssigneeName", this.displayName(h.getToAssigneeId()));
         row.put("fromStage", h.getFromStage());
         row.put("toStage", h.getToStage());
         row.put("remark", h.getRemark());
         row.put("createdAt", h.getCreatedAt());
         logRows.add(row);
         this.rememberHandler(processHandlers, h.getActorId());
         this.rememberHandler(processHandlers, h.getFromAssigneeId());
         this.rememberHandler(processHandlers, h.getToAssigneeId());
      }

      m.put("handlerLogs", logRows);
      m.put("processHandlers", new ArrayList<>(processHandlers.values()));
      m.put("currentHandlerId", wo.getAssigneeId());
      m.put("currentHandlerName", this.displayName(wo.getAssigneeId()));
      boolean allowAttach = wo.getWorkflowId() == null
         || this.workflowRepository.findById(wo.getWorkflowId()).map(wf -> Boolean.TRUE.equals(wf.getAllowTransitionAttachment())).orElse(true);
      m.put("allowTransitionAttachment", allowAttach);
      m.put(
         "canUploadAttachment", allowAttach && "ACTIVE".equals(wo.getStatus()) && wo.getPendingApprovalId() == null && this.isAssigneeOrAdmin(wo, user.getId())
      );
      List<Map<String, Object>> attachRows = new ArrayList<>();

      for (WorkOrderAttachment a : this.attachmentRepository.findByWorkOrderIdOrderByIdAsc(wo.getId())) {
         attachRows.add(this.toAttachmentView(wo, a));
      }

      m.put("attachments", attachRows);
      return m;
   }

   private Map<String, Object> toAttachmentView(WorkOrder wo, WorkOrderAttachment a) {
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("id", a.getId());
      row.put("fileName", a.getFileName());
      row.put("fileSize", a.getFileSize());
      row.put("contentType", a.getContentType());
      row.put("stageCode", a.getStageCode());
      JsonNode stage = a.getStageCode() == null ? null : this.findStage(wo, a.getStageCode());
      row.put("stageName", stage == null ? a.getStageCode() : text(stage, "name"));
      row.put("uploadedBy", a.getUploadedBy());
      row.put("uploadedByName", this.displayName(a.getUploadedBy()));
      row.put("uploadedAt", a.getUploadedAt());
      return row;
   }

   private List<Map<String, Object>> buildFlowStages(WorkOrder wo) {
      JsonNode snap = this.loadSnapshot(wo);
      List<Map<String, Object>> stages = new ArrayList<>();
      if (snap != null && snap.path("stages").isArray()) {
         List<JsonNode> nodes = new ArrayList<>();
         snap.path("stages").forEach(nodes::add);
         nodes.sort(Comparator.comparingInt(n -> n.path("sortOrder").asInt(0)));
         String current = this.effectiveStageCode(wo);

         for (JsonNode n : nodes) {
            String code = text(n, "code");
            if (code != null && !code.isBlank()) {
               String type = text(n, "type");
               if (!"ABNORMAL_TERMINAL".equals(type) || code.equals(current)) {
                  Map<String, Object> row = new LinkedHashMap<>();
                  row.put("code", code);
                  row.put("name", n.path("name").asText(code));
                  row.put("type", type);
                  stages.add(row);
               }
            }
         }

         int currentIdx = -1;

         for (int i = 0; i < stages.size(); i++) {
            if (current != null && current.equals(stages.get(i).get("code"))) {
               currentIdx = i;
               break;
            }
         }

         for (int ix = 0; ix < stages.size(); ix++) {
            stages.get(ix).put("reached", currentIdx >= 0 && ix <= currentIdx);
            stages.get(ix).put("current", ix == currentIdx);
         }

         return stages;
      } else {
         return stages;
      }
   }

   private List<Map<String, Object>> buildNextActions(WorkOrder wo) {
      List<Map<String, Object>> out = new ArrayList<>();
      if (!"ACTIVE".equals(wo.getStatus())) {
         return out;
      } else {
         String currentHandler = this.displayName(wo.getAssigneeId());
         if (wo.getPendingApprovalId() != null) {
            this.approvalRepository
               .findById(wo.getPendingApprovalId())
               .ifPresent(
                  a -> {
                     JsonNode toStagex = this.findStage(wo, a.getToStage());
                     Map<String, Object> row = new LinkedHashMap<>();
                     row.put("to", a.getToStage());
                     row.put("toName", toStagex == null ? a.getToStage() : text(toStagex, "name"));
                     row.put("type", a.getTransitionType());
                     row.put("approvalRequired", true);
                     row.put("pending", true);
                     row.put("trigger", "MANUAL");
                     row.put("triggerLabel", "待审批");
                     List<String> names = (a.getApproverUserIds() == null ? List.<Long>of() : a.getApproverUserIds())
                        .stream()
                        .map(this::displayName)
                        .filter(Objects::nonNull)
                        .toList();
                     row.put("handlerNames", names);
                     row.put("allowedRoleNames", List.of());
                     String whox = names.isEmpty() ? "待审批人处理" : "待 " + String.join("、", names) + " 审批";
                     Map<String, Object> preview = this.itemOutcomePreview(wo);
                     String change = textValue(preview.get("summary"));
                     row.put("handlerText", change != null && !change.isBlank() ? whox + " · " + change : whox);
                     row.put("itemChange", preview);
                     out.add(row);
                  }
               );
            return out;
         } else {
            JsonNode snap = this.loadSnapshot(wo);
            if (snap != null && snap.path("transitions").isArray()) {
               Map<String, String> roleNames = this.roleRepository.findAll().stream().collect(Collectors.toMap(Role::getCode, Role::getName, (a, b) -> a));

               for (JsonNode t : snap.path("transitions")) {
                  if (wo.getCurrentStageCode().equals(text(t, "from"))) {
                     String to = text(t, "to");
                     JsonNode toStage = this.findStage(wo, to);
                     boolean appr = t.path("approvalRequired").asBoolean(false);
                     String trigger = text(t, "trigger");
                     List<String> allowedRoleNames = new ArrayList<>();
                     JsonNode allowed = t.path("allowedRoleCodes");
                     if (allowed.isArray()) {
                        for (JsonNode r : allowed) {
                           String code = r.asText(null);
                           if (code != null && !code.isBlank()) {
                              allowedRoleNames.add(roleNames.getOrDefault(code, code));
                           }
                        }
                     }

                     Map<String, Object> row = new LinkedHashMap<>();
                     row.put("to", to);
                     row.put("toName", toStage == null ? to : text(toStage, "name"));
                     row.put("type", text(t, "type"));
                     row.put("approvalRequired", appr);
                     row.put("pending", false);
                     row.put("trigger", trigger);
                     row.put("triggerLabel", triggerLabel(trigger));
                     row.put("attachmentRequired", text(t, "attachmentRequired"));
                     row.put("allowedRoleNames", allowedRoleNames);
                     if (appr) {
                        List<String> names = this.resolveApprovers(t).stream().map(this::displayName).filter(Objects::nonNull).toList();
                        row.put("handlerNames", names);
                        row.put("handlerText", names.isEmpty() ? "需审批（未配置审批人）" : "需审批：" + String.join("、", names));
                     } else {
                        String who = currentHandler != null ? currentHandler : "未指定";
                        row.put("handlerNames", currentHandler == null ? List.of() : List.of(currentHandler));
                        if (!allowedRoleNames.isEmpty()) {
                           row.put("handlerText", "办理人 " + who + "（可由 " + String.join("、", allowedRoleNames) + " 推进）");
                        } else {
                           row.put("handlerText", "办理人 " + who);
                        }
                     }

                     out.add(row);
                  }
               }

               return out;
            } else {
               return out;
            }
         }
      }
   }

   private static String triggerLabel(String trigger) {
      if (trigger != null && !trigger.isBlank()) {
         String var1 = trigger.toUpperCase(Locale.ROOT);

         return switch (var1) {
            case "MANUAL" -> "手动";
            case "RESCAN_PASS" -> "复测通过";
            case "RESCAN_FAIL" -> "复测未通过";
            default -> trigger;
         };
      } else {
         return "手动";
      }
   }

   private void assertAttachmentReady(WorkOrder wo, JsonNode transition) {
      if ("REQUIRED".equalsIgnoreCase(text(transition, "attachmentRequired"))) {
         if (wo.getWorkflowId() != null) {
            boolean allowed = this.workflowRepository
               .findById(wo.getWorkflowId())
               .map(wf -> Boolean.TRUE.equals(wf.getAllowTransitionAttachment()))
               .orElse(true);
            if (!allowed) {
               return;
            }
         }

         long n = this.attachmentRepository.countByWorkOrderIdAndStageCode(wo.getId(), wo.getCurrentStageCode());
         if (n <= 0L) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "该流转须上传附件");
         }
      }
   }

   @Transactional
   public Map<String, Object> uploadAttachment(Long id, MultipartFile file, SysUser user) {
      WorkOrder wo = this.requireVisible(id, user);
      this.assertActive(wo);
      if (wo.getPendingApprovalId() != null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "存在待审批流转，暂不可上传附件");
      } else if (!this.isAssigneeOrAdmin(wo, user.getId())) {
         throw new ResponseStatusException(HttpStatus.FORBIDDEN, "仅当前处理人或管理员可上传附件");
      } else {
         if (wo.getWorkflowId() != null) {
            boolean allowed = this.workflowRepository
               .findById(wo.getWorkflowId())
               .map(wf -> Boolean.TRUE.equals(wf.getAllowTransitionAttachment()))
               .orElse(true);
            if (!allowed) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "该流程不允许流转附件");
            }
         }

         if (file != null && !file.isEmpty()) {
            if (file.getSize() > 20971520L) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "单个附件不超过 20MB");
            } else {
               String original = file.getOriginalFilename() == null ? "file" : Path.of(file.getOriginalFilename()).getFileName().toString();
               String ext = "";
               int dot = original.lastIndexOf(46);
               if (dot >= 0 && dot < original.length() - 1) {
                  ext = original.substring(dot + 1).toLowerCase(Locale.ROOT);
               }

               if (!ext.isBlank() && ATTACH_EXT.contains(ext)) {
                  String stored = UUID.randomUUID().toString().replace("-", "") + "." + ext;
                  Path dir = this.attachDir(wo.getId());

                  try {
                     Files.createDirectories(dir);
                     Path target = dir.resolve(stored).normalize();
                     if (!target.startsWith(dir)) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "附件路径非法");
                     }

                     try (InputStream in = file.getInputStream()) {
                        Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
                     }
                  } catch (IOException var16) {
                     throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "保存附件失败");
                  }

                  OffsetDateTime now = OffsetDateTime.now();
                  WorkOrderAttachment a = new WorkOrderAttachment();
                  a.setWorkOrderId(wo.getId());
                  a.setStageCode(wo.getCurrentStageCode());
                  a.setFileName(original);
                  a.setFileSize(file.getSize());
                  a.setContentType(file.getContentType());
                  a.setStorageKey(stored);
                  a.setUploadedBy(user.getId());
                  a.setUploadedAt(now);
                  this.attachmentRepository.save(a);
                  this.recordHandler(
                     wo.getId(),
                     "ATTACH",
                     user,
                     wo.getAssigneeId(),
                     wo.getAssigneeId(),
                     wo.getCurrentStageCode(),
                     wo.getCurrentStageCode(),
                     "上传 " + original,
                     now
                  );
                  return this.toAttachmentView(wo, a);
               } else {
                  throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不支持的附件类型");
               }
            }
         } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择文件");
         }
      }
   }

   @Transactional(
      readOnly = true
   )
   public byte[] readAttachment(Long id, Long attachmentId, SysUser user) {
      WorkOrder wo = this.requireVisible(id, user);
      WorkOrderAttachment a = (WorkOrderAttachment)this.attachmentRepository
         .findById(attachmentId)
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "附件不存在"));
      if (!wo.getId().equals(a.getWorkOrderId())) {
         throw new ResponseStatusException(HttpStatus.NOT_FOUND, "附件不存在");
      } else {
         Path file = this.attachDir(wo.getId()).resolve(a.getStorageKey()).normalize();
         Path dir = this.attachDir(wo.getId());
         if (file.startsWith(dir) && Files.isRegularFile(file)) {
            try {
               return Files.readAllBytes(file);
            } catch (IOException var9) {
               throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "读取附件失败");
            }
         } else {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "附件文件缺失");
         }
      }
   }

   public String attachmentDownloadName(Long attachmentId) {
      return this.attachmentRepository.findById(attachmentId).map(WorkOrderAttachment::getFileName).orElse("attachment");
   }

   public String attachmentContentType(Long attachmentId) {
      return this.attachmentRepository
         .findById(attachmentId)
         .map(WorkOrderAttachment::getContentType)
         .filter(s -> s != null && !s.isBlank())
         .orElse("application/octet-stream");
   }

   @Transactional
   public void deleteAttachment(Long id, Long attachmentId, SysUser user) {
      WorkOrder wo = this.requireVisible(id, user);
      this.assertActive(wo);
      if (wo.getPendingApprovalId() != null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "存在待审批流转，暂不可删除附件");
      } else {
         WorkOrderAttachment a = (WorkOrderAttachment)this.attachmentRepository
            .findById(attachmentId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "附件不存在"));
         if (!wo.getId().equals(a.getWorkOrderId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "附件不存在");
         } else if (!this.isAssigneeOrAdmin(wo, user.getId()) && !Objects.equals(a.getUploadedBy(), user.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无权删除该附件");
         } else {
            Path file = this.attachDir(wo.getId()).resolve(a.getStorageKey()).normalize();
            Path dir = this.attachDir(wo.getId());
            if (file.startsWith(dir)) {
               try {
                  Files.deleteIfExists(file);
               } catch (IOException var9) {
               }
            }

            this.attachmentRepository.delete(a);
            this.recordHandler(
               wo.getId(),
               "ATTACH_DELETE",
               user,
               wo.getAssigneeId(),
               wo.getAssigneeId(),
               wo.getCurrentStageCode(),
               wo.getCurrentStageCode(),
               "删除 " + a.getFileName(),
               OffsetDateTime.now()
            );
         }
      }
   }

   private Path attachDir(Long workOrderId) {
      return Path.of(this.storageDir).toAbsolutePath().normalize().resolve("work-order-attachments").resolve(String.valueOf(workOrderId));
   }

   private void rememberHandler(LinkedHashMap<Long, Map<String, Object>> map, Long userId) {
      if (userId != null && !map.containsKey(userId)) {
         Map<String, Object> row = new LinkedHashMap<>();
         row.put("userId", userId);
         row.put("displayName", this.displayName(userId));
         map.put(userId, row);
      }
   }

   private static String handlerEventLabel(String type) {
      if (type == null) {
         return "-";
      } else {
         return switch (type) {
            case "CREATE" -> "创建";
            case "ASSIGN" -> "指定处理人";
            case "REASSIGN" -> "转派";
            case "TRANSITION" -> "流转";
            case "ATTACH" -> "上传附件";
            case "ATTACH_DELETE" -> "删除附件";
            case "APPROVAL_PASS" -> "审批通过";
            case "APPROVAL_REJECT" -> "审批驳回";
            case "COUNTERSIGN" -> "加签";
            case "SUSPEND" -> "挂起";
            case "RESUME" -> "恢复";
            case "SPLIT_OUT" -> "拆出后续工单";
            case "SPLIT_IN" -> "由原单拆入";
            case "ITEM_CLOSE" -> "子项关闭";
            case "AUTO_ASSIGN" -> "自动指定处理人";
            default -> type;
         };
      }
   }

   private int countItems(WorkOrder wo) {
      List<WorkOrderItem> items = this.workOrderItemRepository.findByWorkOrderIdOrderByIdAsc(wo.getId());
      return items.isEmpty() ? 1 : items.size();
   }

   private Map<String, Object> itemOutcomePreview(WorkOrder wo) {
      return this.itemOutcomePreviewFrom(this.workOrderItemRepository.findByWorkOrderIdOrderByIdAsc(wo.getId()));
   }

   private Map<String, Object> itemOutcomePreviewFrom(List<WorkOrderItem> items) {
      List<WorkOrderItem> active = items == null ? List.of() : items.stream().filter(WorkOrderItem::isActive).toList();
      int follow = 0;
      int defer = 0;
      int closeNow = 0;
      if (!active.isEmpty() || items != null && !items.isEmpty()) {
         for (WorkOrderItem it : active) {
            String o = lenientOutcome(it.getOutcome());
            if ("DEFER".equals(o)) {
               defer++;
            } else if ("FOLLOW".equals(o)) {
               follow++;
            } else {
               closeNow++;
            }
         }
      } else {
         follow = 1;
      }

      int current = follow + defer + closeNow;
      Map<String, Object> p = new LinkedHashMap<>();
      p.put("currentCount", current);
      p.put("follow", follow);
      p.put("defer", defer);
      p.put("closeNow", closeNow);
      p.put("afterCount", follow);
      p.put("willSplit", defer > 0);
      p.put("countChanged", defer > 0 || closeNow > 0);
      p.put("summary", itemChangeSummary(current, follow, defer, closeNow));
      return p;
   }

   private static String itemChangeSummary(int current, int follow, int defer, int closeNow) {
      if (defer == 0 && closeNow == 0) {
         return "通过后本单 " + current + " 条全部进入下一阶段，漏洞数不变。";
      } else {
         StringBuilder sb = new StringBuilder();
         sb.append("当前 ").append(current).append(" 条。通过后：本单保留 ").append(follow).append(" 条进入下一阶段");
         if (closeNow > 0) {
            sb.append("；").append(closeNow).append(" 条本单关闭");
         }

         if (defer > 0) {
            sb.append("；").append(defer).append(" 条未完成将拆成新工单继续修复");
         }

         sb.append("。");
         return sb.toString();
      }
   }

   private static String textValue(Object v) {
      return v == null ? null : String.valueOf(v);
   }

   private Map<String, Object> vulnItemRow(Vulnerability v, boolean active) {
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("vulnerabilityId", v.getId());
      row.put("title", v.getTitle());
      row.put("severityLevel", v.getSeverityLevel());
      row.put("dispositionStatus", v.getDispositionStatus());
      row.put("vendorVulnId", v.getVendorVulnId());
      row.put("active", active);
      row.put("slaDueAt", v.getSlaDueAt());
      row.put("slaDueOriginal", v.getSlaDueOriginal());
      row.put("slaOnHold", v.isSlaOnHold());
      return row;
   }

   private Map<String, Object> vulnItemRow(Vulnerability v, WorkOrderItem item) {
      Map<String, Object> row = this.vulnItemRow(v, item.isActive());
      row.put("id", item.getId());
      row.put("outcome", lenientOutcome(item.getOutcome()));
      row.put("splitToWorkOrderId", item.getSplitToWorkOrderId());
      if (item.getSplitToWorkOrderId() != null) {
         this.workOrderRepository.findById(item.getSplitToWorkOrderId()).ifPresent(w -> row.put("splitToTicketNo", w.getTicketNo()));
      }

      return row;
   }

   private boolean canApprove(WorkOrder wo, Long userId) {
      return wo.getPendingApprovalId() == null
         ? false
         : this.approvalRepository.findById(wo.getPendingApprovalId()).filter(a -> "PENDING".equals(a.getStatus())).map(a -> {
            List<Long> ids = a.getApproverUserIds() == null ? List.of() : a.getApproverUserIds();
            return ids.contains(userId) || this.isPlatformAdmin(userId);
         }).orElse(false);
   }

   private String todoType(WorkOrder wo, SysUser user) {
      if (wo.getPendingApprovalId() != null && this.canApprove(wo, user.getId())) {
         return "APPROVAL";
      } else if (Objects.equals(wo.getAssigneeId(), user.getId()) && "ACTIVE".equals(wo.getStatus())) {
         return "ASSIGNEE";
      } else if (this.wasApprover(wo.getId(), user.getId())) {
         return "APPROVED";
      } else if (Objects.equals(wo.getAssigneeId(), user.getId())) {
         return "ASSIGNEE";
      } else {
         return Objects.equals(wo.getCreatedBy(), user.getId()) ? "CREATED" : "OTHER";
      }
   }

   private boolean wasApprover(Long workOrderId, Long userId) {
      for (WorkOrderApproval a : this.approvalRepository.findByWorkOrderIdOrderByCreatedAtDesc(workOrderId)) {
         if (Objects.equals(a.getDecidedBy(), userId)) {
            return true;
         }

         if (a.getApproverUserIds() != null && a.getApproverUserIds().contains(userId)) {
            return true;
         }

         if (a.getApprovedUserIds() != null && a.getApprovedUserIds().contains(userId)) {
            return true;
         }
      }

      return false;
   }

   private String displayName(Long userId) {
      return userId == null ? null : this.sysUserRepository.findById(userId).map(UserLabels::format).orElse("#" + userId);
   }

   private void notifyWorkOrder(String eventCode, Long recipientId, SysUser actor, WorkOrder wo, Map<String, String> extra) {
      if (recipientId != null) {
         this.inAppNotificationService.notifyEvent(eventCode, recipientId, actor == null ? null : actor.getId(), wo.getId(), this.notifyVars(wo, actor, extra));
      }
   }

   private void notifyApprovalPending(WorkOrder wo, WorkOrderApproval approval, SysUser actor, String remark) {
      List<Long> approvers = approval.getApproverUserIds() == null ? List.of() : approval.getApproverUserIds();
      Map<String, String> extra = new LinkedHashMap<>();
      extra.put("fromStageName", this.stageDisplay(wo, approval.getFromStage()));
      extra.put("toStageName", this.stageDisplay(wo, approval.getToStage()));
      extra.put("submitterName", Optional.ofNullable(UserLabels.format(actor)).orElse(""));
      extra.put("remark", remark == null ? "" : remark);
      extra.put("remarkLine", remarkLine(remark));
      this.inAppNotificationService
         .notifyEvent("APPROVAL_PENDING", approvers, actor == null ? null : actor.getId(), wo.getId(), this.notifyVars(wo, actor, extra));
   }

   private void notifyApprovalPendingTo(WorkOrder wo, WorkOrderApproval approval, SysUser actor, String remark, List<Long> recipients) {
      if (recipients != null && !recipients.isEmpty()) {
         Map<String, String> extra = new LinkedHashMap<>();
         extra.put("fromStageName", this.stageDisplay(wo, approval.getFromStage()));
         extra.put("toStageName", this.stageDisplay(wo, approval.getToStage()));
         extra.put("submitterName", Optional.ofNullable(UserLabels.format(actor)).orElse(""));
         extra.put("remark", remark == null ? "" : remark);
         extra.put("remarkLine", remarkLine(remark));
         this.inAppNotificationService
            .notifyEvent("APPROVAL_PENDING", recipients, actor == null ? null : actor.getId(), wo.getId(), this.notifyVars(wo, actor, extra));
      }
   }

   private void notifyApprovalResult(WorkOrder wo, WorkOrderApproval approval, SysUser actor, boolean passed, String remark) {
      Map<String, String> extra = new LinkedHashMap<>();
      extra.put("fromStageName", this.stageDisplay(wo, approval.getFromStage()));
      extra.put("toStageName", this.stageDisplay(wo, approval.getToStage()));
      extra.put("submitterName", nullToEmpty(this.displayName(approval.getCreatedBy())));
      extra.put("remark", remark == null ? "" : remark);
      extra.put("remarkLine", remarkLine(remark));
      this.inAppNotificationService
         .notifyEvent(
            passed ? "APPROVAL_PASSED" : "APPROVAL_REJECTED",
            approval.getCreatedBy(),
            actor == null ? null : actor.getId(),
            wo.getId(),
            this.notifyVars(wo, actor, extra)
         );
   }

   private Map<String, String> notifyVars(WorkOrder wo, SysUser actor, Map<String, String> extra) {
      Map<String, String> vars = new LinkedHashMap<>();
      vars.put("ticketNo", nullToEmpty(wo.getTicketNo()));
      vars.put("title", nullToEmpty(wo.getTitle()));
      vars.put("stageName", this.stageDisplay(wo, wo.getCurrentStageCode()));
      vars.put("itemCount", String.valueOf(this.workOrderItemRepository.findByWorkOrderIdAndActiveTrueOrderByIdAsc(wo.getId()).size()));
      vars.put("actorName", actor == null ? "" : nullToEmpty(UserLabels.format(actor)));
      vars.put("workOrderId", wo.getId() == null ? "" : String.valueOf(wo.getId()));
      if (extra != null) {
         extra.forEach((k, v) -> vars.put(k, v == null ? "" : v));
      }

      vars.putIfAbsent("remark", "");
      vars.putIfAbsent("remarkLine", remarkLine(vars.get("remark")));
      vars.putIfAbsent("newAssigneeName", "");
      vars.putIfAbsent("submitterName", vars.get("actorName"));
      vars.putIfAbsent("fromStageName", vars.get("stageName"));
      vars.putIfAbsent("toStageName", vars.get("stageName"));
      return vars;
   }

   private String stageDisplay(WorkOrder wo, String code) {
      if (code != null && !code.isBlank()) {
         JsonNode stage = this.findStage(wo, code);
         String name = stage == null ? null : text(stage, "name");
         return name != null && !name.isBlank() ? name : code;
      } else {
         return "";
      }
   }

   private static String remarkLine(String remark) {
      return remark != null && !remark.isBlank() ? "备注：" + remark.trim() + "。" : "";
   }

   private static String nullToEmpty(String v) {
      return v == null ? "" : v;
   }

   public WorkOrderService.StageRef initialStage(Long workflowVersionId) {
      WorkOrderService.StageRef found = this.readStage(workflowVersionId, "INITIAL");
      return found != null ? found : new WorkOrderService.StageRef("PENDING", "待确认", "INITIAL");
   }

   public WorkOrderService.StageRef progressStage(Long workflowVersionId) {
      WorkOrderService.StageRef found = this.readStage(workflowVersionId, "IN_PROGRESS");
      return found != null ? found : new WorkOrderService.StageRef("FIXING", "修复中", "IN_PROGRESS");
   }

   private WorkOrderService.StageRef readStage(Long workflowVersionId, String stageType) {
      if (workflowVersionId == null) {
         return null;
      } else {
         WorkflowVersion ver = (WorkflowVersion)this.workflowVersionRepository.findById(workflowVersionId).orElse(null);
         if (ver != null && ver.getSnapshotJson() != null && !ver.getSnapshotJson().isBlank()) {
            try {
               JsonNode stages = this.objectMapper.readTree(ver.getSnapshotJson()).path("stages");
               if (!stages.isArray()) {
                  return null;
               } else {
                  for (JsonNode stage : stages) {
                     if (stageType.equalsIgnoreCase(stage.path("type").asText(""))) {
                        String code = stage.path("code").asText(null);
                        if (code != null && !code.isBlank()) {
                           String name = stage.path("name").asText(code);
                           return new WorkOrderService.StageRef(code, name, stageType);
                        }
                     }
                  }

                  return null;
               }
            } catch (Exception var9) {
               return null;
            }
         } else {
            return null;
         }
      }
   }

   public static String dispositionFor(String stageCode, String stageType) {
      return dispositionFromStage(stageCode, stageType);
   }

   private static String dispositionFromStage(String stageCode, String stageType) {
      return switch (stageCode) {
         case "PENDING" -> "PENDING";
         case "FIXING" -> "IN_PROGRESS";
         case "VERIFIED" -> "FIXED";
         case "CLOSED", "FALSE_POSITIVE" -> "CLOSED";
         default -> "INITIAL".equals(stageType)
            ? "PENDING"
            : (!"TERMINAL".equals(stageType) && !"ABNORMAL_TERMINAL".equals(stageType) ? "IN_PROGRESS" : "CLOSED");
      };
   }

   private static String nextTicketNo(OffsetDateTime now) {
      String day = LocalDate.ofInstant(now.toInstant(), ZONE).format(DateTimeFormatter.BASIC_ISO_DATE);
      int n = ThreadLocalRandom.current().nextInt(100000, 999999);
      return "WO-" + day + "-" + n;
   }

   private static String text(JsonNode n, String field) {
      if (n == null) {
         return null;
      } else {
         JsonNode v = n.get(field);
         return v != null && !v.isNull() ? v.asText() : null;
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
   public WorkOrderService(
      final WorkOrderRepository workOrderRepository,
      final WorkOrderItemRepository workOrderItemRepository,
      final WorkOrderApprovalRepository approvalRepository,
      final VulnerabilityRepository vulnerabilityRepository,
      final WorkflowRepository workflowRepository,
      final WorkflowVersionRepository workflowVersionRepository,
      final AppSubsystemRepository appSubsystemRepository,
      final AppSystemRepository appSystemRepository,
      final SysUserRepository sysUserRepository,
      final UserRoleRepository userRoleRepository,
      final RoleRepository roleRepository,
      final DataScopeService dataScopeService,
      final VulnManagementService vulnManagementService,
      final ObjectMapper objectMapper,
      final WorkOrderHandlerLogRepository handlerLogRepository,
      final WorkOrderAttachmentRepository attachmentRepository,
      final WorkOrderChecklistService workOrderChecklistService,
      final InAppNotificationService inAppNotificationService
   ) {
      this.workOrderRepository = workOrderRepository;
      this.workOrderItemRepository = workOrderItemRepository;
      this.approvalRepository = approvalRepository;
      this.vulnerabilityRepository = vulnerabilityRepository;
      this.workflowRepository = workflowRepository;
      this.workflowVersionRepository = workflowVersionRepository;
      this.appSubsystemRepository = appSubsystemRepository;
      this.appSystemRepository = appSystemRepository;
      this.sysUserRepository = sysUserRepository;
      this.userRoleRepository = userRoleRepository;
      this.roleRepository = roleRepository;
      this.dataScopeService = dataScopeService;
      this.vulnManagementService = vulnManagementService;
      this.objectMapper = objectMapper;
      this.handlerLogRepository = handlerLogRepository;
      this.attachmentRepository = attachmentRepository;
      this.workOrderChecklistService = workOrderChecklistService;
      this.inAppNotificationService = inAppNotificationService;
   }

   private record StageHandlerPolicy(boolean unrestricted, Set<String> roleCodes) {
      List<String> preferredRoleCodes() {
         List<String> pref = this.roleCodes.stream().filter(c -> !"PLATFORM_ADMIN".equals(c)).toList();
         return pref.isEmpty() ? List.copyOf(this.roleCodes) : pref;
      }
   }

   public record StageRef(String code, String name, String type) {
   }
}
