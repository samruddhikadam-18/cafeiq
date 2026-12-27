package com.cafeiq.repository;

import com.cafeiq.model.Visit;
import com.cafeiq.model.VisitStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface VisitRepository extends JpaRepository<Visit, Long> {
    Optional<Visit> findByVisitCode(String visitCode);
    List<Visit> findAllByOrderByCheckedInAtDesc();
    List<Visit> findByStatusNotOrderByCheckedInAtDesc(VisitStatus status);
}
