package com.cafeiq;

import com.cafeiq.model.*;
import com.cafeiq.repository.CafeTableRepository;
import com.cafeiq.repository.MenuItemRepository;
import com.cafeiq.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class CafeIqApplicationTests {

    @Autowired VisitService visitService;
    @Autowired CafeTableRepository tableRepo;
    @Autowired MenuItemRepository menuRepo;
    @Autowired OrderService orderService;
    @Autowired KitchenService kitchenService;
    @Autowired PaymentService paymentService;
    @Autowired FeedbackService feedbackService;
    @Autowired AnalyticsService analyticsService;

    @Test
    @SuppressWarnings("unchecked")
    void ramSelfServiceAndShamAssistedJourneysWorkEndToEnd() {
        List<CafeTable> available = tableRepo.findByStatusOrderByTableCodeAsc(TableStatus.AVAILABLE);
        assertFalse(available.isEmpty());
        CafeTable ramTable = available.get(0);
        CafeTable shamTable = available.get(1);

        // RAM Check-in + QR redeem
        Map<String, Object> ramCheckIn = visitService.checkIn("RAM Family", "+91-9876543210", 4, JourneyType.SELF_SERVICE, null, "Test");
        Visit ramVisit = (Visit) ramCheckIn.get("visit");
        Map<String, Object> qr = (Map<String, Object>) ramCheckIn.get("qrToken");
        assertNotNull(qr.get("token"));

        Map<String, Object> session = visitService.redeemQrToken((String) qr.get("token"));
        assertNotNull(session.get("sessionToken"));

        // Single-use QR cannot be redeemed twice
        assertThrows(IllegalStateException.class, () -> visitService.redeemQrToken((String) qr.get("token")));

        // Atomic table assignment
        visitService.assignTable(ramVisit.getId(), ramTable.getId());

        // SHAM Check-in with table assigned directly
        Map<String, Object> shamCheckIn = visitService.checkIn("SHAM Family", "+91-9123456789", 3, JourneyType.ASSISTED, shamTable.getId(), null);
        Visit shamVisit = (Visit) shamCheckIn.get("visit");
        // Same table cannot be assigned twice
        assertThrows(IllegalStateException.class, () -> visitService.assignTable(shamVisit.getId(), ramTable.getId()));

        MenuItem sandwich = menuRepo.findByActiveTrueOrderByIdAsc().stream()
                .filter(m -> m.getName().contains("Cheese Sandwich")).findFirst().orElseThrow();

        // RAM places order
        Order ramOrder = orderService.placeOrder(ramVisit.getId(), OrderSource.CUSTOMER_SELF_SERVICE,
                List.of(new OrderService.OrderItemInput(sandwich.getId(), 2, null)),
                "test-ram-order-1", null, null);
        assertEquals(OrderStatus.CONFIRMED, ramOrder.getStatus());

        // Idempotent duplicate submission returns same order
        Order dup = orderService.placeOrder(ramVisit.getId(), OrderSource.CUSTOMER_SELF_SERVICE,
                List.of(new OrderService.OrderItemInput(sandwich.getId(), 2, null)),
                "test-ram-order-1", null, null);
        assertEquals(ramOrder.getId(), dup.getId());

        // Kitchen lifecycle -> PREPARING -> READY (auto-assigns waiter) -> SERVED
        KitchenTicket ticket = kitchenService.getQueue().stream()
                .filter(t -> t.getOrder().getId().equals(ramOrder.getId())).findFirst().orElseThrow();
        kitchenService.updateStatus(ticket.getId(), OrderStatus.PREPARING, null, false);
        KitchenTicket ready = kitchenService.updateStatus(ticket.getId(), OrderStatus.READY, null, false);
        assertNotNull(ready.getAssignedWaiter());
        kitchenService.updateStatus(ticket.getId(), OrderStatus.SERVED, null, false);

        // Payment & checkout
        Payment payment = paymentService.initiatePayment(ramVisit.getId(), PaymentMethod.ONLINE_UPI, "test-ram-pay-1", null);
        paymentService.verifyPayment(payment.getId(), null, null);
        Map<String, Object> receipt = paymentService.checkoutVisit(ramVisit.getId());
        assertEquals("CLOSED", receipt.get("status"));

        // Feedback
        Feedback fb = feedbackService.submit(ramVisit.getId(), 5, "Great service and delicious food!", FeedbackSource.CUSTOMER_APP, null);
        assertEquals(Sentiment.POSITIVE, fb.getSentiment());

        // Analytics grounded in DB
        Map<String, Object> summary = analyticsService.getSummary();
        assertTrue(((Number) summary.get("totalOrders")).intValue() >= 2);
    }
}
