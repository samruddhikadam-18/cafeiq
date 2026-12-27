package com.cafeiq.repository;

import com.cafeiq.model.MenuCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface MenuCategoryRepository extends JpaRepository<MenuCategory, Long> {
    List<MenuCategory> findAllByOrderByDisplayOrderAsc();
    Optional<MenuCategory> findByName(String name);
}
