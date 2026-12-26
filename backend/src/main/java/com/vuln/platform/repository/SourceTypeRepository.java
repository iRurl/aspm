package com.vuln.platform.repository;

import com.vuln.platform.domain.SourceType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SourceTypeRepository extends JpaRepository<SourceType, Long> {
   Optional<SourceType> findByCode(String code);

   List<SourceType> findByEnabledTrueOrderBySortOrderAscIdAsc();
}
