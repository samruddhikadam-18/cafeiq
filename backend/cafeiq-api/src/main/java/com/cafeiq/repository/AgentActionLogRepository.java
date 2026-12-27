package com.cafeiq.repository;

import com.cafeiq.model.AgentActionLog;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AgentActionLogRepository extends JpaRepository<AgentActionLog, Long> {
    List<AgentActionLog> findTop100ByOrderByCreatedAtDesc();
}
