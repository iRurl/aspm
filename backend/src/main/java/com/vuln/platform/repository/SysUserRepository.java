package com.vuln.platform.repository;

import com.vuln.platform.domain.SysUser;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SysUserRepository extends JpaRepository<SysUser, Long> {
   Optional<SysUser> findByUsername(String username);

   List<SysUser> findByEmailIgnoreCase(String email);

   boolean existsByOrgUnitId(Long orgUnitId);
}
