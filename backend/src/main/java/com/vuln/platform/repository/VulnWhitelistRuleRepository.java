package com.vuln.platform.repository;

import com.vuln.platform.domain.VulnWhitelistRule;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VulnWhitelistRuleRepository extends JpaRepository<VulnWhitelistRule, Long> {
   @Query("SELECT r FROM VulnWhitelistRule r\nWHERE (:status IS NULL OR :status = '' OR r.status = :status)\n  AND (\n        :keyword IS NULL OR :keyword = ''\n        OR LOWER(r.ruleNo) LIKE LOWER(CONCAT('%', :keyword, '%'))\n        OR LOWER(COALESCE(r.matchCve, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))\n        OR LOWER(COALESCE(r.matchVendorVulnId, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))\n        OR LOWER(r.reason) LIKE LOWER(CONCAT('%', :keyword, '%'))\n      )\nORDER BY r.id DESC\n")
   Page<VulnWhitelistRule> search(@Param("status") String status, @Param("keyword") String keyword, Pageable pageable);

   List<VulnWhitelistRule> findByStatus(String status);

   List<VulnWhitelistRule> findByStatusAndExpiresAtIsNotNull(String status);

   @Query("SELECT r FROM VulnWhitelistRule r\nWHERE r.status = 'ACTIVE'\n  AND r.expiresAt IS NOT NULL\n  AND r.expiresAt < :now\n")
   List<VulnWhitelistRule> findExpiredActive(@Param("now") OffsetDateTime now);

   @Query("SELECT r FROM VulnWhitelistRule r\nWHERE r.status = 'ACTIVE'\n  AND (r.expiresAt IS NULL OR r.expiresAt > :now)\n  AND (\n        (r.matchType = 'SINGLE_VULN' AND r.matchVulnerabilityId = :vulnId)\n        OR (r.matchType = 'CVE' AND r.matchCve IS NOT NULL AND LOWER(r.matchCve) = LOWER(:cveId))\n        OR (r.matchType = 'VENDOR_VULN_ID' AND r.matchVendorVulnId IS NOT NULL\n            AND LOWER(r.matchVendorVulnId) = LOWER(:vendorVulnId))\n        OR (r.matchType = 'FINGERPRINT' AND r.matchFingerprint IS NOT NULL\n            AND r.matchFingerprint = :fingerprint)\n      )\nORDER BY r.id DESC\n")
   List<VulnWhitelistRule> findCandidateActiveRules(
      @Param("now") OffsetDateTime now,
      @Param("vulnId") Long vulnId,
      @Param("cveId") String cveId,
      @Param("vendorVulnId") String vendorVulnId,
      @Param("fingerprint") String fingerprint
   );
}
