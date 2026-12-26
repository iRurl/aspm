package com.vuln.platform.repository;

import com.vuln.platform.domain.SyncJob;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SyncJobRepository extends JpaRepository<SyncJob, Long> {
   void deleteByScanTaskId(Long scanTaskId);

   List<SyncJob> findByScanTaskIdOrderByIdDesc(Long scanTaskId);
}
