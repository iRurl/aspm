package com.vuln.platform.repository;

import com.vuln.platform.domain.PlatformUpdatePack;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlatformUpdatePackRepository extends JpaRepository<PlatformUpdatePack, Long> {
   List<PlatformUpdatePack> findAllByOrderByCreatedAtDesc();

   Optional<PlatformUpdatePack> findFirstByStatusOrderByUpdatedAtDesc(String status);
}
