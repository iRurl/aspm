package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;
import lombok.Generated;

@Entity
@Table(
   name = "project_app_system"
)
@IdClass(ProjectAppSystem.Pk.class)
public class ProjectAppSystem {
   @Id
   @Column(
      name = "project_id"
   )
   private Long projectId;
   @Id
   @Column(
      name = "app_system_id"
   )
   private Long appSystemId;

   @Generated
   public Long getProjectId() {
      return this.projectId;
   }

   @Generated
   public Long getAppSystemId() {
      return this.appSystemId;
   }

   @Generated
   public void setProjectId(final Long projectId) {
      this.projectId = projectId;
   }

   @Generated
   public void setAppSystemId(final Long appSystemId) {
      this.appSystemId = appSystemId;
   }

   public static class Pk implements Serializable {
      private Long projectId;
      private Long appSystemId;

      @Override
      public boolean equals(Object o) {
         if (this == o) {
            return true;
         } else {
            return !(o instanceof ProjectAppSystem.Pk pk)
               ? false
               : Objects.equals(this.projectId, pk.projectId) && Objects.equals(this.appSystemId, pk.appSystemId);
         }
      }

      @Override
      public int hashCode() {
         return Objects.hash(this.projectId, this.appSystemId);
      }

      @Generated
      public Long getProjectId() {
         return this.projectId;
      }

      @Generated
      public Long getAppSystemId() {
         return this.appSystemId;
      }

      @Generated
      public void setProjectId(final Long projectId) {
         this.projectId = projectId;
      }

      @Generated
      public void setAppSystemId(final Long appSystemId) {
         this.appSystemId = appSystemId;
      }
   }
}
