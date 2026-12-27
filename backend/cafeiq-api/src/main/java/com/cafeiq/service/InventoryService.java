package com.cafeiq.service;

import com.cafeiq.model.*;
import com.cafeiq.repository.IngredientRepository;
import com.cafeiq.repository.RecipeItemRepository;
import com.cafeiq.repository.StockReservationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Service
public class InventoryService {
    private final IngredientRepository ingredientRepo;
    private final RecipeItemRepository recipeRepo;
    private final StockReservationRepository reservationRepo;
    private final EventService eventService;

    public InventoryService(
            IngredientRepository ingredientRepo,
            RecipeItemRepository recipeRepo,
            StockReservationRepository reservationRepo,
            EventService eventService) {
        this.ingredientRepo = ingredientRepo;
        this.recipeRepo = recipeRepo;
        this.reservationRepo = reservationRepo;
        this.eventService = eventService;
    }

    public List<Ingredient> listAll() {
        return ingredientRepo.findAllByOrderByNameAsc();
    }

    public List<Ingredient> listLowStock() {
        return ingredientRepo.findAllByOrderByNameAsc().stream()
                .filter(i -> i.getAvailableQuantity().compareTo(i.getLowStockThreshold()) <= 0)
                .toList();
    }

    @Transactional
    public Ingredient restock(Long ingredientId, BigDecimal deltaQuantity) {
        Ingredient ing = ingredientRepo.findByIdForUpdate(ingredientId)
                .orElseThrow(() -> new NoSuchElementException("Ingredient not found: " + ingredientId));
        BigDecimal next = ing.getStockQuantity().add(deltaQuantity);
        if (next.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Stock quantity cannot be negative.");
        }
        ing.setStockQuantity(next);
        return ingredientRepo.save(ing);
    }

    @Transactional
    public Ingredient createIngredient(String name, String unit, BigDecimal stockQuantity,
                                       BigDecimal lowStockThreshold, BigDecimal unitCost) {
        Ingredient ing = new Ingredient(name.trim(), unit.trim(), stockQuantity, lowStockThreshold, unitCost);
        return ingredientRepo.save(ing);
    }

    public boolean isMenuItemAvailable(Long menuItemId) {
        List<RecipeItem> recipes = recipeRepo.findByMenuItemId(menuItemId);
        if (recipes.isEmpty()) return true;
        for (RecipeItem r : recipes) {
            if (r.getIngredient().getAvailableQuantity().compareTo(r.getQuantityRequired()) < 0) {
                return false;
            }
        }
        return true;
    }

    public int maxServingsAvailable(Long menuItemId) {
        List<RecipeItem> recipes = recipeRepo.findByMenuItemId(menuItemId);
        if (recipes.isEmpty()) return 99;
        int min = Integer.MAX_VALUE;
        for (RecipeItem r : recipes) {
            if (r.getQuantityRequired().compareTo(BigDecimal.ZERO) <= 0) continue;
            int servings = r.getIngredient().getAvailableQuantity()
                    .divideToIntegralValue(r.getQuantityRequired()).intValue();
            min = Math.min(min, Math.max(0, servings));
        }
        return min == Integer.MAX_VALUE ? 99 : min;
    }

    @Transactional
    public void reserveForOrder(Order order) {
        Map<Long, BigDecimal> requiredByIngredient = new TreeMap<>();
        for (OrderItem item : order.getItems()) {
            List<RecipeItem> recipes = recipeRepo.findByMenuItemId(item.getMenuItem().getId());
            for (RecipeItem r : recipes) {
                BigDecimal needed = r.getQuantityRequired().multiply(BigDecimal.valueOf(item.getQuantity()));
                requiredByIngredient.merge(r.getIngredient().getId(), needed, BigDecimal::add);
            }
        }

        // Lock in deterministic ID order to avoid deadlocks
        for (Map.Entry<Long, BigDecimal> entry : requiredByIngredient.entrySet()) {
            Ingredient ing = ingredientRepo.findByIdForUpdate(entry.getKey())
                    .orElseThrow(() -> new NoSuchElementException("Ingredient not found: " + entry.getKey()));
            BigDecimal needed = entry.getValue();
            if (ing.getAvailableQuantity().compareTo(needed) < 0) {
                throw new IllegalStateException("Insufficient stock for ingredient: " + ing.getName()
                        + " (available: " + ing.getAvailableQuantity() + " " + ing.getUnit()
                        + ", required: " + needed + " " + ing.getUnit() + ")");
            }
            ing.setReservedQuantity(ing.getReservedQuantity().add(needed));
            ingredientRepo.save(ing);
            reservationRepo.save(new StockReservation(order, ing, needed));
        }

        if (!requiredByIngredient.isEmpty()) {
            eventService.recordEvent("InventoryReserved", "Order", String.valueOf(order.getId()),
                    Map.of("orderId", order.getId(), "orderCode", order.getOrderCode(), "ingredientCount", requiredByIngredient.size()));
        }
    }

    @Transactional
    public void consumeForOrder(Long orderId) {
        List<StockReservation> reservations = reservationRepo.findByOrderId(orderId);
        for (StockReservation res : reservations) {
            if (res.getStatus() != ReservationStatus.RESERVED) continue;
            Ingredient ing = ingredientRepo.findByIdForUpdate(res.getIngredient().getId())
                    .orElseThrow(() -> new NoSuchElementException("Ingredient not found"));
            ing.setStockQuantity(ing.getStockQuantity().subtract(res.getQuantity()).max(BigDecimal.ZERO));
            ing.setReservedQuantity(ing.getReservedQuantity().subtract(res.getQuantity()).max(BigDecimal.ZERO));
            ingredientRepo.save(ing);

            res.setStatus(ReservationStatus.CONSUMED);
            res.setUpdatedAt(Instant.now());
            reservationRepo.save(res);

            if (ing.getAvailableQuantity().compareTo(ing.getLowStockThreshold()) <= 0) {
                eventService.recordEvent("LowStockAlert", "Ingredient", String.valueOf(ing.getId()),
                        Map.of(
                                "ingredientId", ing.getId(),
                                "name", ing.getName(),
                                "available", ing.getAvailableQuantity(),
                                "threshold", ing.getLowStockThreshold(),
                                "unit", ing.getUnit()
                        ));
            }
        }
    }

    @Transactional
    public void releaseForOrder(Long orderId) {
        List<StockReservation> reservations = reservationRepo.findByOrderId(orderId);
        for (StockReservation res : reservations) {
            if (res.getStatus() != ReservationStatus.RESERVED) continue;
            Ingredient ing = ingredientRepo.findByIdForUpdate(res.getIngredient().getId())
                    .orElseThrow(() -> new NoSuchElementException("Ingredient not found"));
            ing.setReservedQuantity(ing.getReservedQuantity().subtract(res.getQuantity()).max(BigDecimal.ZERO));
            ingredientRepo.save(ing);

            res.setStatus(ReservationStatus.RELEASED);
            res.setUpdatedAt(Instant.now());
            reservationRepo.save(res);
        }
    }
}
