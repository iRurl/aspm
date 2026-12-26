package com.vuln.platform.repository;

import com.vuln.platform.domain.AdapterScript;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AdapterScriptRepository extends JpaRepository<AdapterScript, Long> {
   Optional<AdapterScript> findByCode(String code);
}
