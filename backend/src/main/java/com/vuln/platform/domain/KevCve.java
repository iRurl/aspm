package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import lombok.Generated;

@Entity
@Table(
   name = "kev_cve"
)
public class KevCve {
   @Id
   @Column(
      name = "cve_id",
      length = 32
   )
   private String cveId;
   @Column(
      name = "vuln_name",
      length = 512
   )
   private String vulnName;
   @Column(
      name = "date_added"
   )
   private LocalDate dateAdded;
   @Column(
      name = "synced_at",
      nullable = false
   )
   private OffsetDateTime syncedAt;

   @Generated
   public String getCveId() {
      return this.cveId;
   }

   @Generated
   public String getVulnName() {
      return this.vulnName;
   }

   @Generated
   public LocalDate getDateAdded() {
      return this.dateAdded;
   }

   @Generated
   public OffsetDateTime getSyncedAt() {
      return this.syncedAt;
   }

   @Generated
   public void setCveId(final String cveId) {
      this.cveId = cveId;
   }

   @Generated
   public void setVulnName(final String vulnName) {
      this.vulnName = vulnName;
   }

   @Generated
   public void setDateAdded(final LocalDate dateAdded) {
      this.dateAdded = dateAdded;
   }

   @Generated
   public void setSyncedAt(final OffsetDateTime syncedAt) {
      this.syncedAt = syncedAt;
   }
}
