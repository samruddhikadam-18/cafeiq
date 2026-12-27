package com.cafeiq.controller;

import com.cafeiq.model.MenuCategory;
import com.cafeiq.model.MenuItem;
import com.cafeiq.model.RecipeItem;
import com.cafeiq.service.MenuService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/menu")
public class MenuController {
    private final MenuService menuService;

    public MenuController(MenuService menuService) {
        this.menuService = menuService;
    }

    public record CreateMenuItemRequest(String name, String description, BigDecimal price,
                                        Long categoryId, String imageUrl, String dietaryTags,
                                        String allergens, Integer prepTimeMinutes, Integer spicyLevel) {}
    public record UpdateMenuItemRequest(String name, String description, BigDecimal price,
                                        Boolean active, String dietaryTags, Integer spicyLevel) {}

    @GetMapping("/categories")
    public List<MenuCategory> categories() {
        return menuService.listCategories();
    }

    @GetMapping
    public List<Map<String, Object>> menu(@RequestParam(defaultValue = "false") boolean includeInactive) {
        return menuService.listMenuWithAvailability(includeInactive);
    }

    @PostMapping("/items")
    @ResponseStatus(HttpStatus.CREATED)
    public MenuItem createItem(@RequestBody CreateMenuItemRequest req) {
        return menuService.createItem(
                req.name(), req.description(), req.price(), req.categoryId(),
                req.imageUrl(), req.dietaryTags(), req.allergens(),
                req.prepTimeMinutes() != null ? req.prepTimeMinutes() : 10,
                req.spicyLevel() != null ? req.spicyLevel() : 0
        );
    }

    @PatchMapping("/items/{itemId}")
    public MenuItem updateItem(@PathVariable Long itemId, @RequestBody UpdateMenuItemRequest req) {
        return menuService.updateItem(itemId, req.name(), req.description(), req.price(),
                req.active(), req.dietaryTags(), req.spicyLevel());
    }

    @PutMapping("/items/{itemId}/recipe")
    public List<RecipeItem> setRecipe(@PathVariable Long itemId, @RequestBody List<Map<String, Object>> entries) {
        return menuService.setRecipe(itemId, entries);
    }
}
