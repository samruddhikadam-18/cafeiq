package com.cafeiq.repository;

import com.cafeiq.model.RecipeItem;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RecipeItemRepository extends JpaRepository<RecipeItem, Long> {
    List<RecipeItem> findByMenuItemId(Long menuItemId);
    void deleteByMenuItemId(Long menuItemId);
}
