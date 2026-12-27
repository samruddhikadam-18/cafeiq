package com.cafeiq.service;

import com.cafeiq.model.*;
import com.cafeiq.repository.*;
import com.cafeiq.security.GuestSessionStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;

@Service
public class PaymentService {
    private final PaymentRepository paymentRepo;
    private final OrderRepository orderRepo;
    private final VisitRepository visitRepo;
    private final CafeTableRepository tableRepo;
    private final UserRepository userRepo;
    private final GuestSessionStore guestSessionStore;
    private final EventService eventService;
    private final BigDecimal taxRate;
    private final String webhookSecret;
    private final SecureRandom random = new SecureRandom();

    public PaymentService(
            PaymentRepository paymentRepo,
            OrderRepository orderRepo,
            VisitRepository visitRepo,
            CafeTableRepository tableRepo,
            UserRepository userRepo,
            GuestSessionStore guestSessionStore,
            EventService eventService,
            @Value("${cafeiq.payment.tax-rate:0.05}") BigDecimal taxRate,
            @Value("${cafeiq.payment.webhook-secret:cafeiq-webhook-secret-key}") String webhookSecret) {
        this.paymentRepo = paymentRepo;
        this.orderRepo = orderRepo;
        this.visitRepo = visitRepo;
        this.tableRepo = tableRepo;
        this.userRepo = userRepo;
        this.guestSessionStore = guestSessionStore;
        this.eventService = eventService;
        this.taxRate = taxRate;
        this.webhookSecret = webhookSecret;
    }

    public Map<String, Object> calculateBill(Long visitId) {
        Visit visit = visitRepo.findById(visitId)
                .orElseThrow(() -> new NoSuchElementException("Visit not found: " + visitId));
        List<Order> activeOrders = orderRepo.findByVisitIdOrderByCreatedAtAsc(visitId).stream()
                .filter(o -> o.getStatus() != OrderStatus.CANCELLED)
                .toList();

        BigDecimal subtotal = activeOrders.stream()
                .map(Order::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal tax = subtotal.multiply(taxRate).setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = subtotal.add(tax).setScale(2, RoundingMode.HALF_UP);

        List<Payment> payments = paymentRepo.findByVisitIdOrderByCreatedAtDesc(visitId);
        boolean isPaid = payments.stream().anyMatch(p -> p.getStatus() == PaymentStatus.PAID);

        Map<String, Object> bill = new LinkedHashMap<>();
        bill.put("visitId", visit.getId());
        bill.put("visitCode", visit.getVisitCode());
        bill.put("guestName", visit.getGuestName());
        bill.put("tableCode", visit.getTable() != null ? visit.getTable().getTableCode() : null);
        bill.put("orderCount", activeOrders.size());
        bill.put("orders", activeOrders);
        bill.put("subtotal", subtotal);
        bill.put("taxRate", taxRate);
        bill.put("taxAmount", tax);
        bill.put("totalAmount", total);
        bill.put("paid", isPaid);
        bill.put("payments", payments);
        return bill;
    }

    @Transactional
    public Payment initiatePayment(Long visitId, PaymentMethod method, String idempotencyKey, String notes) {
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Optional<Payment> existing = paymentRepo.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) return existing.get();
        }

        Visit visit = visitRepo.findById(visitId)
                .orElseThrow(() -> new NoSuchElementException("Visit not found: " + visitId));
        Map<String, Object> bill = calculateBill(visitId);
        BigDecimal total = (BigDecimal) bill.get("totalAmount");
        if (total.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("Cannot initiate payment for a zero-amount bill.");
        }
        if (Boolean.TRUE.equals(bill.get("paid"))) {
            throw new IllegalStateException("Visit bill is already paid.");
        }

        Payment payment = new Payment();
        payment.setPaymentCode("PAY-" + (10000 + random.nextInt(90000)));
        payment.setVisit(visit);
        payment.setMethod(method);
        payment.setSubtotal((BigDecimal) bill.get("subtotal"));
        payment.setTaxAmount((BigDecimal) bill.get("taxAmount"));
        payment.setTotalAmount(total);
        payment.setIdempotencyKey(idempotencyKey != null && !idempotencyKey.isBlank() ? idempotencyKey : null);
        payment.setNotes(notes);

        if (method == PaymentMethod.ONLINE_UPI || method == PaymentMethod.ONLINE_CARD) {
            payment.setStatus(PaymentStatus.PENDING);
            payment.setGatewayReference("SBX-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        } else {
            // Cash requires staff verification
            payment.setStatus(PaymentStatus.PENDING);
            payment.setGatewayReference("CASH-COUNTER");
        }

        visit.setStatus(VisitStatus.BILL_REQUESTED);
        visitRepo.save(visit);
        return paymentRepo.save(payment);
    }

    @Transactional
    public Payment verifyPayment(Long paymentId, Long cashierUserId, String gatewaySignature) {
        Payment payment = paymentRepo.findById(paymentId)
                .orElseThrow(() -> new NoSuchElementException("Payment not found: " + paymentId));
        if (payment.getStatus() == PaymentStatus.PAID) {
            return payment;
        }
        if (payment.getMethod() != PaymentMethod.CASH && gatewaySignature != null && !gatewaySignature.isBlank()) {
            String expected = hmacSha256(payment.getPaymentCode() + ":" + payment.getTotalAmount(), webhookSecret);
            if (!expected.equals(gatewaySignature)) {
                payment.setStatus(PaymentStatus.FAILED);
                paymentRepo.save(payment);
                throw new IllegalArgumentException("Invalid payment webhook signature.");
            }
        }
        payment.setStatus(PaymentStatus.PAID);
        payment.setVerifiedAt(Instant.now());
        if (cashierUserId != null) {
            userRepo.findById(cashierUserId).ifPresent(payment::setVerifiedBy);
        }
        Payment saved = paymentRepo.save(payment);

        Visit visit = saved.getVisit();
        visit.setStatus(VisitStatus.PAID);
        visitRepo.save(visit);

        eventService.recordEvent("PaymentVerified", "Payment", String.valueOf(saved.getId()),
                Map.of(
                        "paymentId", saved.getId(),
                        "paymentCode", saved.getPaymentCode(),
                        "visitId", visit.getId(),
                        "method", saved.getMethod().name(),
                        "totalAmount", saved.getTotalAmount()
                ));
        return saved;
    }

    @Transactional
    public Map<String, Object> checkoutVisit(Long visitId) {
        Visit visit = visitRepo.findById(visitId)
                .orElseThrow(() -> new NoSuchElementException("Visit not found: " + visitId));
        if (visit.getStatus() == VisitStatus.CLOSED) {
            return calculateBill(visitId);
        }

        Map<String, Object> bill = calculateBill(visitId);
        BigDecimal total = (BigDecimal) bill.get("totalAmount");
        if (total.compareTo(BigDecimal.ZERO) > 0 && !Boolean.TRUE.equals(bill.get("paid"))) {
            throw new IllegalStateException("Cannot close visit until payment is verified.");
        }

        visit.setStatus(VisitStatus.CLOSED);
        visit.setClosedAt(Instant.now());
        CafeTable table = visit.getTable();
        if (table != null) {
            table.setStatus(TableStatus.CLEANING);
            tableRepo.save(table);
        }
        visitRepo.save(visit);

        // Invalidate guest sessions
        guestSessionStore.invalidateByVisitId(visitId);

        eventService.recordEvent("VisitClosed", "Visit", String.valueOf(visitId),
                Map.of(
                        "visitId", visitId,
                        "visitCode", visit.getVisitCode(),
                        "tableCode", table != null ? table.getTableCode() : "NONE"
                ));

        bill.put("status", "CLOSED");
        bill.put("closedAt", visit.getClosedAt().toString());
        return bill;
    }

    public List<Payment> listAll() {
        return paymentRepo.findAllByOrderByCreatedAtDesc();
    }

    private String hmacSha256(String data, String key) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] raw = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : raw) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
