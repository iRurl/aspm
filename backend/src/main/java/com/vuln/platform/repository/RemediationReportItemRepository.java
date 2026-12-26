package com.vuln.platform.repository;

import com.vuln.platform.domain.RemediationReportItem;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RemediationReportItemRepository extends JpaRepository<RemediationReportItem, Long> {
   List<RemediationReportItem> findByReportIdOrderByIdAsc(Long reportId);

   boolean existsByVulnIdAndItemStatus(Long vulnId, String itemStatus);
}
