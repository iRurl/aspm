package com.vuln.platform.repository;

import com.vuln.platform.domain.WorkOrder;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WorkOrderRepository extends JpaRepository<WorkOrder, Long> {
   Optional<WorkOrder> findFirstByVulnerabilityIdAndStatus(Long vulnerabilityId, String status);

   @Query(
      value = "SELECT w.* FROM work_order w\nJOIN work_order_item i ON i.work_order_id = w.id\nWHERE i.vulnerability_id = :vulnerabilityId\n  AND i.active = TRUE\n  AND w.status = 'ACTIVE'\nORDER BY w.id\nLIMIT 1\n",
      nativeQuery = true
   )
   Optional<WorkOrder> findActiveByItemVulnerabilityId(@Param("vulnerabilityId") Long vulnerabilityId);

   Optional<WorkOrder> findFirstByRemediationReportIdOrderByIdAsc(Long remediationReportId);

   Page<WorkOrder> findByAssigneeIdAndStatusOrderByUpdatedAtDesc(Long assigneeId, String status, Pageable pageable);

   List<WorkOrder> findByStatusAndSuspendedTrueOrderByUpdatedAtDesc(String status);

   Page<WorkOrder> findByCreatedByOrderByUpdatedAtDesc(Long createdBy, Pageable pageable);

   Page<WorkOrder> findByStatusOrderByUpdatedAtDesc(String status, Pageable pageable);

   List<WorkOrder> findByStatusAndCreatedAtBeforeOrderByUpdatedAtDesc(String status, OffsetDateTime createdAt);

   List<WorkOrder> findByRemediationReportIdOrderByIdAsc(Long reportId);

   @Query("select w from WorkOrder w\nwhere w.status = 'ACTIVE'\n   or (w.closedAt is not null and w.closedAt >= :since)\n")
   List<WorkOrder> findForTiming(@Param("since") OffsetDateTime since);

   @Query("select distinct w.vulnerabilityId from WorkOrder w")
   List<Long> findDistinctVulnerabilityIds();

   @Query(
      value = "SELECT w.* FROM work_order w\nWHERE w.status = 'ACTIVE'\n  AND (\n        w.assignee_id = :userId\n        OR EXISTS (\n            SELECT 1 FROM work_order_approval a\n            WHERE a.id = w.pending_approval_id\n              AND a.status = 'PENDING'\n              AND a.approver_user_ids @> CAST(:userIdJson AS jsonb)\n        )\n      )\nORDER BY w.updated_at DESC\n",
      countQuery = "SELECT count(*) FROM work_order w\nWHERE w.status = 'ACTIVE'\n  AND (\n        w.assignee_id = :userId\n        OR EXISTS (\n            SELECT 1 FROM work_order_approval a\n            WHERE a.id = w.pending_approval_id\n              AND a.status = 'PENDING'\n              AND a.approver_user_ids @> CAST(:userIdJson AS jsonb)\n        )\n      )\n",
      nativeQuery = true
   )
   Page<WorkOrder> findTodosForUser(@Param("userId") Long userId, @Param("userIdJson") String userIdJson, Pageable pageable);

   @Query(
      value = "SELECT w.* FROM work_order w\nWHERE w.created_by = :userId\n   OR w.assignee_id = :userId\n   OR EXISTS (\n        SELECT 1 FROM work_order_approval a\n        WHERE a.work_order_id = w.id\n          AND (\n                a.decided_by = :userId\n                OR a.approver_user_ids @> CAST(:userIdJson AS jsonb)\n                OR a.approved_user_ids @> CAST(:userIdJson AS jsonb)\n              )\n      )\nOR EXISTS (\n        SELECT 1 FROM work_order_handler_log h\n        WHERE h.work_order_id = w.id\n          AND (\n                h.actor_id = :userId\n                OR h.from_assignee_id = :userId\n                OR h.to_assignee_id = :userId\n              )\n      )\nORDER BY w.updated_at DESC\n",
      countQuery = "SELECT count(*) FROM work_order w\nWHERE w.created_by = :userId\n   OR w.assignee_id = :userId\n   OR EXISTS (\n        SELECT 1 FROM work_order_approval a\n        WHERE a.work_order_id = w.id\n          AND (\n                a.decided_by = :userId\n                OR a.approver_user_ids @> CAST(:userIdJson AS jsonb)\n                OR a.approved_user_ids @> CAST(:userIdJson AS jsonb)\n              )\n      )\n   OR EXISTS (\n        SELECT 1 FROM work_order_handler_log h\n        WHERE h.work_order_id = w.id\n          AND (\n                h.actor_id = :userId\n                OR h.from_assignee_id = :userId\n                OR h.to_assignee_id = :userId\n              )\n      )\n",
      nativeQuery = true
   )
   Page<WorkOrder> findParticipatedByUser(@Param("userId") Long userId, @Param("userIdJson") String userIdJson, Pageable pageable);

   @Query("SELECT COUNT(w) FROM WorkOrder w\nWHERE w.workflowId = :workflowId\n   OR w.workflowVersionId IN (\n        SELECT v.id FROM WorkflowVersion v WHERE v.workflowId = :workflowId\n   )\n")
   long countReferencingWorkflow(@Param("workflowId") Long workflowId);
}
