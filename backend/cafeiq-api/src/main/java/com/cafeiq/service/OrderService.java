package com.cafeiq.service;

import com.cafeiq.model.*;
import com.cafeiq.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;

@Service
public class OrderService {
    private final OrderRepository orderRepo;
    private final VisitRepository visitRepo;
    private final MenuItemRepository menuItemRepo;
    private final UserRepository userRepo;
    private final KitchenTicketRepository ticketRepo;
    private final InventoryService inventoryService;
    private final EventService eventService;
    private final BigDecimal taxRate;
    private final SecureRandom random = new SecureRandom();

    public OrderService(
            OrderRepository orderRepo,
            VisitRepository visitRepo,
            MenuItemRepository menuItemRepo,
            UserRepository userRepo,
            KitchenTicketRepository ticketRepo,
            InventoryService inventoryService,
            EventService eventService,
            @Value("${cafeiq.payment.tax-rate:0.05}") BigDecimal taxRate) {
        this.orderRepo = orderRepo;
        this.visitRepo = visitRepo;
        this.menuItemRepo = menuItemRepo;
        this.userRepo = userRepo;
        this.ticketRepo = ticketRepo;
        this.inventoryService = inventoryService;
        this.eventService = eventService;
        this.taxRate = taxRate;
    }

    public record OrderItemInput(Long menuItemId, int quantity, String notes) {}

    @Transactional
    public Order placeOrder(Long visitId, OrderSource source, List<OrderItemInput> itemInputs,
                            String idempotencyKey, String specialInstructions, Long placedByUserId) {
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Optional<Order> existing = orderRepo.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) return existing.get();
        }
        if (itemInputs == null || itemInputs.isEmpty()) {
            throw new IllegalArgumentException("Order must contain at least one item.");
        }

        Visit visit = visitRepo.findById(visitId)
                .orElseThrow(() -> new NoSuchElementException("Visit not found: " + visitId));
        if (visit.getStatus() == VisitStatus.CLOSED) {
            throw new IllegalStateException("Cannot place order for a closed visit.");
        }

        Order order = new Order();
        order.setOrderCode("ORD-" + (10000 + random.nextInt(90000)));
        order.setVisit(visit);
        order.setSource(source != null ? source : OrderSource.CUSTOMER_SELF_SERVICE);
        order.setStatus(OrderStatus.CONFIRMED);
        order.setIdempotencyKey(idempotencyKey != null && !idempotencyKey.isBlank() ? idempotencyKey : null);
        order.setSpecialInstructions(specialInstructions);
        if (placedByUserId != null) {
            userRepo.findById(placedByUserId).ifPresent(order::setPlacedBy);
        }

        BigDecimal subtotal = BigDecimal.ZERO;
        int maxPrep = 5;
        for (OrderItemInput input : itemInputs) {
            if (input.quantity() <= 0) {
                throw new IllegalArgumentException("Quantity must be greater than zero.");
            }
            MenuItem mi = menuItemRepo.findById(input.menuItemId())
                    .orElseThrow(() -> new NoSuchElementException("Menu item not found: " + input.menuItemId()));
            if (!mi.isActive()) {
                throw new IllegalStateException("Menu item is currently unavailable: " + mi.getName());
            }
            OrderItem oi = new OrderItem();
            oi.setOrder(order);
            oi.setMenuItem(mi);
            oi.setMenuItemName(mi.getName());
            oi.setQuantity(input.quantity());
            oi.setUnitPrice(mi.getPrice());
            BigDecimal line = mi.getPrice().multiply(BigDecimal.valueOf(input.quantity()));
            oi.setLineTotal(line);
            oi.setNotes(input.notes());
            order.getItems().add(oi);
            subtotal = subtotal.add(line);
            maxPrep = Math.max(maxPrep, mi.getPrepTimeMinutes());
        }

        BigDecimal tax = subtotal.multiply(taxRate).setScale(2, RoundingMode.HALF_UP);
        order.setSubtotal(subtotal.setScale(2, RoundingMode.HALF_UP));
        order.setTaxAmount(tax);
        order.setTotalAmount(subtotal.add(tax).setScale(2, RoundingMode.HALF_UP));

        Order saved = orderRepo.save(order);

        // Atomic inventory reservation
        inventoryService.reserveForOrder(saved);

        // Update visit state
        if (visit.getStatus() == VisitStatus.CHECKED_IN || visit.getStatus() == VisitStatus.SEATED) {
            visit.setStatus(VisitStatus.ACTIVE_ORDERING);
            visitRepo.save(visit);
        }

        // Create Kitchen Order Ticket (KOT)
        KitchenTicket ticket = new KitchenTicket();
        ticket.setTicketCode("KOT-" + (1000 + random.nextInt(9000)));
        ticket.setOrder(saved);
        ticket.setVisit(visit);
        ticket.setTableCode(visit.getTable() != null ? visit.getTable().getTableCode() : "TBD");
        ticket.setStatus(OrderStatus.CONFIRMED);
        ticket.setEstimatedMinutes(maxPrep);
        ticketRepo.save(ticket);

        eventService.recordEvent("OrderConfirmed", "Order", String.valueOf(saved.getId()),
                Map.of(
                        "orderId", saved.getId(),
                        "orderCode", saved.getOrderCode(),
                        "visitId", visit.getId(),
                        "visitCode", visit.getVisitCode(),
                        "tableCode", ticket.getTableCode(),
                        "totalAmount", saved.getTotalAmount(),
                        "source", saved.getSource().name()
                ));
        return saved;
    }

    @Transactional
    public Order cancelOrder(Long orderId) {
        Order order = orderRepo.findById(orderId)
                .orElseThrow(() -> new NoSuchElementException("Order not found: " + orderId));
        if (order.getStatus() != OrderStatus.CONFIRMED) {
            throw new IllegalStateException("Only CONFIRMED orders can be cancelled (current: " + order.getStatus() + ").");
        }
        order.setStatus(OrderStatus.CANCELLED);
        order.setUpdatedAt(Instant.now());
        Order saved = orderRepo.save(order);

        inventoryService.releaseForOrder(orderId);

        ticketRepo.findByOrderId(orderId).ifPresent(t -> {
            t.setStatus(OrderStatus.CANCELLED);
            ticketRepo.save(t);
        });

        eventService.recordEvent("OrderCancelled", "Order", String.valueOf(saved.getId()),
                Map.of("orderId", saved.getId(), "orderCode", saved.getOrderCode()));
        return saved;
    }

    public Order getById(Long orderId) {
        return orderRepo.findById(orderId)
                .orElseThrow(() -> new NoSuchElementException("Order not found: " + orderId));
    }

    public List<Order> listByVisit(Long visitId) {
        return orderRepo.findByVisitIdOrderByCreatedAtAsc(visitId);
    }

    public List<Order> listAll() {
        return orderRepo.findAllByOrderByCreatedAtDesc();
    }
}
