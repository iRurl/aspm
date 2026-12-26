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
   name = "work_order_attachment"
)
public class WorkOrderAttachment {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "work_order_id",
      nullable = false
   )
   private Long workOrderId;
   @Column(
      name = "stage_code",
      length = 64
   )
   private String stageCode;
   @Column(
      name = "file_name",
      nullable = false,
      length = 512
   )
   private String fileName;
   @Column(
      name = "file_size",
      nullable = false
   )
   private long fileSize;
   @Column(
      name = "content_type",
      length = 128
   )
   private String contentType;
   @Column(
      name = "storage_key",
      nullable = false,
      length = 512
   )
   private String storageKey;
   @Column(
      name = "uploaded_by"
   )
   private Long uploadedBy;
   @Column(
      name = "uploaded_at",
      nullable = false
   )
   private OffsetDateTime uploadedAt;

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public Long getWorkOrderId() {
      return this.workOrderId;
   }

   @Generated
   public String getStageCode() {
      return this.stageCode;
   }

   @Generated
   public String getFileName() {
      return this.fileName;
   }

   @Generated
   public long getFileSize() {
      return this.fileSize;
   }

   @Generated
   public String getContentType() {
      return this.contentType;
   }

   @Generated
   public String getStorageKey() {
      return this.storageKey;
   }

   @Generated
   public Long getUploadedBy() {
      return this.uploadedBy;
   }

   @Generated
   public OffsetDateTime getUploadedAt() {
      return this.uploadedAt;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setWorkOrderId(final Long workOrderId) {
      this.workOrderId = workOrderId;
   }

   @Generated
   public void setStageCode(final String stageCode) {
      this.stageCode = stageCode;
   }

   @Generated
   public void setFileName(final String fileName) {
      this.fileName = fileName;
   }

   @Generated
   public void setFileSize(final long fileSize) {
      this.fileSize = fileSize;
   }

   @Generated
   public void setContentType(final String contentType) {
      this.contentType = contentType;
   }

   @Generated
   public void setStorageKey(final String storageKey) {
      this.storageKey = storageKey;
   }

   @Generated
   public void setUploadedBy(final Long uploadedBy) {
      this.uploadedBy = uploadedBy;
   }

   @Generated
   public void setUploadedAt(final OffsetDateTime uploadedAt) {
      this.uploadedAt = uploadedAt;
   }
}
