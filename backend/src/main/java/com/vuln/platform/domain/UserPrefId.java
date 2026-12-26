package com.vuln.platform.domain;

import java.io.Serializable;
import lombok.Generated;

public class UserPrefId implements Serializable {
   private Long userId;
   private String prefKey;

   @Generated
   public Long getUserId() {
      return this.userId;
   }

   @Generated
   public String getPrefKey() {
      return this.prefKey;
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
   public UserPrefId() {
   }

   @Generated
   public UserPrefId(final Long userId, final String prefKey) {
      this.userId = userId;
      this.prefKey = prefKey;
   }

   @Generated
   @Override
   public boolean equals(final Object o) {
      if (o == this) {
         return true;
      } else if (!(o instanceof UserPrefId other)) {
         return false;
      } else if (!other.canEqual(this)) {
         return false;
      } else {
         Object this$userId = this.getUserId();
         Object other$userId = other.getUserId();
         if (this$userId == null ? other$userId == null : this$userId.equals(other$userId)) {
            Object this$prefKey = this.getPrefKey();
            Object other$prefKey = other.getPrefKey();
            return this$prefKey == null ? other$prefKey == null : this$prefKey.equals(other$prefKey);
         } else {
            return false;
         }
      }
   }

   @Generated
   protected boolean canEqual(final Object other) {
      return other instanceof UserPrefId;
   }

   @Generated
   @Override
   public int hashCode() {
      int PRIME = 59;
      int result = 1;
      Object $userId = this.getUserId();
      result = result * 59 + ($userId == null ? 43 : $userId.hashCode());
      Object $prefKey = this.getPrefKey();
      return result * 59 + ($prefKey == null ? 43 : $prefKey.hashCode());
   }
}
