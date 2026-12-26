package com.vuln.platform.repository;

import com.vuln.platform.domain.IngestSkipRule;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IngestSkipRuleRepository extends JpaRepository<IngestSkipRule, Long> {
   List<IngestSkipRule> findByEnabledTrueOrderByPriorityAsc();
}
