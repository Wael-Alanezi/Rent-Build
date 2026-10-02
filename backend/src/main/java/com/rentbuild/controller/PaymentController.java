package com.rentbuild.controller;

import java.util.Map;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.rentbuild.dto.BookingResponse;
import com.rentbuild.dto.PaymentConfigResponse;
import com.rentbuild.dto.VerifyPaymentRequest;
import com.rentbuild.exception.BadRequestException;
import com.rentbuild.security.CurrentUser;
import com.rentbuild.service.PaymentService;

import jakarta.validation.Valid;
import tools.jackson.databind.JsonNode;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping("/config")
    public PaymentConfigResponse config() {
        return paymentService.config();
    }

    @PostMapping("/verify")
    public BookingResponse verify(@Valid @RequestBody VerifyPaymentRequest request,
                                  @AuthenticationPrincipal CurrentUser user) {
        return paymentService.verify(request.bookingId(), request.paymentId(), user);
    }

    @PostMapping("/webhook/moyasar")
    public Map<String, String> webhook(@RequestBody JsonNode event) {
        String paymentId = event.path("data").path("id").asString(null);
        if (paymentId == null || paymentId.isBlank()) {
            throw new BadRequestException("Webhook payload has no payment id");
        }
        paymentService.handleWebhook(event.path("secret_token").asString(null), paymentId);
        return Map.of("status", "received");
    }
}
