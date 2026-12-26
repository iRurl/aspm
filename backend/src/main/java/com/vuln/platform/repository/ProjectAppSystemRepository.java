package com.vuln.platform.repository;

import com.vuln.platform.domain.ProjectAppSystem;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectAppSystemRepository extends JpaRepository<ProjectAppSystem, ProjectAppSystem.Pk> {
   List<ProjectAppSystem> findByProjectId(Long projectId);

   List<ProjectAppSystem> findByAppSystemIdIn(Collection<Long> appSystemIds);

   void deleteByProjectId(Long projectId);
}
