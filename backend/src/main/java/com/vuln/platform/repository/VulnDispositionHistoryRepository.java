package com.vuln.platform.repository;

import com.vuln.platform.domain.VulnDispositionHistory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VulnDispositionHistoryRepository extends JpaRepository<VulnDispositionHistory, Long> {
   List<VulnDispositionHistory> findByVulnIdOrderByCreatedAtDesc(Long vulnId);
}
