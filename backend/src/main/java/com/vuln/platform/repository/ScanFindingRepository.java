package com.vuln.platform.repository;

import com.vuln.platform.domain.ScanFinding;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ScanFindingRepository extends JpaRepository<ScanFinding, Long> {
   List<ScanFinding> findByScanTaskId(Long scanTaskId);

   List<ScanFinding> findBySyncJobId(Long syncJobId);

   List<ScanFinding> findByVulnerabilityIdIn(Collection<Long> vulnerabilityIds);

   void deleteByScanTaskId(Long scanTaskId);
}
