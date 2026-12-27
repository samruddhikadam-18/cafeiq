package com.cafeiq.controller;

import com.cafeiq.model.KitchenTicket;
import com.cafeiq.model.Role;
import com.cafeiq.model.User;
import com.cafeiq.repository.UserRepository;
import com.cafeiq.service.KitchenService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/staff")
public class StaffController {
    private final UserRepository userRepo;
    private final KitchenService kitchenService;

    public StaffController(UserRepository userRepo, KitchenService kitchenService) {
        this.userRepo = userRepo;
        this.kitchenService = kitchenService;
    }

    @GetMapping
    public List<User> listAll(@RequestParam(required = false) Role role) {
        return role != null ? userRepo.findByRole(role) : userRepo.findAll();
    }

    @GetMapping("/waiters/available")
    public List<User> availableWaiters() {
        return userRepo.findByRoleAndAvailableTrueOrderByActiveDeliveriesAsc(Role.WAITER);
    }

    @GetMapping("/waiters/{waiterId}/tasks")
    public List<KitchenTicket> waiterTasks(@PathVariable Long waiterId) {
        return kitchenService.getWaiterTasks(waiterId);
    }

    @PatchMapping("/{userId}/availability")
    public User setAvailability(@PathVariable Long userId, @RequestBody Map<String, Boolean> body) {
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + userId));
        if (body.containsKey("available")) {
            user.setAvailable(Boolean.TRUE.equals(body.get("available")));
        }
        return userRepo.save(user);
    }
}
