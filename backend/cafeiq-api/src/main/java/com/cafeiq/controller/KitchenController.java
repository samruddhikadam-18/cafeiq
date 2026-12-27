package com.cafeiq.controller;

import com.cafeiq.model.KitchenTicket;
import com.cafeiq.model.OrderStatus;
import com.cafeiq.service.KitchenService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/kitchen")
public class KitchenController {
    private final KitchenService kitchenService;

    public KitchenController(KitchenService kitchenService) {
        this.kitchenService = kitchenService;
    }

    public record StatusUpdateRequest(OrderStatus status, Boolean delayed) {}

    @GetMapping("/queue")
    public List<KitchenTicket> queue(@RequestParam(defaultValue = "false") boolean activeOnly) {
        return activeOnly ? kitchenService.getActiveQueue() : kitchenService.getQueue();
    }

    @PatchMapping("/tickets/{ticketId}/status")
    public KitchenTicket updateStatus(@PathVariable Long ticketId, @RequestBody StatusUpdateRequest req,
                                      HttpServletRequest httpReq) {
        Long staffUserId = (Long) httpReq.getAttribute("staffUserId");
        return kitchenService.updateStatus(ticketId, req.status(), staffUserId, req.delayed());
    }
}
