package com.vuln.platform.repository;

import com.vuln.platform.domain.MappingRule;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MappingRuleRepository extends JpaRepository<MappingRule, Long> {
   List<MappingRule> findByProfileIdOrderBySortOrderAsc(Long profileId);

   void deleteByProfileId(Long profileId);
}
