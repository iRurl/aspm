package com.vuln.platform.repository;

import com.vuln.platform.domain.RawFinding;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RawFindingRepository extends JpaRepository<RawFinding, Long> {
   Optional<RawFinding> findByToolInstanceIdAndExternalId(String toolInstanceId, String externalId);

   @Modifying(
      clearAutomatically = true,
      flushAutomatically = true
   )
   @Query("UPDATE RawFinding r SET r.scanTaskId = NULL WHERE r.scanTaskId = :taskId")
   void clearScanTaskId(@Param("taskId") Long taskId);
}
