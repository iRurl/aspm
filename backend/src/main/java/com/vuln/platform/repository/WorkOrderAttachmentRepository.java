package com.vuln.platform.repository;

import com.vuln.platform.domain.WorkOrderAttachment;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkOrderAttachmentRepository extends JpaRepository<WorkOrderAttachment, Long> {
   List<WorkOrderAttachment> findByWorkOrderIdOrderByIdAsc(Long workOrderId);

   long countByWorkOrderIdAndStageCode(Long workOrderId, String stageCode);
}
