package com.cafeiq.service;

import com.cafeiq.model.*;
import com.cafeiq.repository.*;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.*;

@Service
public class AnalyticsService {
    private final OrderRepository orderRepo;
    private final PaymentRepository paymentRepo;
    private final VisitRepository visitRepo;
    private final KitchenTicketRepository ticketRepo;
    private final FeedbackRepository feedbackRepo;
    private final InventoryService inventoryService;
    private final UserRepository userRepo;

    public AnalyticsService(
            OrderRepository orderRepo,
            PaymentRepository paymentRepo,
            VisitRepository visitRepo,
            KitchenTicketRepository ticketRepo,
            FeedbackRepository feedbackRepo,
            InventoryService inventoryService,
            UserRepository userRepo) {
        this.orderRepo = orderRepo;
        this.paymentRepo = paymentRepo;
        this.visitRepo = visitRepo;
        this.ticketRepo = ticketRepo;
        this.feedbackRepo = feedbackRepo;
        this.inventoryService = inventoryService;
        this.userRepo = userRepo;
    }

    public Map<String, Object> getSummary() {
        List<Order> orders = orderRepo.findAllByOrderByCreatedAtDesc().stream()
                .filter(o -> o.getStatus() != OrderStatus.CANCELLED)
                .toList();
        List<Payment> paidPayments = paymentRepo.findAllByOrderByCreatedAtDesc().stream()
                .filter(p -> p.getStatus() == PaymentStatus.PAID)
                .toList();
        List<Visit> visits = visitRepo.findAllByOrderByCheckedInAtDesc();
        List<KitchenTicket> tickets = ticketRepo.findAllByOrderByCreatedAtAsc();
        List<Feedback> feedbacks = feedbackRepo.findAllByOrderByCreatedAtDesc();

        BigDecimal totalRevenue = paidPayments.stream()
                .map(Payment::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal grossOrderValue = orders.stream()
                .map(Order::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        // Popular items
        Map<String, Integer> itemQty = new LinkedHashMap<>();
        Map<String, BigDecimal> itemRev = new LinkedHashMap<>();
        for (Order o : orders) {
            for (OrderItem oi : o.getItems()) {
                itemQty.merge(oi.getMenuItemName(), oi.getQuantity(), Integer::sum);
                itemRev.merge(oi.getMenuItemName(), oi.getLineTotal(), BigDecimal::add);
            }
        }
        List<Map<String, Object>> popularItems = itemQty.entrySet().stream()
                .sorted((a, b) -> Integer.compare(b.getValue(), a.getValue()))
                .limit(8)
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("name", e.getKey());
                    m.put("quantitySold", e.getValue());
                    m.put("revenue", itemRev.getOrDefault(e.getKey(), BigDecimal.ZERO));
                    return m;
                }).toList();

        // Average prep time
        List<Long> prepMinutes = tickets.stream()
                .filter(t -> t.getStartedAt() != null && t.getReadyAt() != null)
                .map(t -> Math.max(1, Duration.between(t.getStartedAt(), t.getReadyAt()).toMinutes()))
                .toList();
        double avgPrep = prepMinutes.isEmpty() ? 0 :
                prepMinutes.stream().mapToLong(Long::longValue).average().orElse(0);

        // Sentiment breakdown
        long pos = feedbacks.stream().filter(f -> f.getSentiment() == Sentiment.POSITIVE).count();
        long neu = feedbacks.stream().filter(f -> f.getSentiment() == Sentiment.NEUTRAL).count();
        long neg = feedbacks.stream().filter(f -> f.getSentiment() == Sentiment.NEGATIVE).count();
        double avgRating = feedbacks.isEmpty() ? 0 :
                feedbacks.stream().mapToInt(Feedback::getRating).average().orElse(0);

        // Waiter workload
        List<Map<String, Object>> waiters = userRepo.findByRole(Role.WAITER).stream()
                .map(w -> Map.<String, Object>of(
                        "id", w.getId(),
                        "name", w.getFullName(),
                        "available", w.isAvailable(),
                        "activeDeliveries", w.getActiveDeliveries()
                )).toList();

        long activeVisits = visits.stream().filter(v -> v.getStatus() != VisitStatus.CLOSED).count();
        long selfServiceCount = visits.stream().filter(v -> v.getJourneyType() == JourneyType.SELF_SERVICE).count();
        long assistedCount = visits.stream().filter(v -> v.getJourneyType() == JourneyType.ASSISTED).count();

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalRevenue", totalRevenue);
        summary.put("grossOrderValue", grossOrderValue);
        summary.put("totalOrders", orders.size());
        summary.put("totalVisits", visits.size());
        summary.put("activeVisits", activeVisits);
        summary.put("journeySplit", Map.of("SELF_SERVICE", selfServiceCount, "ASSISTED", assistedCount));
        summary.put("popularItems", popularItems);
        summary.put("lowStockItems", inventoryService.listLowStock());
        summary.put("avgPrepTimeMinutes", Math.round(avgPrep * 10.0) / 10.0);
        summary.put("delayedTickets", tickets.stream().filter(KitchenTicket::isDelayed).count());
        summary.put("averageRating", Math.round(avgRating * 10.0) / 10.0);
        summary.put("feedbackCount", feedbacks.size());
        summary.put("sentiment", Map.of("POSITIVE", pos, "NEUTRAL", neu, "NEGATIVE", neg));
        summary.put("waiters", waiters);
        return summary;
    }
}
