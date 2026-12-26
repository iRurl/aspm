package com.vuln.platform.repository;

import com.vuln.platform.domain.WorkOrderApproval;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkOrderApprovalRepository extends JpaRepository<WorkOrderApproval, Long> {
   List<WorkOrderApproval> findByWorkOrderIdOrderByCreatedAtDesc(Long workOrderId);
}
