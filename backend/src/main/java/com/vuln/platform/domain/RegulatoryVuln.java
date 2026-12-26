package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import lombok.Generated;

@Entity
@Table(
   name = "regulatory_vuln"
)
public class RegulatoryVuln {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "reg_no",
      nullable = false,
      length = 64
   )
   private String regNo;
   @Column(
      nullable = false,
      length = 512
   )
   private String title;
   @Column(
      name = "cve_id",
      length = 64
   )
   private String cveId;
   @Column(
      name = "cnvd_id",
      length = 64
   )
   private String cnvdId;
   @Column(
      name = "cnnvd_id",
      length = 64
   )
   private String cnnvdId;
   @Column(
      name = "vendor_vuln_id",
      length = 128
   )
   private String vendorVulnId;
   @Column(
      nullable = false,
      length = 64
   )
   private String agency;
   @Column(
      name = "source_type",
      nullable = false,
      length = 64
   )
   private String sourceType;
   @Column(
      name = "doc_no",
      length = 256
   )
   private String docNo;
   @Column(
      name = "notice_name",
      length = 512
   )
   private String noticeName;
   @Column(
      name = "issued_at"
   )
   private LocalDate issuedAt;
   @Column(
      length = 16
   )
   private String severity;
   @Column(
      name = "vuln_type",
      length = 128
   )
   private String vulnType;
   @Column(
      name = "affected_component",
      length = 512
   )
   private String affectedComponent;
   @Column(
      name = "affected_version_range",
      length = 256
   )
   private String affectedVersionRange;
   @Column(
      name = "investigate_deadline"
   )
   private LocalDate investigateDeadline;
   @Column(
      name = "fix_deadline"
   )
   private LocalDate fixDeadline;
   @Column(
      name = "apply_year"
   )
   private Integer applyYear;
   @Column(
      name = "batch_label",
      length = 128
   )
   private String batchLabel;
   @Column(
      name = "investigate_scope",
      columnDefinition = "TEXT"
   )
   private String investigateScope;
   @Column(
      name = "remediation_req",
      columnDefinition = "TEXT"
   )
   private String remediationReq;
   @Column(
      name = "reference_url",
      columnDefinition = "TEXT"
   )
   private String referenceUrl;
   @Column(
      nullable = false,
      length = 32
   )
   private String status = "ACTIVE";
   @Column(
      name = "created_by"
   )
   private Long createdBy;
   @Column(
      name = "created_at",
      nullable = false
   )
   private OffsetDateTime createdAt;
   @Column(
      name = "updated_at",
      nullable = false
   )
   private OffsetDateTime updatedAt;

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public String getRegNo() {
      return this.regNo;
   }

   @Generated
   public String getTitle() {
      return this.title;
   }

   @Generated
   public String getCveId() {
      return this.cveId;
   }

   @Generated
   public String getCnvdId() {
      return this.cnvdId;
   }

   @Generated
   public String getCnnvdId() {
      return this.cnnvdId;
   }

   @Generated
   public String getVendorVulnId() {
      return this.vendorVulnId;
   }

   @Generated
   public String getAgency() {
      return this.agency;
   }

   @Generated
   public String getSourceType() {
      return this.sourceType;
   }

   @Generated
   public String getDocNo() {
      return this.docNo;
   }

   @Generated
   public String getNoticeName() {
      return this.noticeName;
   }

   @Generated
   public LocalDate getIssuedAt() {
      return this.issuedAt;
   }

   @Generated
   public String getSeverity() {
      return this.severity;
   }

   @Generated
   public String getVulnType() {
      return this.vulnType;
   }

   @Generated
   public String getAffectedComponent() {
      return this.affectedComponent;
   }

   @Generated
   public String getAffectedVersionRange() {
      return this.affectedVersionRange;
   }

   @Generated
   public LocalDate getInvestigateDeadline() {
      return this.investigateDeadline;
   }

   @Generated
   public LocalDate getFixDeadline() {
      return this.fixDeadline;
   }

   @Generated
   public Integer getApplyYear() {
      return this.applyYear;
   }

   @Generated
   public String getBatchLabel() {
      return this.batchLabel;
   }

   @Generated
   public String getInvestigateScope() {
      return this.investigateScope;
   }

   @Generated
   public String getRemediationReq() {
      return this.remediationReq;
   }

   @Generated
   public String getReferenceUrl() {
      return this.referenceUrl;
   }

   @Generated
   public String getStatus() {
      return this.status;
   }

   @Generated
   public Long getCreatedBy() {
      return this.createdBy;
   }

   @Generated
   public OffsetDateTime getCreatedAt() {
      return this.createdAt;
   }

   @Generated
   public OffsetDateTime getUpdatedAt() {
      return this.updatedAt;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setRegNo(final String regNo) {
      this.regNo = regNo;
   }

   @Generated
   public void setTitle(final String title) {
      this.title = title;
   }

   @Generated
   public void setCveId(final String cveId) {
      this.cveId = cveId;
   }

   @Generated
   public void setCnvdId(final String cnvdId) {
      this.cnvdId = cnvdId;
   }

   @Generated
   public void setCnnvdId(final String cnnvdId) {
      this.cnnvdId = cnnvdId;
   }

   @Generated
   public void setVendorVulnId(final String vendorVulnId) {
      this.vendorVulnId = vendorVulnId;
   }

   @Generated
   public void setAgency(final String agency) {
      this.agency = agency;
   }

   @Generated
   public void setSourceType(final String sourceType) {
      this.sourceType = sourceType;
   }

   @Generated
   public void setDocNo(final String docNo) {
      this.docNo = docNo;
   }

   @Generated
   public void setNoticeName(final String noticeName) {
      this.noticeName = noticeName;
   }

   @Generated
   public void setIssuedAt(final LocalDate issuedAt) {
      this.issuedAt = issuedAt;
   }

   @Generated
   public void setSeverity(final String severity) {
      this.severity = severity;
   }

   @Generated
   public void setVulnType(final String vulnType) {
      this.vulnType = vulnType;
   }

   @Generated
   public void setAffectedComponent(final String affectedComponent) {
      this.affectedComponent = affectedComponent;
   }

   @Generated
   public void setAffectedVersionRange(final String affectedVersionRange) {
      this.affectedVersionRange = affectedVersionRange;
   }

   @Generated
   public void setInvestigateDeadline(final LocalDate investigateDeadline) {
      this.investigateDeadline = investigateDeadline;
   }

   @Generated
   public void setFixDeadline(final LocalDate fixDeadline) {
      this.fixDeadline = fixDeadline;
   }

   @Generated
   public void setApplyYear(final Integer applyYear) {
      this.applyYear = applyYear;
   }

   @Generated
   public void setBatchLabel(final String batchLabel) {
      this.batchLabel = batchLabel;
   }

   @Generated
   public void setInvestigateScope(final String investigateScope) {
      this.investigateScope = investigateScope;
   }

   @Generated
   public void setRemediationReq(final String remediationReq) {
      this.remediationReq = remediationReq;
   }

   @Generated
   public void setReferenceUrl(final String referenceUrl) {
      this.referenceUrl = referenceUrl;
   }

   @Generated
   public void setStatus(final String status) {
      this.status = status;
   }

   @Generated
   public void setCreatedBy(final Long createdBy) {
      this.createdBy = createdBy;
   }

   @Generated
   public void setCreatedAt(final OffsetDateTime createdAt) {
      this.createdAt = createdAt;
   }

   @Generated
   public void setUpdatedAt(final OffsetDateTime updatedAt) {
      this.updatedAt = updatedAt;
   }
}
