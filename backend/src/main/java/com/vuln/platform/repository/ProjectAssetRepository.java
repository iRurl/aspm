package com.vuln.platform.repository;

import com.vuln.platform.domain.ProjectAsset;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectAssetRepository extends JpaRepository<ProjectAsset, Long> {
   Optional<ProjectAsset> findByCode(String code);

   boolean existsByOwnerDeptId(Long ownerDeptId);
}
