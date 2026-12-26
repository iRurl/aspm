package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.Map;
import lombok.Generated;
import org.hibernate.annotations.JdbcTypeCode;

@Entity
@Table(
   name = "user_pref"
)
@IdClass(UserPrefId.class)
public class UserPref {
   @Id
   @Column(
      name = "user_id",
      nullable = false
   )
   private Long userId;
   @Id
   @Column(
      name = "pref_key",
      nullable = false,
      length = 64
   )
   private String prefKey;
   @JdbcTypeCode(3001)
   @Column(
      name = "pref_value",
      nullable = false,
      columnDefinition = "jsonb"
   )
   private Map<String, Object> prefValue;
   @Column(
      name = "updated_at",
      nullable = false
   )
   private OffsetDateTime updatedAt;

   @Generated
   public Long getUserId() {
      return this.userId;
   }

   @Generated
   public String getPrefKey() {
      return this.prefKey;
   }

   @Generated
   public Map<String, Object> getPrefValue() {
      return this.prefValue;
   }

   @Generated
   public OffsetDateTime getUpdatedAt() {
      return this.updatedAt;
   }

   @Generated
   public void setUserId(final Long userId) {
      this.userId = userId;
   }

   @Generated
   public void setPrefKey(final String prefKey) {
      this.prefKey = prefKey;
   }

   @Generated
   public void setPrefValue(final Map<String, Object> prefValue) {
      this.prefValue = prefValue;
   }

   @Generated
   public void setUpdatedAt(final OffsetDateTime updatedAt) {
      this.updatedAt = updatedAt;
   }
}
