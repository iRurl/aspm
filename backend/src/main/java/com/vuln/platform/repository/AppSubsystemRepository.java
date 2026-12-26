package com.vuln.platform.repository;

import com.vuln.platform.domain.AppSubsystem;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppSubsystemRepository extends JpaRepository<AppSubsystem, Long> {
   Optional<AppSubsystem> findByCode(String code);

   List<AppSubsystem> findByAppSystemId(Long appSystemId);

   long countByAppSystemId(Long appSystemId);

   boolean existsByBizDeptId(Long bizDeptId);

   boolean existsByDevDeptId(Long devDeptId);
}
