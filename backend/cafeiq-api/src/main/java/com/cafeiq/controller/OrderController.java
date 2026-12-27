package com.cafeiq.controller;

import com.cafeiq.model.Order;
import com.cafeiq.model.OrderSource;
import com.cafeiq.service.OrderService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class OrderController {
    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    public record PlaceOrderRequest(Long visitId, OrderSource source,
                                    List<OrderService.OrderItemInput> items,
                                    String idempotencyKey, String specialInstructions) {}

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public Order placeOrder(@RequestBody PlaceOrderRequest req, HttpServletRequest httpReq) {
        Long staffUserId = (Long) httpReq.getAttribute("staffUserId");
        return orderService.placeOrder(req.visitId(), req.source(), req.items(),
                req.idempotencyKey(), req.specialInstructions(), staffUserId);
    }

    @GetMapping("/orders")
    public List<Order> listAll() {
        return orderService.listAll();
    }

    @GetMapping("/orders/{orderId}")
    public Order getOrder(@PathVariable Long orderId) {
        return orderService.getById(orderId);
    }

    @GetMapping("/visits/{visitId}/orders")
    public List<Order> listByVisit(@PathVariable Long visitId) {
        return orderService.listByVisit(visitId);
    }

    @PostMapping("/orders/{orderId}/cancel")
    public Order cancelOrder(@PathVariable Long orderId) {
        return orderService.cancelOrder(orderId);
    }
}
