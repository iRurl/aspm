package com.vuln.platform.repository;

import com.vuln.platform.domain.AssetRepo;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssetRepoRepository extends JpaRepository<AssetRepo, Long> {
   List<AssetRepo> findByScopeTypeAndScopeIdOrderByIdAsc(String scopeType, Long scopeId);
}
