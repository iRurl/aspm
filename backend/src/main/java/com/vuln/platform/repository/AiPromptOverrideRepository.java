package com.vuln.platform.repository;

import com.vuln.platform.domain.AiPromptOverride;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiPromptOverrideRepository extends JpaRepository<AiPromptOverride, Long> {
   Optional<AiPromptOverride> findByPurposeCodeAndSourceTypeId(String purposeCode, Long sourceTypeId);

   List<AiPromptOverride> findByPurposeCode(String purposeCode);

   void deleteByPurposeCodeAndSourceTypeId(String purposeCode, Long sourceTypeId);
}
