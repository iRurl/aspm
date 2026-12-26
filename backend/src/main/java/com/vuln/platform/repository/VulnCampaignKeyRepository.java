package com.vuln.platform.repository;

import com.vuln.platform.domain.VulnCampaignKey;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VulnCampaignKeyRepository extends JpaRepository<VulnCampaignKey, Long> {
   List<VulnCampaignKey> findByCampaignIdOrderByIdAsc(Long campaignId);

   List<VulnCampaignKey> findByCampaignIdInOrderByIdAsc(Collection<Long> campaignIds);
}
