package com.vuln.platform.repository;

import com.vuln.platform.domain.NotificationEvent;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationEventRepository extends JpaRepository<NotificationEvent, String> {
   List<NotificationEvent> findAllByOrderBySortOrderAscCodeAsc();
}
