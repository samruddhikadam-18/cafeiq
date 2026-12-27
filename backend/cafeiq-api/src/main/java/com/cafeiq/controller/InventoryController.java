package com.cafeiq.controller;

import com.cafeiq.model.Ingredient;
import com.cafeiq.service.InventoryService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/inventory")
public class InventoryController {
    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    public record RestockRequest(BigDecimal quantity) {}
    public record CreateIngredientRequest(String name, String unit, BigDecimal stockQuantity,
                                          BigDecimal lowStockThreshold, BigDecimal unitCost) {}

    @GetMapping
    public List<Ingredient> listAll() {
        return inventoryService.listAll();
    }

    @GetMapping("/low-stock")
    public List<Ingredient> lowStock() {
        return inventoryService.listLowStock();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Ingredient create(@RequestBody CreateIngredientRequest req) {
        return inventoryService.createIngredient(
                req.name(), req.unit(),
                req.stockQuantity() != null ? req.stockQuantity() : BigDecimal.ZERO,
                req.lowStockThreshold() != null ? req.lowStockThreshold() : BigDecimal.TEN,
                req.unitCost() != null ? req.unitCost() : BigDecimal.ZERO
        );
    }

    @PostMapping("/{ingredientId}/restock")
    public Ingredient restock(@PathVariable Long ingredientId, @RequestBody RestockRequest req) {
        return inventoryService.restock(ingredientId, req.quantity());
    }
}
