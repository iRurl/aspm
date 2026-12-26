package com.vuln.platform.repository;

import com.vuln.platform.domain.VulnTag;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VulnTagRepository extends JpaRepository<VulnTag, Long> {
   Optional<VulnTag> findByNameIgnoreCase(String name);

   List<VulnTag> findAllByOrderBySortOrderAscNameAsc();

   List<VulnTag> findByEnabledTrueOrderBySortOrderAscNameAsc();
}
