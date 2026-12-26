package com.vuln.platform.repository;

import com.vuln.platform.domain.WhitelistExpiryRemind;
import java.time.LocalDate;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WhitelistExpiryRemindRepository extends JpaRepository<WhitelistExpiryRemind, Long> {
   long countByRuleId(Long ruleId);

   boolean existsByRuleIdAndSentOn(Long ruleId, LocalDate sentOn);
}
