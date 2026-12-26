package com.vuln.platform.repository;

import com.vuln.platform.domain.WorkflowBindingRule;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkflowBindingRuleRepository extends JpaRepository<WorkflowBindingRule, Long> {
   List<WorkflowBindingRule> findAllByOrderByPriorityAscIdAsc();

   List<WorkflowBindingRule> findByWorkflowId(Long workflowId);

   boolean existsByOrgUnitId(Long orgUnitId);

   void deleteByWorkflowId(Long workflowId);
}
