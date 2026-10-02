package com.rentbuild.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record VerifyPaymentRequest(
        @NotNull(message = "Booking is required")
        Long bookingId,

        @NotBlank(message = "Payment id is required")
        @Size(max = 100, message = "Payment id is too long")
        String paymentId) {
}
