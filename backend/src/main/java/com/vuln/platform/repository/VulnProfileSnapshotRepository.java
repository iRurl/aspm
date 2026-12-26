package com.vuln.platform.repository;

import com.vuln.platform.domain.ScopeType;
import com.vuln.platform.domain.VulnProfileSnapshot;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VulnProfileSnapshotRepository extends JpaRepository<VulnProfileSnapshot, Long> {
   Optional<VulnProfileSnapshot> findByScopeTypeAndScopeId(ScopeType scopeType, Long scopeId);
}
