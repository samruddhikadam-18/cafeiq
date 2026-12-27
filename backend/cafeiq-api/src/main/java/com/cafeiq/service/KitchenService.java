package com.cafeiq.service;

import com.cafeiq.model.*;
import com.cafeiq.repository.KitchenTicketRepository;
import com.cafeiq.repository.OrderRepository;
import com.cafeiq.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@Service
public class KitchenService {
    private final KitchenTicketRepository ticketRepo;
    private final OrderRepository orderRepo;
    private final UserRepository userRepo;
    private final InventoryService inventoryService;
    private final EventService eventService;

    public KitchenService(
            KitchenTicketRepository ticketRepo,
            OrderRepository orderRepo,
            UserRepository userRepo,
            InventoryService inventoryService,
            EventService eventService) {
        this.ticketRepo = ticketRepo;
        this.orderRepo = orderRepo;
        this.userRepo = userRepo;
        this.inventoryService = inventoryService;
        this.eventService = eventService;
    }

    public List<KitchenTicket> getQueue() {
        return ticketRepo.findAllByOrderByCreatedAtAsc();
    }

    public List<KitchenTicket> getActiveQueue() {
        return ticketRepo.findByStatusInOrderByCreatedAtAsc(
                List.of(OrderStatus.CONFIRMED, OrderStatus.PREPARING, OrderStatus.READY));
    }

    public List<KitchenTicket> getWaiterTasks(Long waiterId) {
        return ticketRepo.findByAssignedWaiterIdOrderByCreatedAtDesc(waiterId);
    }

    @Transactional
    public KitchenTicket updateStatus(Long ticketId, OrderStatus nextStatus, Long actorUserId, Boolean delayed) {
        KitchenTicket ticket = ticketRepo.findById(ticketId)
                .orElseThrow(() -> new NoSuchElementException("Kitchen ticket not found: " + ticketId));

        if (delayed != null) {
            ticket.setDelayed(delayed);
        }

        Order order = ticket.getOrder();
        OrderStatus current = ticket.getStatus();

        if (nextStatus != null && nextStatus != current) {
            validateTransition(current, nextStatus);
            ticket.setStatus(nextStatus);
            order.setStatus(nextStatus);
            order.setUpdatedAt(Instant.now());

            if (nextStatus == OrderStatus.PREPARING) {
                ticket.setStartedAt(Instant.now());
                if (actorUserId != null) {
                    userRepo.findById(actorUserId).ifPresent(ticket::setAssignedChef);
                }
                inventoryService.consumeForOrder(order.getId());
                eventService.recordEvent("PreparationStarted", "KitchenTicket", String.valueOf(ticket.getId()),
                        Map.of("ticketId", ticket.getId(), "orderCode", order.getOrderCode(), "visitId", ticket.getVisit().getId()));
            } else if (nextStatus == OrderStatus.READY) {
                ticket.setReadyAt(Instant.now());
                // Workload-based waiter auto-assignment
                List<User> waiters = userRepo.findByRoleAndAvailableTrueOrderByActiveDeliveriesAsc(Role.WAITER);
                if (!waiters.isEmpty()) {
                    User chosen = waiters.get(0);
                    chosen.setActiveDeliveries(chosen.getActiveDeliveries() + 1);
                    userRepo.save(chosen);
                    ticket.setAssignedWaiter(chosen);
                    eventService.recordEvent("WaiterAssigned", "KitchenTicket", String.valueOf(ticket.getId()),
                            Map.of(
                                    "ticketId", ticket.getId(),
                                    "orderCode", order.getOrderCode(),
                                    "waiterId", chosen.getId(),
                                    "waiterName", chosen.getFullName(),
                                    "tableCode", ticket.getTableCode() != null ? ticket.getTableCode() : "TBD"
                            ));
                }
                eventService.recordEvent("OrderReady", "KitchenTicket", String.valueOf(ticket.getId()),
                        Map.of("ticketId", ticket.getId(), "orderCode", order.getOrderCode(), "visitId", ticket.getVisit().getId()));
            } else if (nextStatus == OrderStatus.SERVED) {
                ticket.setServedAt(Instant.now());
                if (ticket.getAssignedWaiter() != null) {
                    User w = ticket.getAssignedWaiter();
                    w.setActiveDeliveries(Math.max(0, w.getActiveDeliveries() - 1));
                    userRepo.save(w);
                }
                eventService.recordEvent("OrderServed", "KitchenTicket", String.valueOf(ticket.getId()),
                        Map.of("ticketId", ticket.getId(), "orderCode", order.getOrderCode(), "visitId", ticket.getVisit().getId()));
            }
            orderRepo.save(order);
        }

        return ticketRepo.save(ticket);
    }

    private void validateTransition(OrderStatus from, OrderStatus to) {
        boolean valid = (from == OrderStatus.CONFIRMED && to == OrderStatus.PREPARING)
                || (from == OrderStatus.PREPARING && to == OrderStatus.READY)
                || (from == OrderStatus.READY && to == OrderStatus.SERVED)
                || (from == OrderStatus.CONFIRMED && to == OrderStatus.CANCELLED);
        if (!valid) {
            throw new IllegalStateException("Invalid order status transition: " + from + " -> " + to);
        }
    }
}
