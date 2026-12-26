package com.vuln.platform.service;

import com.vuln.platform.repository.VulnerabilityRepository;
import java.util.concurrent.atomic.AtomicLong;
import lombok.Generated;
import org.springframework.stereotype.Service;

@Service
public class VulnCountCache {
   private static final long TTL_MS = 60000L;
   private final VulnerabilityRepository vulnerabilityRepository;
   private final AtomicLong cached = new AtomicLong(-1L);
   private volatile long cachedAtMs;

   public long totalCount() {
      long now = System.currentTimeMillis();
      long value = this.cached.get();
      if (value >= 0L && now - this.cachedAtMs < 60000L) {
         return value;
      } else {
         synchronized (this) {
            now = System.currentTimeMillis();
            value = this.cached.get();
            if (value >= 0L && now - this.cachedAtMs < 60000L) {
               return value;
            } else {
               value = this.vulnerabilityRepository.count();
               this.cached.set(value);
               this.cachedAtMs = now;
               return value;
            }
         }
      }
   }

   public void invalidate() {
      this.cached.set(-1L);
      this.cachedAtMs = 0L;
   }

   @Generated
   public VulnCountCache(final VulnerabilityRepository vulnerabilityRepository) {
      this.vulnerabilityRepository = vulnerabilityRepository;
   }
}
