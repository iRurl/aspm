package com.vuln.platform.repository;

import com.vuln.platform.domain.AppSystem;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppSystemRepository extends JpaRepository<AppSystem, Long> {
   Optional<AppSystem> findByCode(String code);

   boolean existsByDeptId(Long deptId);

   boolean existsByBizDeptId(Long bizDeptId);

   boolean existsByDevDeptId(Long devDeptId);
}
