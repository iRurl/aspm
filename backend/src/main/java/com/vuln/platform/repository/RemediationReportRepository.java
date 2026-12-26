package com.vuln.platform.repository;

import com.vuln.platform.domain.RemediationReport;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RemediationReportRepository extends JpaRepository<RemediationReport, Long> {
   Optional<RemediationReport> findByReportNo(String reportNo);

   Page<RemediationReport> findAllByOrderByCreatedAtDesc(Pageable pageable);

   Page<RemediationReport> findByAppSubsystemIdOrderByCreatedAtDesc(Long appSubsystemId, Pageable pageable);
}
