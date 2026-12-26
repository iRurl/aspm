package com.vuln.platform.repository;

import com.vuln.platform.domain.VulnTagRel;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;

public interface VulnTagRelRepository extends JpaRepository<VulnTagRel, VulnTagRel.Pk> {
   List<VulnTagRel> findByVulnId(Long vulnId);

   List<VulnTagRel> findByVulnIdIn(Collection<Long> vulnIds);

   boolean existsByTagId(Long tagId);

   @Modifying
   void deleteByVulnId(Long vulnId);
}
