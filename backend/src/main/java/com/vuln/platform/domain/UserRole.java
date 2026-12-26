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
   name = "user_role"
)
@IdClass(UserRole.Pk.class)
public class UserRole {
   @Id
   @Column(
      name = "user_id"
   )
   private Long userId;
   @Id
   @Column(
      name = "role_id"
   )
   private Long roleId;

   @Generated
   public Long getUserId() {
      return this.userId;
   }

   @Generated
   public Long getRoleId() {
      return this.roleId;
   }

   @Generated
   public void setUserId(final Long userId) {
      this.userId = userId;
   }

   @Generated
   public void setRoleId(final Long roleId) {
      this.roleId = roleId;
   }

   public static class Pk implements Serializable {
      private Long userId;
      private Long roleId;

      @Override
      public boolean equals(Object o) {
         if (this == o) {
            return true;
         } else {
            return !(o instanceof UserRole.Pk pk) ? false : Objects.equals(this.userId, pk.userId) && Objects.equals(this.roleId, pk.roleId);
         }
      }

      @Override
      public int hashCode() {
         return Objects.hash(this.userId, this.roleId);
      }

      @Generated
      public Long getUserId() {
         return this.userId;
      }

      @Generated
      public Long getRoleId() {
         return this.roleId;
      }

      @Generated
      public void setUserId(final Long userId) {
         this.userId = userId;
      }

      @Generated
      public void setRoleId(final Long roleId) {
         this.roleId = roleId;
      }
   }
}
