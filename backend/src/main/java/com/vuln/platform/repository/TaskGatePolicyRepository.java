package com.vuln.platform.repository;

import com.vuln.platform.domain.TaskGatePolicy;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskGatePolicyRepository extends JpaRepository<TaskGatePolicy, Long> {
   List<TaskGatePolicy> findByEnabledTrueOrderByIdAsc();

   List<TaskGatePolicy> findAllByOrderByIdDesc();
}
