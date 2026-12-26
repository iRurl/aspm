package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.Generated;

@Entity
@Table(
   name = "export_report"
)
public class ExportReport {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "report_no",
      nullable = false,
      unique = true,
      length = 64
   )
   private String reportNo;
   @Column(
      name = "report_type",
      nullable = false,
      length = 32
   )
   private String reportType;
   @Column(
      nullable = false,
      length = 512
   )
   private String title;
   @Column(
      nullable = false,
      length = 32
   )
   private String status = "READY";
   @Column(
      name = "file_rel_path",
      nullable = false,
      length = 512
   )
   private String fileRelPath;
   @Column(
      name = "download_name",
      nullable = false,
      length = 256
   )
   private String downloadName;
   @Column(
      name = "item_count",
      nullable = false
   )
   private int itemCount;
   @Column(
      name = "source_mode",
      length = 32
   )
   private String sourceMode;
   @Column(
      name = "source_id"
   )
   private Long sourceId;
   @Column(
      name = "source_ref",
      length = 128
   )
   private String sourceRef;
   @Column(
      name = "created_by"
   )
   private Long createdBy;
   @Column(
      name = "created_at",
      nullable = false
   )
   private OffsetDateTime createdAt;

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public String getReportNo() {
      return this.reportNo;
   }

   @Generated
   public String getReportType() {
      return this.reportType;
   }

   @Generated
   public String getTitle() {
      return this.title;
   }

   @Generated
   public String getStatus() {
      return this.status;
   }

   @Generated
   public String getFileRelPath() {
      return this.fileRelPath;
   }

   @Generated
   public String getDownloadName() {
      return this.downloadName;
   }

   @Generated
   public int getItemCount() {
      return this.itemCount;
   }

   @Generated
   public String getSourceMode() {
      return this.sourceMode;
   }

   @Generated
   public Long getSourceId() {
      return this.sourceId;
   }

   @Generated
   public String getSourceRef() {
      return this.sourceRef;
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
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setReportNo(final String reportNo) {
      this.reportNo = reportNo;
   }

   @Generated
   public void setReportType(final String reportType) {
      this.reportType = reportType;
   }

   @Generated
   public void setTitle(final String title) {
      this.title = title;
   }

   @Generated
   public void setStatus(final String status) {
      this.status = status;
   }

   @Generated
   public void setFileRelPath(final String fileRelPath) {
      this.fileRelPath = fileRelPath;
   }

   @Generated
   public void setDownloadName(final String downloadName) {
      this.downloadName = downloadName;
   }

   @Generated
   public void setItemCount(final int itemCount) {
      this.itemCount = itemCount;
   }

   @Generated
   public void setSourceMode(final String sourceMode) {
      this.sourceMode = sourceMode;
   }

   @Generated
   public void setSourceId(final Long sourceId) {
      this.sourceId = sourceId;
   }

   @Generated
   public void setSourceRef(final String sourceRef) {
      this.sourceRef = sourceRef;
   }

   @Generated
   public void setCreatedBy(final Long createdBy) {
      this.createdBy = createdBy;
   }

   @Generated
   public void setCreatedAt(final OffsetDateTime createdAt) {
      this.createdAt = createdAt;
   }
}
