package com.vuln.platform.repository;

import com.vuln.platform.domain.RegulatoryVuln;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RegulatoryVulnRepository extends JpaRepository<RegulatoryVuln, Long> {
   Optional<RegulatoryVuln> findByRegNoIgnoreCase(String regNo);

   List<RegulatoryVuln> findByStatus(String status);

   List<RegulatoryVuln> findByStatusAndCveIdIgnoreCase(String status, String cveId);

   List<RegulatoryVuln> findByStatusAndVendorVulnIdIgnoreCase(String status, String vendorVulnId);

   List<RegulatoryVuln> findByStatusAndRegNoIgnoreCase(String status, String regNo);

   List<RegulatoryVuln> findByStatusAndCnvdIdIgnoreCase(String status, String cnvdId);

   List<RegulatoryVuln> findByStatusAndCnnvdIdIgnoreCase(String status, String cnnvdId);

   @Query("SELECT r FROM RegulatoryVuln r\nWHERE (:keyword IS NULL OR :keyword = ''\n       OR LOWER(r.title) LIKE LOWER(CONCAT('%', :keyword, '%'))\n       OR LOWER(r.regNo) LIKE LOWER(CONCAT('%', :keyword, '%'))\n       OR LOWER(COALESCE(r.docNo, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))\n       OR LOWER(COALESCE(r.noticeName, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))\n       OR LOWER(COALESCE(r.cveId, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))\n       OR LOWER(COALESCE(r.cnvdId, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))\n       OR LOWER(COALESCE(r.cnnvdId, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))\n       OR LOWER(COALESCE(r.vendorVulnId, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))\n      )\n  AND (:agency IS NULL OR :agency = '' OR r.agency = :agency)\n  AND (:sourceType IS NULL OR :sourceType = '' OR r.sourceType = :sourceType)\n  AND (:severity IS NULL OR :severity = '' OR r.severity = :severity)\n  AND (:status IS NULL OR :status = '' OR r.status = :status)\n  AND (:applyYear IS NULL OR r.applyYear = :applyYear)\n  AND (:batchLabel IS NULL OR :batchLabel = ''\n       OR LOWER(COALESCE(r.batchLabel, '')) LIKE LOWER(CONCAT('%', :batchLabel, '%')))\n  AND (:hasIssuedFrom = FALSE OR r.issuedAt >= :issuedFrom)\n  AND (:hasIssuedTo = FALSE OR r.issuedAt <= :issuedTo)\nORDER BY r.id DESC\n")
   Page<RegulatoryVuln> search(
      @Param("keyword") String keyword,
      @Param("agency") String agency,
      @Param("sourceType") String sourceType,
      @Param("severity") String severity,
      @Param("status") String status,
      @Param("applyYear") Integer applyYear,
      @Param("batchLabel") String batchLabel,
      @Param("hasIssuedFrom") boolean hasIssuedFrom,
      @Param("issuedFrom") LocalDate issuedFrom,
      @Param("hasIssuedTo") boolean hasIssuedTo,
      @Param("issuedTo") LocalDate issuedTo,
      Pageable pageable
   );
}
