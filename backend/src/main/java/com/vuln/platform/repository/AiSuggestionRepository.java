package com.vuln.platform.repository;

import com.vuln.platform.domain.AiSuggestion;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiSuggestionRepository extends JpaRepository<AiSuggestion, Long> {
   Optional<AiSuggestion> findFirstByFeatureAndTargetTypeAndTargetIdOrderByCreatedAtDesc(String feature, String targetType, Long targetId);
}
