package com.vuln.platform.repository;

import com.vuln.platform.domain.RegulatoryVulnHit;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RegulatoryVulnHitRepository extends JpaRepository<RegulatoryVulnHit, Long> {
   Optional<RegulatoryVulnHit> findByRegulatoryIdAndVulnerabilityId(Long regulatoryId, Long vulnerabilityId);

   Page<RegulatoryVulnHit> findByRegulatoryIdOrderByIdDesc(Long regulatoryId, Pageable pageable);

   List<RegulatoryVulnHit> findByRegulatoryId(Long regulatoryId);

   List<RegulatoryVulnHit> findByVulnerabilityId(Long vulnerabilityId);

   List<RegulatoryVulnHit> findByVulnerabilityIdIn(Collection<Long> vulnerabilityIds);

   @Query("select h.vulnerabilityId from RegulatoryVulnHit h, RegulatoryVuln r\nwhere h.regulatoryId = r.id and upper(trim(r.regNo)) = :regNo\n")
   List<Long> findVulnerabilityIdsByRegNo(@Param("regNo") String regNo);

   long countByRegulatoryId(Long regulatoryId);

   void deleteByRegulatoryId(Long regulatoryId);
}
