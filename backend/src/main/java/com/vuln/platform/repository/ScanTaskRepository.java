package com.vuln.platform.repository;

import com.vuln.platform.domain.ScanTask;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ScanTaskRepository extends JpaRepository<ScanTask, Long>, JpaSpecificationExecutor<ScanTask> {
   Optional<ScanTask> findByTaskNo(String taskNo);

   List<ScanTask> findByStatusIn(Collection<String> statuses);

   long countByProjectAssetId(Long projectAssetId);

   long countByAppSystemId(Long appSystemId);

   long countByAppSubsystemId(Long appSubsystemId);

   long countByProjectAssetIdAndCreatedAtGreaterThanEqual(Long projectAssetId, OffsetDateTime from);

   long countByAppSystemIdAndCreatedAtGreaterThanEqual(Long appSystemId, OffsetDateTime from);

   long countByAppSubsystemIdAndCreatedAtGreaterThanEqual(Long appSubsystemId, OffsetDateTime from);

   @Query("select max(coalesce(t.finishedAt, t.createdAt)) from ScanTask t\nwhere t.projectAssetId = :id\n")
   OffsetDateTime findLastScanAtByProject(@Param("id") Long id);

   @Query("select max(coalesce(t.finishedAt, t.createdAt)) from ScanTask t\nwhere t.appSystemId = :id\n")
   OffsetDateTime findLastScanAtByAppSystem(@Param("id") Long id);

   @Query("select max(coalesce(t.finishedAt, t.createdAt)) from ScanTask t\nwhere t.appSubsystemId = :id\n")
   OffsetDateTime findLastScanAtByAppSubsystem(@Param("id") Long id);
}
