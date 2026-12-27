package com.cafeiq.repository;

import com.cafeiq.model.Role;
import com.cafeiq.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);
    List<User> findByRole(Role role);
    List<User> findByRoleAndAvailableTrueOrderByActiveDeliveriesAsc(Role role);
}
