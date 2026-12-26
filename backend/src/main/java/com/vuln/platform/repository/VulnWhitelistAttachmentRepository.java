package com.vuln.platform.repository;

import com.vuln.platform.domain.VulnWhitelistAttachment;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VulnWhitelistAttachmentRepository extends JpaRepository<VulnWhitelistAttachment, Long> {
   List<VulnWhitelistAttachment> findByWhitelistRuleIdOrderByIdAsc(Long whitelistRuleId);

   long countByWhitelistRuleId(Long whitelistRuleId);
}
