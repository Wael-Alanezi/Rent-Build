package com.rentbuild.service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.rentbuild.dto.BookingResponse;
import com.rentbuild.dto.PaymentConfigResponse;
import com.rentbuild.entity.AuditAction;
import com.rentbuild.entity.Booking;
import com.rentbuild.entity.BookingStatus;
import com.rentbuild.entity.Payment;
import com.rentbuild.entity.PaymentStatus;
import com.rentbuild.exception.ConflictException;
import com.rentbuild.exception.ForbiddenException;
import com.rentbuild.exception.NotFoundException;
import com.rentbuild.exception.UnauthorizedException;
import com.rentbuild.payment.GatewayPayment;
import com.rentbuild.payment.PaymentDescriptions;
import com.rentbuild.payment.PaymentGateway;
import com.rentbuild.repository.BookingRepository;
import com.rentbuild.repository.PaymentRepository;
import com.rentbuild.repository.VehicleRepository;
import com.rentbuild.security.CurrentUser;

@Service
public class PaymentService {

    public static final String CURRENCY = "SAR";

    private final PaymentGateway gateway;
    private final PaymentRepository paymentRepository;
    private final BookingRepository bookingRepository;
    private final VehicleRepository vehicleRepository;
    private final BookingService bookingService;
    private final AuditService auditService;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;
    private final String webhookSecret;

    public PaymentService(PaymentGateway gateway, PaymentRepository paymentRepository,
                          BookingRepository bookingRepository, VehicleRepository vehicleRepository,
                          BookingService bookingService, AuditService auditService,
                          PlatformTransactionManager transactionManager, Clock clock,
                          @Value("${app.moyasar.webhook-secret}") String webhookSecret) {
        this.gateway = gateway;
        this.paymentRepository = paymentRepository;
        this.bookingRepository = bookingRepository;
        this.vehicleRepository = vehicleRepository;
        this.bookingService = bookingService;
        this.auditService = auditService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.transactionTemplate.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        this.clock = clock;
        this.webhookSecret = webhookSecret;
    }

    public PaymentConfigResponse config() {
        return new PaymentConfigResponse(gateway.name(), gateway.publishableKey(), CURRENCY);
    }

    public BookingResponse verify(Long bookingId, String paymentId, CurrentUser renter) {
        GatewayPayment payment = gateway.fetchPayment(paymentId);
        Outcome outcome = transactionTemplate.execute(status -> apply(bookingId, payment, renter.id()));
        return outcome.responseOrThrow();
    }

    public void handleWebhook(String secretToken, String paymentId) {
        if (webhookSecret.isBlank() || secretToken == null || !MessageDigest.isEqual(
                webhookSecret.getBytes(StandardCharsets.UTF_8), secretToken.getBytes(StandardCharsets.UTF_8))) {
            throw new UnauthorizedException("Invalid webhook token");
        }
        GatewayPayment payment = gateway.fetchPayment(paymentId);
        String bookingId = payment.bookingId() != null ? payment.bookingId()
                : PaymentDescriptions.bookingIdFrom(payment.description());
        if (bookingId == null || !bookingId.matches("\\d+")) {
            return;
        }
        transactionTemplate.execute(status -> apply(Long.valueOf(bookingId), payment, null));
    }

    public long expectedAmount(Booking booking) {
        return booking.getTotalCost().multiply(BigDecimal.valueOf(100)).longValueExact();
    }

    Outcome apply(Long bookingId, GatewayPayment payment, Long renterId) {
        Optional<Payment> existing = paymentRepository.findByProviderPaymentId(payment.id());
        if (existing.isPresent() && existing.get().getStatus() == PaymentStatus.PAID) {
            if (!existing.get().getBooking().getId().equals(bookingId)) {
                return Outcome.failure("This payment was already used for another booking");
            }
            return Outcome.success(bookingService.getForRenterOrSystem(bookingId, renterId));
        }

        Long vehicleId = bookingRepository.findVehicleIdById(bookingId)
                .orElseThrow(() -> new NotFoundException("Booking not found"));
        vehicleRepository.findByIdForUpdate(vehicleId).orElseThrow();
        Booking booking = bookingRepository.findById(bookingId).orElseThrow();
        if (renterId != null && !booking.getRenter().getId().equals(renterId)) {
            throw new ForbiddenException("You can only pay for your own bookings");
        }
        if (!payment.isFinal()) {
            return Outcome.failure("Your payment is still being processed. Please refresh in a moment");
        }

        String problem = findProblem(booking, payment);
        Payment record = existing.orElseGet(() -> new Payment(booking, gateway.name(), payment.id(),
                Math.max(payment.amount(), 1), payment.currency() == null ? "---" : payment.currency()));
        if (problem != null) {
            record.markFailed(problem);
            paymentRepository.save(record);
            auditService.record(renterId, AuditAction.PAYMENT_FAILED, AuditService.BOOKING, bookingId,
                    payment.id() + ": " + problem);
            return Outcome.failure(problem);
        }

        record.markPaid();
        paymentRepository.save(record);
        booking.confirm();
        auditService.record(renterId, AuditAction.BOOKING_CONFIRMED, AuditService.BOOKING, bookingId,
                "Paid " + booking.getTotalCost() + " SAR via " + gateway.name() + " (" + payment.id() + ")");
        return Outcome.success(bookingService.getForRenterOrSystem(bookingId, renterId));
    }

    private String findProblem(Booking booking, GatewayPayment payment) {
        if (!payment.isPaid()) {
            return "The payment was not completed (status: " + payment.status() + ")";
        }
        if (!CURRENCY.equals(payment.currency())) {
            return "The payment currency does not match the booking";
        }
        if (payment.amount() != expectedAmount(booking)) {
            return "The paid amount does not match the booking total";
        }
        String hint = payment.bookingId() != null ? payment.bookingId()
                : PaymentDescriptions.bookingIdFrom(payment.description());
        if (hint == null || !hint.equals(String.valueOf(booking.getId()))) {
            return "This payment does not belong to this booking";
        }
        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            return "This booking is already paid. The extra payment will be refunded";
        }
        if (!booking.isPaymentWindowOpen(LocalDateTime.now(clock))) {
            return "This booking is no longer awaiting payment (" + booking.getStatus().name().toLowerCase()
                    + "). Contact support for a refund";
        }
        return null;
    }

    record Outcome(BookingResponse response, String error) {

        static Outcome success(BookingResponse response) {
            return new Outcome(response, null);
        }

        static Outcome failure(String error) {
            return new Outcome(null, error);
        }

        BookingResponse responseOrThrow() {
            if (error != null) {
                throw new ConflictException(error);
            }
            return response;
        }
    }
}
