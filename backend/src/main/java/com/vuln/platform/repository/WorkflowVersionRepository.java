package com.vuln.platform.repository;

import com.vuln.platform.domain.WorkflowVersion;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkflowVersionRepository extends JpaRepository<WorkflowVersion, Long> {
   List<WorkflowVersion> findByWorkflowIdOrderByVersionNoDesc(Long workflowId);

   Optional<WorkflowVersion> findByWorkflowIdAndStatus(Long workflowId, String status);

   Optional<WorkflowVersion> findFirstByWorkflowIdAndStatusOrderByVersionNoDesc(Long workflowId, String status);

   Optional<WorkflowVersion> findByIdAndWorkflowId(Long id, Long workflowId);

   int countByWorkflowId(Long workflowId);

   void deleteByWorkflowId(Long workflowId);
}
