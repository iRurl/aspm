package com.vuln.platform.service;

import com.vuln.platform.domain.ProjectAsset;
import com.vuln.platform.domain.Vulnerability;
import com.vuln.platform.repository.AppSystemRepository;
import com.vuln.platform.repository.OrgUnitRepository;
import com.vuln.platform.repository.ProjectAssetRepository;
import lombok.Generated;
import org.springframework.stereotype.Service;

@Service
public class VulnOrgAttributionService {
   private final AppSystemRepository appSystemRepository;
   private final ProjectAssetRepository projectAssetRepository;
   private final OrgUnitRepository orgUnitRepository;

   public void applyOrgSnapshot(Vulnerability vuln, Long fallbackOrgUnitId) {
      if (vuln != null) {
         Long orgId = null;
         if (vuln.getAppSystemId() != null) {
            orgId = this.appSystemRepository.findById(vuln.getAppSystemId()).map(s -> s.getBizDeptId() != null ? s.getBizDeptId() : s.getDeptId()).orElse(null);
         }

         if (orgId == null && vuln.getProjectAssetId() != null) {
            orgId = this.projectAssetRepository.findById(vuln.getProjectAssetId()).map(ProjectAsset::getOwnerDeptId).orElse(null);
         }

         if (orgId == null) {
            orgId = fallbackOrgUnitId;
         }

         this.writeSnapshot(vuln, orgId);
      }
   }

   public void writeSnapshot(Vulnerability vuln, Long orgUnitId) {
      if (orgUnitId == null) {
         vuln.setOrgUnitId(null);
         vuln.setOrgUnitCode(null);
         vuln.setOrgUnitName(null);
      } else {
         vuln.setOrgUnitId(orgUnitId);
         this.orgUnitRepository.findById(orgUnitId).ifPresentOrElse(ou -> {
            vuln.setOrgUnitCode(ou.getCode());
            vuln.setOrgUnitName(ou.getName());
         }, () -> {
            vuln.setOrgUnitCode(null);
            vuln.setOrgUnitName(null);
         });
      }
   }

   @Generated
   public VulnOrgAttributionService(
      final AppSystemRepository appSystemRepository, final ProjectAssetRepository projectAssetRepository, final OrgUnitRepository orgUnitRepository
   ) {
      this.appSystemRepository = appSystemRepository;
      this.projectAssetRepository = projectAssetRepository;
      this.orgUnitRepository = orgUnitRepository;
   }
}
