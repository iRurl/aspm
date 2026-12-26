package com.vuln.platform.repository;

import com.vuln.platform.domain.CleansingProfile;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CleansingProfileRepository extends JpaRepository<CleansingProfile, Long> {
   Optional<CleansingProfile> findByCode(String code);
}
