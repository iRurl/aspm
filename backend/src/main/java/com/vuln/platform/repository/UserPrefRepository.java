package com.vuln.platform.repository;

import com.vuln.platform.domain.UserPref;
import com.vuln.platform.domain.UserPrefId;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserPrefRepository extends JpaRepository<UserPref, UserPrefId> {
   Optional<UserPref> findByUserIdAndPrefKey(Long userId, String prefKey);

   void deleteByUserIdAndPrefKey(Long userId, String prefKey);
}
