package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.OffsetDateTime;
import java.util.Objects;
import lombok.Generated;

@Entity
@Table(
   name = "vuln_tag_rel"
)
@IdClass(VulnTagRel.Pk.class)
public class VulnTagRel {
   @Id
   @Column(
      name = "vuln_id",
      nullable = false
   )
   private Long vulnId;
   @Id
   @Column(
      name = "tag_id",
      nullable = false
   )
   private Long tagId;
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
   public Long getVulnId() {
      return this.vulnId;
   }

   @Generated
   public Long getTagId() {
      return this.tagId;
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
   public void setVulnId(final Long vulnId) {
      this.vulnId = vulnId;
   }

   @Generated
   public void setTagId(final Long tagId) {
      this.tagId = tagId;
   }

   @Generated
   public void setCreatedBy(final Long createdBy) {
      this.createdBy = createdBy;
   }

   @Generated
   public void setCreatedAt(final OffsetDateTime createdAt) {
      this.createdAt = createdAt;
   }

   public static class Pk implements Serializable {
      private Long vulnId;
      private Long tagId;

      @Override
      public boolean equals(Object o) {
         if (this == o) {
            return true;
         } else {
            return !(o instanceof VulnTagRel.Pk pk) ? false : Objects.equals(this.vulnId, pk.vulnId) && Objects.equals(this.tagId, pk.tagId);
         }
      }

      @Override
      public int hashCode() {
         return Objects.hash(this.vulnId, this.tagId);
      }

      @Generated
      public Long getVulnId() {
         return this.vulnId;
      }

      @Generated
      public Long getTagId() {
         return this.tagId;
      }

      @Generated
      public void setVulnId(final Long vulnId) {
         this.vulnId = vulnId;
      }

      @Generated
      public void setTagId(final Long tagId) {
         this.tagId = tagId;
      }
   }
}
