package com.vuln.platform.repository;

import com.vuln.platform.domain.UserRole;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRoleRepository extends JpaRepository<UserRole, UserRole.Pk> {
   List<UserRole> findByUserId(Long userId);

   List<UserRole> findByRoleId(Long roleId);

   void deleteByRoleId(Long roleId);

   void deleteByUserId(Long userId);
}
