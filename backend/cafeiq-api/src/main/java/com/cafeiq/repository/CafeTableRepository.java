package com.cafeiq.repository;

import com.cafeiq.model.CafeTable;
import com.cafeiq.model.TableStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CafeTableRepository extends JpaRepository<CafeTable, Long> {
    List<CafeTable> findAllByOrderByTableCodeAsc();
    List<CafeTable> findByStatusOrderByTableCodeAsc(TableStatus status);
    Optional<CafeTable> findByTableCode(String tableCode);
}
