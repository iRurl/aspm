package com.vuln.platform.repository;

import com.vuln.platform.domain.ToolInstance;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ToolInstanceRepository extends JpaRepository<ToolInstance, Long> {
   Optional<ToolInstance> findByCode(String code);
}
