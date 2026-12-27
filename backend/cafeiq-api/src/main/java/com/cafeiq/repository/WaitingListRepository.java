package com.cafeiq.repository;

import com.cafeiq.model.WaitingListEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface WaitingListRepository extends JpaRepository<WaitingListEntry, Long> {
    List<WaitingListEntry> findByStatusOrderByCreatedAtAsc(String status);
}
