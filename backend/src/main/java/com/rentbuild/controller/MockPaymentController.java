package com.rentbuild.controller;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import com.rentbuild.dto.BookingResponse;
import com.rentbuild.entity.BookingStatus;
import com.rentbuild.exception.ConflictException;
import com.rentbuild.payment.GatewayPayment;
import com.rentbuild.payment.MockPaymentGateway;
import com.rentbuild.security.CurrentUser;
import com.rentbuild.service.BookingService;
import com.rentbuild.service.PaymentService;

@RestController
@ConditionalOnProperty(name = "app.payment.provider", havingValue = "mock", matchIfMissing = true)
public class MockPaymentController {

    private final MockPaymentGateway mockGateway;
    private final BookingService bookingService;
    private final PaymentService paymentService;

    public MockPaymentController(MockPaymentGateway mockGateway, BookingService bookingService,
                                 PaymentService paymentService) {
        this.mockGateway = mockGateway;
        this.bookingService = bookingService;
        this.paymentService = paymentService;
    }

    @PostMapping("/api/payments/mock/bookings/{id}")
    public BookingResponse pay(@PathVariable Long id, @AuthenticationPrincipal CurrentUser user) {
        BookingResponse booking = bookingService.getForRenter(id, user);
        if (booking.status() != BookingStatus.APPROVED) {
            throw new ConflictException("Only approved bookings that are awaiting payment can be paid");
        }
        long amount = booking.totalCost().movePointRight(2).longValueExact();
        GatewayPayment payment = mockGateway.createPaidPayment(id, amount);
        return paymentService.verify(id, payment.id(), user);
    }
}
