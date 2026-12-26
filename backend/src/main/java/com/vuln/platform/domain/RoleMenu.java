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
   name = "role_menu"
)
public class RoleMenu {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "role_id",
      nullable = false
   )
   private Long roleId;
   @Column(
      name = "menu_code",
      nullable = false,
      length = 64
   )
   private String menuCode;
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
   public Long getRoleId() {
      return this.roleId;
   }

   @Generated
   public String getMenuCode() {
      return this.menuCode;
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
   public void setRoleId(final Long roleId) {
      this.roleId = roleId;
   }

   @Generated
   public void setMenuCode(final String menuCode) {
      this.menuCode = menuCode;
   }

   @Generated
   public void setCreatedAt(final OffsetDateTime createdAt) {
      this.createdAt = createdAt;
   }
}
