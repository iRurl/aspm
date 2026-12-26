package com.vuln.platform.service;

import com.vuln.platform.domain.AppSubsystem;
import com.vuln.platform.domain.AppSystem;
import com.vuln.platform.domain.SysUser;
import com.vuln.platform.domain.VulnCampaign;
import com.vuln.platform.domain.VulnCampaignItem;
import com.vuln.platform.domain.VulnCampaignKey;
import com.vuln.platform.domain.Vulnerability;
import com.vuln.platform.domain.WorkOrder;
import com.vuln.platform.repository.AppSubsystemRepository;
import com.vuln.platform.repository.AppSystemRepository;
import com.vuln.platform.repository.RegulatoryVulnHitRepository;
import com.vuln.platform.repository.SysUserRepository;
import com.vuln.platform.repository.VulnCampaignItemRepository;
import com.vuln.platform.repository.VulnCampaignKeyRepository;
import com.vuln.platform.repository.VulnCampaignRepository;
import com.vuln.platform.repository.VulnerabilityRepository;
import com.vuln.platform.repository.WorkOrderRepository;
import com.vuln.platform.util.UserLabels;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.Generated;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class VulnCampaignService {
   public static final int MAX_MEMBERS = 500;
   private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
   private static final Set<String> GROUP_TYPES = Set.of("CVE", "CNVD", "CNNVD", "REG", "COMPONENT");
   private final VulnCampaignRepository campaignRepository;
   private final VulnCampaignItemRepository itemRepository;
   private final VulnCampaignKeyRepository keyRepository;
   private final VulnerabilityRepository vulnerabilityRepository;
   private final WorkOrderRepository workOrderRepository;
   private final WorkOrderService workOrderService;
   private final WorkflowService workflowService;
   private final DataScopeService dataScopeService;
   private final AppSystemRepository appSystemRepository;
   private final AppSubsystemRepository appSubsystemRepository;
   private final SysUserRepository sysUserRepository;
   private final RegulatoryVulnHitRepository regulatoryVulnHitRepository;
   private final MenuPermissionService menuPermissionService;

   public Map<String, Object> preview(Map<String, Object> body, SysUser user) {
      VulnCampaignService.Match match = this.match(body, user);
      Map<String, Object> out = new LinkedHashMap<>();
      out.put("total", match.vulns.size());
      out.put("willCreateWorkOrder", match.needOrder);
      out.put("alreadyHasWorkOrder", match.hasOrder);
      out.put("skippedInOtherCampaign", match.skippedInCampaign);
      out.put("keyCount", match.keys.size());
      out.put("regWithoutHits", match.regWithoutHits);
      List<String> samples = new ArrayList<>();

      for (Vulnerability v : match.vulns) {
         if (samples.size() >= 20) {
            break;
         }

         samples.add(v.getTitle() == null ? "#" + v.getId() : v.getTitle());
      }

      out.put("samples", samples);
      return out;
   }

   @Transactional
   public Map<String, Object> create(Map<String, Object> body, SysUser user) {
      VulnCampaignService.Match match = this.match(body, user);
      if (match.vulns.isEmpty()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "没有可纳入的漏洞");
      } else {
         LocalDate deadline = requiredDate(body.get("deadline"));
         OffsetDateTime now = OffsetDateTime.now();
         VulnCampaign campaign = new VulnCampaign();
         campaign.setName(this.campaignName(body, match));
         campaign.setGroupType(match.groupType);
         campaign.setGroupKey(match.groupKey);
         campaign.setComponentName(match.componentName);
         campaign.setFixedVersion(match.fixedVersion);
         campaign.setDeadline(deadline);
         campaign.setDescription(blankToNull(str(body.get("description"))));
         campaign.setIncludeWhitelisted(match.includeWhitelisted);
         campaign.setStatus("OPEN");
         campaign.setCreatedBy(user == null ? null : user.getId());
         campaign.setCreatedAt(now);
         campaign.setUpdatedAt(now);
         campaign = (VulnCampaign)this.campaignRepository.save(campaign);

         for (VulnCampaignService.Key key : match.keys) {
            VulnCampaignKey row = new VulnCampaignKey();
            row.setCampaignId(campaign.getId());
            row.setGroupType(key.type);
            row.setGroupKey(key.storedKey());
            row.setComponentName(key.componentName);
            row.setFixedVersion(key.fixedVersion);
            this.keyRepository.save(row);
         }

         int createdOrders = this.placeMembers(campaign, match.vulns, user);
         this.consolidate(campaign.getId(), user);
         Map<String, Object> out = this.toSummary(campaign, match.vulns);
         out.put("createdWorkOrders", createdOrders);
         return out;
      }
   }

   @Transactional(
      readOnly = true
   )
   public Page<Map<String, Object>> list(int page, int size, SysUser user) {
      Page<VulnCampaign> pg = this.campaignRepository
         .findAllByOrderByCreatedAtDesc(PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by(Direction.DESC, new String[]{"createdAt"})));
      DataScopeService.EffectiveScope scope = this.dataScopeService.resolveForUser(user.getId());
      List<Map<String, Object>> rows = new ArrayList<>();

      for (VulnCampaign campaign : pg.getContent()) {
         List<Vulnerability> members = this.visibleMembers(campaign.getId(), scope);
         if (!members.isEmpty() || isCreator(campaign, user) || seesAll(scope)) {
            rows.add(this.toSummary(campaign, members));
         }
      }

      return new PageImpl(rows, pg.getPageable(), pg.getTotalElements());
   }

   @Transactional(
      readOnly = true
   )
   public Map<String, Object> summary(SysUser user) {
      DataScopeService.EffectiveScope scope = this.dataScopeService.resolveForUser(user.getId());
      int campaigns = 0;
      int open = 0;
      int closed = 0;
      int vulnTotal = 0;
      int vulnClosed = 0;

      for (VulnCampaign campaign : this.campaignRepository.findAll()) {
         List<Vulnerability> members = this.visibleMembers(campaign.getId(), scope);
         if (!members.isEmpty() || isCreator(campaign, user) || seesAll(scope)) {
            campaigns++;
            if ("OPEN".equals(campaign.getStatus())) {
               open++;
            } else {
               closed++;
            }

            vulnTotal += members.size();

            for (Vulnerability vuln : members) {
               if (VulnDuplicateGuard.isClosedLike(vuln)) {
                  vulnClosed++;
               }
            }
         }
      }

      int percent = vulnTotal == 0 ? 0 : vulnClosed * 100 / vulnTotal;
      Map<String, Object> out = new LinkedHashMap<>();
      out.put("campaigns", campaigns);
      out.put("open", open);
      out.put("closed", closed);
      out.put("vulnTotal", vulnTotal);
      out.put("vulnClosed", vulnClosed);
      out.put("progressPercent", percent);
      return out;
   }

   @Transactional(
      readOnly = true
   )
   public Map<String, Object> detail(Long id, SysUser user) {
      VulnCampaign campaign = this.require(id);
      DataScopeService.EffectiveScope scope = this.dataScopeService.resolveForUser(user.getId());
      List<VulnCampaignItem> items = this.itemRepository.findByCampaignIdOrderByIdAsc(id);
      List<Long> vulnIds = items.stream().map(VulnCampaignItem::getVulnerabilityId).toList();
      Map<Long, Vulnerability> vulns = new HashMap<>();
      if (!vulnIds.isEmpty()) {
         this.vulnerabilityRepository.findAllById(vulnIds).forEach(vx -> vulns.put(vx.getId(), vx));
      }

      List<Vulnerability> visible = new ArrayList<>();

      for (VulnCampaignItem item : items) {
         Vulnerability v = vulns.get(item.getVulnerabilityId());
         if (v != null && v.getDeletedAt() == null && this.dataScopeService.isVisible(v, scope)) {
            visible.add(v);
         }
      }

      if (visible.isEmpty() && !isCreator(campaign, user) && !seesAll(scope)) {
         throw new ResponseStatusException(HttpStatus.NOT_FOUND, "战役不存在");
      } else {
         Map<Long, String> systemNames = names(
            this.appSystemRepository.findAllById(ids(visible, Vulnerability::getAppSystemId)), AppSystem::getId, AppSystem::getName
         );
         Map<Long, String> subsystemNames = names(
            this.appSubsystemRepository.findAllById(ids(visible, Vulnerability::getAppSubsystemId)), AppSubsystem::getId, AppSubsystem::getName
         );
         Set<Long> assigneeIds = new HashSet<>();
         Map<Long, WorkOrder> orders = new HashMap<>();

         for (VulnCampaignItem itemx : items) {
            WorkOrder active = this.workOrderRepository.findActiveByItemVulnerabilityId(itemx.getVulnerabilityId()).orElse(null);
            WorkOrder order = active != null
               ? active
               : (itemx.getWorkOrderId() == null ? null : (WorkOrder)this.workOrderRepository.findById(itemx.getWorkOrderId()).orElse(null));
            if (order != null) {
               orders.put(itemx.getVulnerabilityId(), order);
               if (order.getAssigneeId() != null) {
                  assigneeIds.add(order.getAssigneeId());
               }
            }
         }

         Map<Long, String> userNames = new HashMap<>();
         this.sysUserRepository.findAllById(assigneeIds).forEach(u -> userNames.put(u.getId(), UserLabels.format(u)));
         LocalDate today = LocalDate.now(ZONE);
         List<Map<String, Object>> rows = new ArrayList<>();

         for (VulnCampaignItem itemxx : items) {
            Vulnerability v = vulns.get(itemxx.getVulnerabilityId());
            if (v != null && v.getDeletedAt() == null && this.dataScopeService.isVisible(v, scope)) {
               boolean closed = VulnDuplicateGuard.isClosedLike(v);
               boolean overdue = !closed && today.isAfter(campaign.getDeadline());
               WorkOrder order = orders.get(v.getId());
               Map<String, Object> row = new LinkedHashMap<>();
               row.put("vulnerabilityId", v.getId());
               row.put("title", v.getTitle());
               row.put("dispositionStatus", v.getDispositionStatus());
               row.put("appSystemName", systemNames.get(v.getAppSystemId()));
               row.put("subsystemName", subsystemNames.get(v.getAppSubsystemId()));
               row.put("workOrderId", order == null ? null : order.getId());
               row.put("ticketNo", order == null ? null : order.getTicketNo());
               row.put("assigneeName", order == null ? null : userNames.get(order.getAssigneeId()));
               row.put("closed", closed);
               row.put("overdue", overdue);
               rows.add(row);
            }
         }

         Map<String, Object> out = this.toSummary(campaign, visible);
         out.put("items", rows);
         return out;
      }
   }

   @Transactional
   public Map<String, Object> close(Long id, SysUser user) {
      VulnCampaign campaign = this.require(id);
      if (!"OPEN".equals(campaign.getStatus())) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "战役已结束");
      } else {
         DataScopeService.EffectiveScope scope = this.dataScopeService.resolveForUser(user.getId());
         if (!isCreator(campaign, user) && !seesAll(scope)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "只有创建人或管理员可以结束战役");
         } else {
            OffsetDateTime now = OffsetDateTime.now();
            campaign.setStatus("CLOSED");
            campaign.setClosedAt(now);
            campaign.setUpdatedAt(now);
            this.campaignRepository.save(campaign);
            return this.toSummary(campaign, this.visibleMembers(id, scope));
         }
      }
   }

   @Transactional
   public Map<String, Object> addItems(Long id, List<Long> vulnerabilityIds, SysUser user) {
      this.requireAdmin(user);
      VulnCampaign campaign = this.requireOpen(id);
      if (vulnerabilityIds != null && !vulnerabilityIds.isEmpty()) {
         DataScopeService.EffectiveScope scope = this.dataScopeService.resolveForUser(user.getId());
         Set<Long> existing = this.itemRepository
            .findByCampaignIdOrderByIdAsc(id)
            .stream()
            .map(VulnCampaignItem::getVulnerabilityId)
            .collect(Collectors.toSet());
         List<Long> requested = vulnerabilityIds.stream().filter(Objects::nonNull).distinct().toList();
         Set<Long> busy = (Set<Long>)(requested.isEmpty() ? Set.of() : new HashSet<>(this.itemRepository.findVulnIdsInOpenCampaign(requested)));
         int added = 0;
         int createdOrders = 0;

         for (Long vulnerabilityId : requested) {
            if (!existing.contains(vulnerabilityId)) {
               if (busy.contains(vulnerabilityId)) {
                  throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "漏洞 #" + vulnerabilityId + " 已在其他进行中的战役里");
               }

               Vulnerability vuln = (Vulnerability)this.vulnerabilityRepository
                  .findById(vulnerabilityId)
                  .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "漏洞不存在"));
               if (vuln.getDeletedAt() != null || !this.dataScopeService.isVisible(vuln, scope)) {
                  throw new ResponseStatusException(HttpStatus.NOT_FOUND, "漏洞不存在");
               }

               int orders = this.attach(campaign.getId(), vuln, user);
               createdOrders += orders;
               added++;
            }
         }

         if (added == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "所选漏洞已在本次战役中");
         } else {
            campaign.setUpdatedAt(OffsetDateTime.now());
            this.campaignRepository.save(campaign);
            this.consolidate(id, user);
            Map<String, Object> out = this.detail(id, user);
            out.put("added", added);
            out.put("createdWorkOrders", createdOrders);
            return out;
         }
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择漏洞");
      }
   }

   @Transactional
   public Map<String, Object> removeItem(Long id, Long vulnerabilityId, SysUser user) {
      this.requireAdmin(user);
      this.requireOpen(id);
      VulnCampaignItem item = this.itemRepository
         .findByCampaignIdAndVulnerabilityId(id, vulnerabilityId)
         .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "战役中没有这条漏洞"));
      this.itemRepository.delete(item);
      VulnCampaign campaign = this.require(id);
      campaign.setUpdatedAt(OffsetDateTime.now());
      this.campaignRepository.save(campaign);
      return this.detail(id, user);
   }

   private int attach(Long campaignId, Vulnerability vuln, SysUser user) {
      WorkOrder active = this.workOrderRepository.findActiveByItemVulnerabilityId(vuln.getId()).orElse(null);
      boolean created = false;
      Long workOrderId = active == null ? null : active.getId();
      if (active == null && !VulnDuplicateGuard.isClosedLike(vuln)) {
         Long shared = this.findModuleWorkOrder(campaignId, vuln.getAppSubsystemId());
         if (shared != null) {
            this.workOrderService.appendVulnerability(shared, vuln, user);
            workOrderId = shared;
         } else {
            String campaignName = this.campaignRepository.findById(campaignId).map(VulnCampaign::getName).orElse("战役");
            WorkOrder createdOrder = this.openOrder(List.of(vuln), this.moduleTitle(campaignName, vuln, 1), user);
            workOrderId = createdOrder.getId();
            created = true;
         }
      }

      VulnCampaignItem item = new VulnCampaignItem();
      item.setCampaignId(campaignId);
      item.setVulnerabilityId(vuln.getId());
      item.setWorkOrderId(workOrderId);
      item.setCreatedWorkOrder(created || active == null && workOrderId != null);
      this.itemRepository.save(item);
      return created ? 1 : 0;
   }

   private void requireAdmin(SysUser user) {
      if (user == null || !this.menuPermissionService.isPlatformAdmin(user.getId())) {
         throw new ResponseStatusException(HttpStatus.FORBIDDEN, "只有管理员可以添加或移出漏洞");
      }
   }

   private VulnCampaign requireOpen(Long id) {
      VulnCampaign campaign = this.require(id);
      if (!"OPEN".equals(campaign.getStatus())) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "战役已结束");
      } else {
         return campaign;
      }
   }

   private int placeMembers(VulnCampaign campaign, List<Vulnerability> vulns, SysUser user) {
      Map<String, List<Vulnerability>> grouped = new LinkedHashMap<>();
      int createdOrders = 0;

      for (Vulnerability vuln : vulns) {
         WorkOrder active = this.workOrderRepository.findActiveByItemVulnerabilityId(vuln.getId()).orElse(null);
         if (active == null && !VulnDuplicateGuard.isClosedLike(vuln)) {
            grouped.computeIfAbsent(moduleKey(vuln), key -> new ArrayList<>()).add(vuln);
         } else {
            this.saveMember(campaign.getId(), vuln.getId(), active == null ? null : active.getId(), false);
         }
      }

      for (List<Vulnerability> group : grouped.values()) {
         WorkOrder order = this.openOrder(group, this.moduleTitle(campaign.getName(), group.get(0), group.size()), user);
         createdOrders++;

         for (Vulnerability vulnx : group) {
            this.saveMember(campaign.getId(), vulnx.getId(), order.getId(), true);
         }
      }

      return createdOrders;
   }

   @Transactional
   public void consolidate(Long id, SysUser user) {
      VulnCampaign campaign = (VulnCampaign)this.campaignRepository.findById(id).orElse(null);
      if (campaign != null && "OPEN".equals(campaign.getStatus())) {
         List<VulnCampaignItem> items = this.itemRepository.findByCampaignIdOrderByIdAsc(id);
         Map<Long, Vulnerability> vulns = new HashMap<>();
         this.vulnerabilityRepository.findAllById(items.stream().map(VulnCampaignItem::getVulnerabilityId).toList()).forEach(v -> vulns.put(v.getId(), v));
         Map<Long, List<VulnCampaignItem>> byModule = new LinkedHashMap<>();

         for (VulnCampaignItem item : items) {
            if (item.isCreatedWorkOrder() && item.getWorkOrderId() != null) {
               Vulnerability vuln = vulns.get(item.getVulnerabilityId());
               if (vuln != null && vuln.getAppSubsystemId() != null) {
                  byModule.computeIfAbsent(vuln.getAppSubsystemId(), key -> new ArrayList<>()).add(item);
               }
            }
         }

         for (List<VulnCampaignItem> group : byModule.values()) {
            List<Long> orderIds = new ArrayList<>();

            for (VulnCampaignItem itemx : group) {
               WorkOrder order = (WorkOrder)this.workOrderRepository.findById(itemx.getWorkOrderId()).orElse(null);
               if (order != null && "ACTIVE".equals(order.getStatus()) && !orderIds.contains(order.getId())) {
                  orderIds.add(order.getId());
               }
            }

            if (orderIds.size() >= 2) {
               Long target = orderIds.stream().min(Long::compareTo).orElseThrow();

               for (VulnCampaignItem itemxx : group) {
                  if (itemxx.getWorkOrderId() != null && !itemxx.getWorkOrderId().equals(target)) {
                     WorkOrder order = (WorkOrder)this.workOrderRepository.findById(itemxx.getWorkOrderId()).orElse(null);
                     if (order != null && "ACTIVE".equals(order.getStatus())) {
                        this.workOrderService.rehomeActiveItem(itemxx.getVulnerabilityId(), target, user);
                        itemxx.setWorkOrderId(target);
                        this.itemRepository.save(itemxx);
                     }
                  }
               }
            }
         }
      }
   }

   private Long findModuleWorkOrder(Long campaignId, Long subsystemId) {
      if (subsystemId == null) {
         return null;
      } else {
         for (VulnCampaignItem item : this.itemRepository.findByCampaignIdOrderByIdAsc(campaignId)) {
            if (item.getWorkOrderId() != null) {
               Vulnerability vuln = (Vulnerability)this.vulnerabilityRepository.findById(item.getVulnerabilityId()).orElse(null);
               if (vuln != null && subsystemId.equals(vuln.getAppSubsystemId())) {
                  WorkOrder order = (WorkOrder)this.workOrderRepository.findById(item.getWorkOrderId()).orElse(null);
                  if (order != null && "ACTIVE".equals(order.getStatus())) {
                     return order.getId();
                  }
               }
            }
         }

         return null;
      }
   }

   private WorkOrder openOrder(List<Vulnerability> vulns, String title, SysUser user) {
      Vulnerability first = vulns.get(0);
      WorkflowService.MatchedWorkflow matched = this.workflowService.resolveForVulnerability(first);
      Long workflowId = matched.workflow() == null ? null : matched.workflow().getId();
      Long versionId = matched.published() == null ? null : matched.published().getId();
      return this.workOrderService.createBatch(vulns, title, workflowId, versionId, user, null);
   }

   private String moduleTitle(String campaignName, Vulnerability vuln, int count) {
      String module = "未分模块";
      if (vuln.getAppSubsystemId() != null) {
         module = this.appSubsystemRepository.findById(vuln.getAppSubsystemId()).map(AppSubsystem::getName).orElse(module);
      }

      String title = campaignName + " · " + module;
      if (count > 1) {
         title = title + " · " + count + " 条";
      }

      return title;
   }

   private void saveMember(Long campaignId, Long vulnerabilityId, Long workOrderId, boolean created) {
      VulnCampaignItem item = new VulnCampaignItem();
      item.setCampaignId(campaignId);
      item.setVulnerabilityId(vulnerabilityId);
      item.setWorkOrderId(workOrderId);
      item.setCreatedWorkOrder(created);
      this.itemRepository.save(item);
   }

   private static String moduleKey(Vulnerability vuln) {
      return vuln.getAppSubsystemId() != null ? "sub:" + vuln.getAppSubsystemId() : "solo:" + vuln.getId();
   }

   private VulnCampaignService.Match match(Map<String, Object> body, SysUser user) {
      String groupType = str(body.get("groupType"));
      if (groupType != null) {
         groupType = groupType.trim().toUpperCase(Locale.ROOT);
      }

      if (groupType != null && GROUP_TYPES.contains(groupType)) {
         boolean includeWhitelisted = Boolean.TRUE.equals(body.get("includeWhitelisted"));
         List<VulnCampaignService.Key> keys = this.parseKeys(groupType, body);
         Map<String, List<Long>> regHits = new HashMap<>();
         int regWithoutHits = 0;

         for (VulnCampaignService.Key key : keys) {
            if ("REG".equals(key.type)) {
               List<Long> hitIds = this.regulatoryVulnHitRepository.findVulnerabilityIdsByRegNo(key.id);
               regHits.put(key.id, hitIds);
               if (hitIds.isEmpty()) {
                  regWithoutHits++;
               }
            }
         }

         Specification<Vulnerability> spec = (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            ps.add(cb.isNull(root.get("deletedAt")));
            ps.add(cb.isFalse(root.get("inBaseline")));
            ps.add(cb.not(root.get("dispositionStatus").in(new Object[]{"CLOSED", "FALSE_POSITIVE", "ACCEPTED"})));
            if (!includeWhitelisted) {
               ps.add(cb.isFalse(root.get("whitelisted")));
            }

            List<Predicate> ors = new ArrayList<>();

            for (VulnCampaignService.Key keyx : keys) {
               ors.add(keyPredicate(root, cb, keyx, regHits));
            }

            ps.add(cb.or(ors.toArray(Predicate[]::new)));
            return cb.and(ps.toArray(Predicate[]::new));
         };
         Page<Vulnerability> page = this.vulnerabilityRepository.findAll(spec, PageRequest.of(0, 501, Sort.by(new String[]{"id"})));
         if (page.getTotalElements() > 500L) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "超过 500 条，请缩小范围");
         } else {
            DataScopeService.EffectiveScope scope = this.dataScopeService.resolveForUser(user.getId());
            List<Vulnerability> visible = page.getContent().stream().filter(vx -> this.dataScopeService.isVisible(vx, scope)).toList();
            List<Long> ids = visible.stream().map(Vulnerability::getId).toList();
            Set<Long> busy = (Set<Long>)(ids.isEmpty() ? Set.of() : new HashSet<>(this.itemRepository.findVulnIdsInOpenCampaign(ids)));
            List<Vulnerability> chosen = new ArrayList<>();
            int hasOrder = 0;
            Set<String> newOrderKeys = new LinkedHashSet<>();

            for (Vulnerability v : visible) {
               if (!busy.contains(v.getId())) {
                  chosen.add(v);
                  if (this.workOrderRepository.findActiveByItemVulnerabilityId(v.getId()).isPresent()) {
                     hasOrder++;
                  } else {
                     newOrderKeys.add(moduleKey(v));
                  }
               }
            }

            VulnCampaignService.Match match = new VulnCampaignService.Match();
            match.keys = keys;
            match.groupType = keys.stream().map(k -> k.type).distinct().count() == 1L ? keys.get(0).type : "MIXED";
            match.groupKey = summarize(keys);
            match.componentName = keys.size() == 1 ? keys.get(0).componentName : null;
            match.fixedVersion = keys.size() == 1 ? keys.get(0).fixedVersion : null;
            match.includeWhitelisted = includeWhitelisted;
            match.vulns = chosen;
            match.hasOrder = hasOrder;
            match.needOrder = newOrderKeys.size();
            match.skippedInCampaign = busy.size();
            match.regWithoutHits = regWithoutHits;
            return match;
         }
      } else {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "归类方式只能是 CVE、CNVD、CNNVD、监管编号或组件");
      }
   }

   private Map<String, Object> toSummary(VulnCampaign campaign, List<Vulnerability> members) {
      LocalDate today = LocalDate.now(ZONE);
      int open = 0;
      int overdue = 0;

      for (Vulnerability v : members) {
         if (!VulnDuplicateGuard.isClosedLike(v)) {
            open++;
            if (today.isAfter(campaign.getDeadline())) {
               overdue++;
            }
         }
      }

      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", campaign.getId());
      m.put("name", campaign.getName());
      m.put("groupType", campaign.getGroupType());
      m.put("groupKey", this.displayKey(campaign));
      m.put("keys", this.keyLabels(campaign));
      m.put("componentName", campaign.getComponentName());
      m.put("fixedVersion", campaign.getFixedVersion());
      m.put("deadline", campaign.getDeadline());
      m.put("description", campaign.getDescription());
      m.put("includeWhitelisted", campaign.isIncludeWhitelisted());
      m.put("status", campaign.getStatus());
      m.put("createdAt", campaign.getCreatedAt());
      m.put("total", members.size());
      m.put("openCount", open);
      m.put("closedCount", members.size() - open);
      m.put("overdueCount", overdue);
      return m;
   }

   private List<Vulnerability> visibleMembers(Long campaignId, DataScopeService.EffectiveScope scope) {
      List<Long> ids = this.itemRepository.findByCampaignIdOrderByIdAsc(campaignId).stream().map(VulnCampaignItem::getVulnerabilityId).toList();
      if (ids.isEmpty()) {
         return List.of();
      } else {
         List<Vulnerability> out = new ArrayList<>();

         for (Vulnerability v : this.vulnerabilityRepository.findAllById(ids)) {
            if (v.getDeletedAt() == null && this.dataScopeService.isVisible(v, scope)) {
               out.add(v);
            }
         }

         return out;
      }
   }

   private VulnCampaign require(Long id) {
      return (VulnCampaign)this.campaignRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "战役不存在"));
   }

   private static boolean isCreator(VulnCampaign campaign, SysUser user) {
      return user != null && user.getId() != null && user.getId().equals(campaign.getCreatedBy());
   }

   private static boolean seesAll(DataScopeService.EffectiveScope scope) {
      return scope != null && scope.all();
   }

   private String campaignName(Map<String, Object> body, VulnCampaignService.Match match) {
      String name = blankToNull(str(body.get("name")));
      return name != null ? name : "战役 · " + summarize(match.keys);
   }

   private List<String> keyLabels(VulnCampaign campaign) {
      List<VulnCampaignKey> stored = campaign.getId() == null ? List.of() : this.keyRepository.findByCampaignIdOrderByIdAsc(campaign.getId());
      return !stored.isEmpty()
         ? stored.stream().map(k -> k.getGroupKey()).toList()
         : List.of(displayKey(campaign.getGroupType(), campaign.getGroupKey(), campaign.getComponentName(), campaign.getFixedVersion()));
   }

   private static String summarize(List<VulnCampaignService.Key> keys) {
      return keys.size() == 1 ? keys.get(0).label() : keys.get(0).label() + " 等 " + keys.size() + " 个";
   }

   private List<VulnCampaignService.Key> parseKeys(String selectedType, Map<String, Object> body) {
      List<String> lines = new ArrayList<>();
      Object rawKeys = body.get("groupKeys");
      if (rawKeys instanceof List) {
         for (Object item : (List)rawKeys) {
            lines.add(str(item));
         }
      } else if (rawKeys != null) {
         lines.add(str(rawKeys));
      }

      lines.add(str(body.get("groupKey")));
      List<VulnCampaignService.Key> keys = new ArrayList<>();
      Set<String> seen = new HashSet<>();

      for (String line : lines) {
         if (line != null) {
            for (String piece : line.split("[\\n,，;；]+")) {
               String text = blankToNull(piece);
               if (text != null) {
                  VulnCampaignService.Key key = "COMPONENT".equals(selectedType)
                     ? componentKey(text)
                     : ("REG".equals(selectedType) ? regKey(text) : idKey(text, selectedType));
                  if (seen.add(key.type + "\n" + key.storedKey())) {
                     keys.add(key);
                  }
               }
            }
         }
      }

      if (keys.isEmpty()) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, emptyKeyMessage(selectedType));
      } else if (keys.size() > 50) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "一次最多 50 个编号");
      } else {
         return keys;
      }
   }

   private static VulnCampaignService.Key idKey(String text, String fallbackType) {
      String id = text.toUpperCase(Locale.ROOT);
      String type = fallbackType;
      if (id.startsWith("CNNVD")) {
         type = "CNNVD";
      } else if (id.startsWith("CNVD")) {
         type = "CNVD";
      } else if (id.startsWith("CVE")) {
         type = "CVE";
      }

      VulnCampaignService.Key key = new VulnCampaignService.Key();
      key.type = type;
      key.id = id;
      return key;
   }

   private static VulnCampaignService.Key componentKey(String text) {
      String name = text;
      String fixed = "";
      int bar = text.indexOf(124);
      if (bar >= 0) {
         name = text.substring(0, bar);
         fixed = text.substring(bar + 1).trim();
      }

      name = blankToNull(name);
      if (name == null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请填写组件名称");
      } else {
         VulnCampaignService.Key key = new VulnCampaignService.Key();
         key.type = "COMPONENT";
         key.componentName = name;
         key.fixedVersion = blankToNull(fixed);
         key.id = name.toLowerCase(Locale.ROOT);
         return key;
      }
   }

   private static String emptyKeyMessage(String selectedType) {
      if ("COMPONENT".equals(selectedType)) {
         return "请填写组件";
      } else {
         return "REG".equals(selectedType) ? "请填写监管编号" : "请填写编号";
      }
   }

   private static VulnCampaignService.Key regKey(String text) {
      VulnCampaignService.Key key = new VulnCampaignService.Key();
      key.type = "REG";
      key.id = text.trim().toUpperCase(Locale.ROOT);
      return key;
   }

   private static Predicate keyPredicate(Root<Vulnerability> root, CriteriaBuilder cb, VulnCampaignService.Key key, Map<String, List<Long>> regHits) {
      if ("REG".equals(key.type)) {
         List<Long> ids = regHits.getOrDefault(key.id, List.of());
         return ids.isEmpty() ? cb.disjunction() : root.get("id").in(ids);
      } else if ("COMPONENT".equals(key.type)) {
         Predicate name = cb.equal(cb.lower(cb.trim(root.get("componentName"))), key.id);
         Predicate version = key.fixedVersion == null
            ? cb.or(cb.isNull(root.get("fixedVersion")), cb.equal(cb.trim(root.get("fixedVersion")), ""))
            : cb.equal(cb.trim(root.get("fixedVersion")), key.fixedVersion);
         return cb.and(name, version);
      } else {
         String version = key.type;

         String field = switch (version) {
            case "CNVD" -> "cnvdId";
            case "CNNVD" -> "cnnvdId";
            default -> "cveId";
         };
         return cb.equal(cb.upper(cb.trim(root.get(field))), key.id);
      }
   }

   private String displayKey(VulnCampaign campaign) {
      if (campaign.getId() != null) {
         List<VulnCampaignKey> stored = this.keyRepository.findByCampaignIdOrderByIdAsc(campaign.getId());
         if (!stored.isEmpty()) {
            if (stored.size() == 1) {
               return stored.get(0).getGroupKey();
            }

            return stored.get(0).getGroupKey() + " 等 " + stored.size() + " 个";
         }
      }

      return displayKey(campaign.getGroupType(), campaign.getGroupKey(), campaign.getComponentName(), campaign.getFixedVersion());
   }

   private static String displayKey(String type, String key, String component, String fixed) {
      if ("COMPONENT".equals(type)) {
         return fixed != null && !fixed.isBlank() ? component + " → " + fixed : component + "（未填修复版本）";
      } else {
         return key;
      }
   }

   private static LocalDate requiredDate(Object raw) {
      String text = blankToNull(str(raw));
      if (text == null) {
         throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请填写截止日期");
      } else {
         try {
            LocalDate date = LocalDate.parse(text);
            if (date.isBefore(LocalDate.now(ZONE))) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "截止日期不能早于今天");
            } else {
               return date;
            }
         } catch (ResponseStatusException var3) {
            throw var3;
         } catch (RuntimeException var4) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "截止日期格式应为 YYYY-MM-DD");
         }
      }
   }

   private static String normId(String raw) {
      String text = blankToNull(raw);
      return text == null ? "" : text.toUpperCase(Locale.ROOT);
   }

   private static String str(Object raw) {
      return raw == null ? null : String.valueOf(raw);
   }

   private static String blankToNull(String raw) {
      if (raw == null) {
         return null;
      } else {
         String t = raw.trim();
         return t.isEmpty() ? null : t;
      }
   }

   private static <T, I> Set<I> ids(List<T> rows, Function<T, I> getter) {
      Set<I> out = new HashSet<>();

      for (T row : rows) {
         I id = getter.apply(row);
         if (id != null) {
            out.add(id);
         }
      }

      return out;
   }

   private static <T, I> Map<I, String> names(Iterable<T> rows, Function<T, I> id, Function<T, String> name) {
      Map<I, String> out = new HashMap<>();

      for (T row : rows) {
         out.put(id.apply(row), name.apply(row));
      }

      return out;
   }

   @Generated
   public VulnCampaignService(
      final VulnCampaignRepository campaignRepository,
      final VulnCampaignItemRepository itemRepository,
      final VulnCampaignKeyRepository keyRepository,
      final VulnerabilityRepository vulnerabilityRepository,
      final WorkOrderRepository workOrderRepository,
      final WorkOrderService workOrderService,
      final WorkflowService workflowService,
      final DataScopeService dataScopeService,
      final AppSystemRepository appSystemRepository,
      final AppSubsystemRepository appSubsystemRepository,
      final SysUserRepository sysUserRepository,
      final RegulatoryVulnHitRepository regulatoryVulnHitRepository,
      final MenuPermissionService menuPermissionService
   ) {
      this.campaignRepository = campaignRepository;
      this.itemRepository = itemRepository;
      this.keyRepository = keyRepository;
      this.vulnerabilityRepository = vulnerabilityRepository;
      this.workOrderRepository = workOrderRepository;
      this.workOrderService = workOrderService;
      this.workflowService = workflowService;
      this.dataScopeService = dataScopeService;
      this.appSystemRepository = appSystemRepository;
      this.appSubsystemRepository = appSubsystemRepository;
      this.sysUserRepository = sysUserRepository;
      this.regulatoryVulnHitRepository = regulatoryVulnHitRepository;
      this.menuPermissionService = menuPermissionService;
   }

   private static final class Key {
      String type;
      String id;
      String componentName;
      String fixedVersion;

      String storedKey() {
         if ("COMPONENT".equals(this.type)) {
            return this.fixedVersion == null ? this.componentName + "（未填修复版本）" : this.componentName + " → " + this.fixedVersion;
         } else {
            return this.id;
         }
      }

      String label() {
         return this.storedKey();
      }
   }

   private static final class Match {
      String groupType;
      String groupKey;
      String componentName;
      String fixedVersion;
      boolean includeWhitelisted;
      List<Vulnerability> vulns = List.of();
      int hasOrder;
      int needOrder;
      int skippedInCampaign;
      int regWithoutHits;
      List<VulnCampaignService.Key> keys = List.of();
   }
}
