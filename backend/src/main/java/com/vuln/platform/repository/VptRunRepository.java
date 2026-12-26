package com.vuln.platform.repository;

import com.vuln.platform.domain.VptRun;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VptRunRepository extends JpaRepository<VptRun, Long> {
   Optional<VptRun> findFirstByStatusOrderByIdDesc(String status);
}
