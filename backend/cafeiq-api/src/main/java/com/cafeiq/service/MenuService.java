package com.cafeiq.service;

import com.cafeiq.model.Ingredient;
import com.cafeiq.model.MenuCategory;
import com.cafeiq.model.MenuItem;
import com.cafeiq.model.RecipeItem;
import com.cafeiq.repository.IngredientRepository;
import com.cafeiq.repository.MenuCategoryRepository;
import com.cafeiq.repository.MenuItemRepository;
import com.cafeiq.repository.RecipeItemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
public class MenuService {
    private final MenuCategoryRepository categoryRepo;
    private final MenuItemRepository itemRepo;
    private final RecipeItemRepository recipeRepo;
    private final IngredientRepository ingredientRepo;
    private final InventoryService inventoryService;

    public MenuService(
            MenuCategoryRepository categoryRepo,
            MenuItemRepository itemRepo,
            RecipeItemRepository recipeRepo,
            IngredientRepository ingredientRepo,
            InventoryService inventoryService) {
        this.categoryRepo = categoryRepo;
        this.itemRepo = itemRepo;
        this.recipeRepo = recipeRepo;
        this.ingredientRepo = ingredientRepo;
        this.inventoryService = inventoryService;
    }

    public List<MenuCategory> listCategories() {
        return categoryRepo.findAllByOrderByDisplayOrderAsc();
    }

    public List<Map<String, Object>> listMenuWithAvailability(boolean includeInactive) {
        List<MenuItem> items = includeInactive ? itemRepo.findAllByOrderByIdAsc() : itemRepo.findByActiveTrueOrderByIdAsc();
        List<Map<String, Object>> result = new ArrayList<>();
        for (MenuItem item : items) {
            List<RecipeItem> recipes = recipeRepo.findByMenuItemId(item.getId());
            int maxServings = inventoryService.maxServingsAvailable(item.getId());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", item.getId());
            row.put("name", item.getName());
            row.put("description", item.getDescription());
            row.put("price", item.getPrice());
            row.put("category", item.getCategory() != null ? item.getCategory().getName() : "Uncategorized");
            row.put("categoryId", item.getCategory() != null ? item.getCategory().getId() : null);
            row.put("imageUrl", item.getImageUrl());
            row.put("dietaryTags", item.getDietaryTags());
            row.put("allergens", item.getAllergens());
            row.put("prepTimeMinutes", item.getPrepTimeMinutes());
            row.put("spicyLevel", item.getSpicyLevel());
            row.put("active", item.isActive());
            row.put("available", item.isActive() && maxServings > 0);
            row.put("maxServings", maxServings);
            row.put("recipes", recipes.stream().map(r -> Map.of(
                    "ingredientId", r.getIngredient().getId(),
                    "ingredientName", r.getIngredient().getName(),
                    "quantityRequired", r.getQuantityRequired(),
                    "unit", r.getIngredient().getUnit()
            )).toList());
            result.add(row);
        }
        return result;
    }

    @Transactional
    public MenuItem createItem(String name, String description, BigDecimal price, Long categoryId,
                               String imageUrl, String dietaryTags, String allergens,
                               int prepTimeMinutes, int spicyLevel) {
        MenuItem item = new MenuItem();
        item.setName(name.trim());
        item.setDescription(description);
        item.setPrice(price);
        if (categoryId != null) {
            categoryRepo.findById(categoryId).ifPresent(item::setCategory);
        }
        item.setImageUrl(imageUrl);
        item.setDietaryTags(dietaryTags);
        item.setAllergens(allergens);
        item.setPrepTimeMinutes(prepTimeMinutes > 0 ? prepTimeMinutes : 10);
        item.setSpicyLevel(Math.max(0, Math.min(3, spicyLevel)));
        item.setActive(true);
        return itemRepo.save(item);
    }

    @Transactional
    public MenuItem updateItem(Long itemId, String name, String description, BigDecimal price,
                               Boolean active, String dietaryTags, Integer spicyLevel) {
        MenuItem item = itemRepo.findById(itemId)
                .orElseThrow(() -> new NoSuchElementException("Menu item not found: " + itemId));
        if (name != null) item.setName(name.trim());
        if (description != null) item.setDescription(description);
        if (price != null) item.setPrice(price);
        if (active != null) item.setActive(active);
        if (dietaryTags != null) item.setDietaryTags(dietaryTags);
        if (spicyLevel != null) item.setSpicyLevel(Math.max(0, Math.min(3, spicyLevel)));
        return itemRepo.save(item);
    }

    @Transactional
    public List<RecipeItem> setRecipe(Long menuItemId, List<Map<String, Object>> entries) {
        MenuItem item = itemRepo.findById(menuItemId)
                .orElseThrow(() -> new NoSuchElementException("Menu item not found: " + menuItemId));
        recipeRepo.deleteByMenuItemId(menuItemId);
        List<RecipeItem> saved = new ArrayList<>();
        for (Map<String, Object> e : entries) {
            Long ingId = ((Number) e.get("ingredientId")).longValue();
            BigDecimal qty = new BigDecimal(String.valueOf(e.get("quantityRequired")));
            Ingredient ing = ingredientRepo.findById(ingId)
                    .orElseThrow(() -> new NoSuchElementException("Ingredient not found: " + ingId));
            saved.add(recipeRepo.save(new RecipeItem(item, ing, qty)));
        }
        return saved;
    }
}
