package com.vuln.platform.service;

import com.vuln.platform.domain.ScopeType;
import com.vuln.platform.web.dto.SecurityProfileOverviewDto;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

@Component
public class ProfileStatsCache {
   private static final long TTL_MS = 120000L;
   private final ConcurrentHashMap<String, ProfileStatsCache.Entry> overviewCache = new ConcurrentHashMap<>();

   public SecurityProfileOverviewDto getOverview(ScopeType scopeType, Long scopeId) {
      ProfileStatsCache.Entry e = this.overviewCache.get(key(scopeType, scopeId));
      if (e == null) {
         return null;
      } else if (System.currentTimeMillis() - e.cachedAtMs() > 120000L) {
         this.overviewCache.remove(key(scopeType, scopeId), e);
         return null;
      } else {
         return e.dto();
      }
   }

   public void putOverview(ScopeType scopeType, Long scopeId, SecurityProfileOverviewDto dto) {
      this.overviewCache.put(key(scopeType, scopeId), new ProfileStatsCache.Entry(dto, System.currentTimeMillis()));
   }

   public void invalidate(ScopeType scopeType, Long scopeId) {
      this.overviewCache.remove(key(scopeType, scopeId));
   }

   public void invalidateAll() {
      this.overviewCache.clear();
   }

   private static String key(ScopeType scopeType, Long scopeId) {
      return scopeType.name() + ":" + scopeId;
   }

   private record Entry(SecurityProfileOverviewDto dto, long cachedAtMs) {
   }
}
