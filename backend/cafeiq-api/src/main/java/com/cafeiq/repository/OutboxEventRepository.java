package com.cafeiq.repository;

import com.cafeiq.model.OutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {
    List<OutboxEvent> findByStatusOrderByIdAsc(String status);
    List<OutboxEvent> findByIdGreaterThanOrderByIdAsc(Long id);
    List<OutboxEvent> findTop50ByOrderByIdDesc();
}
