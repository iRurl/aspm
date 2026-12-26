package com.vuln.platform.repository;

import com.vuln.platform.domain.ExportReport;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ExportReportRepository extends JpaRepository<ExportReport, Long>, JpaSpecificationExecutor<ExportReport> {
   Optional<ExportReport> findByReportTypeAndSourceId(String reportType, Long sourceId);

   long countByReportNoStartingWith(String prefix);
}
