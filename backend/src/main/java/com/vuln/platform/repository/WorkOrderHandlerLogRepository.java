package com.vuln.platform.repository;

import com.vuln.platform.domain.WorkOrderHandlerLog;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkOrderHandlerLogRepository extends JpaRepository<WorkOrderHandlerLog, Long> {
   List<WorkOrderHandlerLog> findByWorkOrderIdOrderByCreatedAtAscIdAsc(Long workOrderId);

   List<WorkOrderHandlerLog> findByWorkOrderIdInOrderByWorkOrderIdAscCreatedAtAscIdAsc(Collection<Long> workOrderIds);
}
