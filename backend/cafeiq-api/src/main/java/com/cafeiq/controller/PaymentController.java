package com.cafeiq.controller;

import com.cafeiq.model.Payment;
import com.cafeiq.model.PaymentMethod;
import com.cafeiq.service.PaymentService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class PaymentController {
    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    public record InitiatePaymentRequest(Long visitId, PaymentMethod method, String idempotencyKey, String notes) {}
    public record VerifyPaymentRequest(String gatewaySignature) {}

    @GetMapping("/visits/{visitId}/bill")
    public Map<String, Object> bill(@PathVariable Long visitId) {
        return paymentService.calculateBill(visitId);
    }

    @GetMapping("/payments")
    public List<Payment> listPayments() {
        return paymentService.listAll();
    }

    @PostMapping("/payments")
    @ResponseStatus(HttpStatus.CREATED)
    public Payment initiate(@RequestBody InitiatePaymentRequest req) {
        return paymentService.initiatePayment(req.visitId(), req.method(), req.idempotencyKey(), req.notes());
    }

    @PostMapping("/payments/{paymentId}/verify")
    public Payment verify(@PathVariable Long paymentId,
                          @RequestBody(required = false) VerifyPaymentRequest req,
                          HttpServletRequest httpReq) {
        Long staffUserId = (Long) httpReq.getAttribute("staffUserId");
        return paymentService.verifyPayment(paymentId, staffUserId, req != null ? req.gatewaySignature() : null);
    }

    @PostMapping("/visits/{visitId}/checkout")
    public Map<String, Object> checkout(@PathVariable Long visitId) {
        return paymentService.checkoutVisit(visitId);
    }
}
