package com.vuln.platform.repository;

import com.vuln.platform.domain.ScopeType;
import com.vuln.platform.domain.VulnBaseline;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VulnBaselineRepository extends JpaRepository<VulnBaseline, Long> {
   Page<VulnBaseline> findByStatusOrderByIdDesc(String status, Pageable pageable);

   @Query("SELECT b FROM VulnBaseline b\nWHERE (:status IS NULL OR :status = '' OR b.status = :status)\n  AND (:scopeType IS NULL OR b.scopeType = :scopeType)\n  AND (:scopeId IS NULL OR b.scopeId = :scopeId)\n  AND (\n        :keyword IS NULL OR :keyword = ''\n        OR LOWER(b.name) LIKE LOWER(CONCAT('%', :keyword, '%'))\n      )\nORDER BY b.id DESC\n")
   Page<VulnBaseline> search(
      @Param("status") String status,
      @Param("scopeType") ScopeType scopeType,
      @Param("scopeId") Long scopeId,
      @Param("keyword") String keyword,
      Pageable pageable
   );

   List<VulnBaseline> findByScopeTypeAndScopeIdAndStatus(ScopeType scopeType, Long scopeId, String status);
}
