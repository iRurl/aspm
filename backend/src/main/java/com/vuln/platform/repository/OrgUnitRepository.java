package com.vuln.platform.repository;

import com.vuln.platform.domain.OrgUnit;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrgUnitRepository extends JpaRepository<OrgUnit, Long> {
   List<OrgUnit> findAllByOrderBySortOrderAsc();

   Optional<OrgUnit> findByCode(String code);

   boolean existsByParentId(Long parentId);

   @Query("SELECT COUNT(o) > 0 FROM OrgUnit o\nWHERE o.name = :name\n  AND ((:parentId IS NULL AND o.parentId IS NULL) OR o.parentId = :parentId)\n  AND (:excludeId IS NULL OR o.id <> :excludeId)\n")
   boolean existsSiblingWithSameName(@Param("parentId") Long parentId, @Param("name") String name, @Param("excludeId") Long excludeId);
}
