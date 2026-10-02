package com.rentbuild.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;

import com.rentbuild.entity.AuditAction;
import com.rentbuild.entity.Booking;
import com.rentbuild.entity.BookingStatus;
import com.rentbuild.entity.City;
import com.rentbuild.entity.Payment;
import com.rentbuild.entity.PaymentStatus;
import com.rentbuild.entity.Role;
import com.rentbuild.entity.User;
import com.rentbuild.entity.Vehicle;
import com.rentbuild.entity.VehicleType;
import com.rentbuild.exception.ConflictException;
import com.rentbuild.exception.ForbiddenException;
import com.rentbuild.exception.UnauthorizedException;
import com.rentbuild.payment.GatewayPayment;
import com.rentbuild.payment.PaymentGateway;
import com.rentbuild.repository.BookingRepository;
import com.rentbuild.repository.PaymentRepository;
import com.rentbuild.repository.VehicleRepository;
import com.rentbuild.security.CurrentUser;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PaymentServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 3, 1, 12, 0);
    private static final long EXPECTED = 300000L;

    @Mock
    private PaymentGateway gateway;
    @Mock
    private PaymentRepository paymentRepository;
    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private VehicleRepository vehicleRepository;
    @Mock
    private BookingService bookingService;
    @Mock
    private AuditService auditService;

    private PaymentService service;
    private Booking booking;
    private CurrentUser renter;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-03-01T09:00:00Z"), ZoneId.of("Asia/Riyadh"));
        service = new PaymentService(gateway, paymentRepository, bookingRepository, vehicleRepository, bookingService,
                auditService, mock(PlatformTransactionManager.class), clock, "secret-token");

        User owner = user(10L, Role.OWNER);
        User renterUser = user(20L, Role.RENTER);
        renter = CurrentUser.from(renterUser);
        Vehicle vehicle = new Vehicle(owner);
        ReflectionTestUtils.setField(vehicle, "id", 1L);
        vehicle.setType(VehicleType.EXCAVATOR);
        vehicle.setCity(City.RIYADH);
        vehicle.setPricePerDay(new BigDecimal("1000.00"));
        booking = new Booking(vehicle, renterUser, LocalDate.of(2026, 3, 5), LocalDate.of(2026, 3, 7), 3,
                new BigDecimal("1000.00"), new BigDecimal("3000.00"));
        ReflectionTestUtils.setField(booking, "id", 100L);
        booking.approve(NOW.minusHours(4), NOW.plusHours(20));

        when(gateway.name()).thenReturn("MOYASAR");
        when(paymentRepository.findByProviderPaymentId(anyString())).thenReturn(Optional.empty());
        when(bookingRepository.findVehicleIdById(100L)).thenReturn(Optional.of(1L));
        when(vehicleRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(vehicle));
        when(bookingRepository.findById(100L)).thenReturn(Optional.of(booking));
    }

    @Test
    void validPaymentConfirmsBookingAndRecordsIt() {
        gatewayReturns(new GatewayPayment("pay_1", "paid", EXPECTED, "SAR", "100", null));

        service.verify(100L, "pay_1", renter);

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        Payment saved = savedPayment();
        assertThat(saved.getStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(saved.getAmountHalalas()).isEqualTo(EXPECTED);
        assertThat(saved.getProvider()).isEqualTo("MOYASAR");
        verify(vehicleRepository).findByIdForUpdate(1L);
        verify(auditService).record(eq(20L), eq(AuditAction.BOOKING_CONFIRMED), eq(AuditService.BOOKING), eq(100L), any());
    }

    @Test
    void descriptionIdentifiesBookingWhenMetadataIsMissing() {
        gatewayReturns(new GatewayPayment("pay_1", "paid", EXPECTED, "SAR", null, "Rent & Build booking #100"));

        service.verify(100L, "pay_1", renter);

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void wrongAmountIsRecordedAsFailedAndRejected() {
        gatewayReturns(new GatewayPayment("pay_1", "paid", 1000L, "SAR", "100", null));

        assertThatThrownBy(() -> service.verify(100L, "pay_1", renter))
                .isInstanceOf(ConflictException.class)
                .hasMessage("The paid amount does not match the booking total");
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.APPROVED);
        assertThat(savedPayment().getStatus()).isEqualTo(PaymentStatus.FAILED);
        verify(auditService).record(eq(20L), eq(AuditAction.PAYMENT_FAILED), eq(AuditService.BOOKING), eq(100L), any());
    }

    @Test
    void wrongCurrencyIsRejected() {
        gatewayReturns(new GatewayPayment("pay_1", "paid", EXPECTED, "USD", "100", null));

        assertThatThrownBy(() -> service.verify(100L, "pay_1", renter))
                .hasMessage("The payment currency does not match the booking");
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.APPROVED);
    }

    @Test
    void paymentForAnotherBookingIsRejected() {
        gatewayReturns(new GatewayPayment("pay_1", "paid", EXPECTED, "SAR", "999", null));

        assertThatThrownBy(() -> service.verify(100L, "pay_1", renter))
                .hasMessage("This payment does not belong to this booking");
    }

    @Test
    void anotherRenterCannotUseThePayment() {
        gatewayReturns(new GatewayPayment("pay_1", "paid", EXPECTED, "SAR", "100", null));
        CurrentUser stranger = new CurrentUser(77L, "x@test.sa", "X", Role.RENTER);

        assertThatThrownBy(() -> service.verify(100L, "pay_1", stranger)).isInstanceOf(ForbiddenException.class);
        verify(paymentRepository, never()).save(any());
    }

    @Test
    void failedPaymentStatusIsRecorded() {
        gatewayReturns(new GatewayPayment("pay_1", "failed", EXPECTED, "SAR", "100", null));

        assertThatThrownBy(() -> service.verify(100L, "pay_1", renter))
                .hasMessage("The payment was not completed (status: failed)");
        assertThat(savedPayment().getStatus()).isEqualTo(PaymentStatus.FAILED);
    }

    @Test
    void paymentStillProcessingIsNotRecorded() {
        gatewayReturns(new GatewayPayment("pay_1", "initiated", EXPECTED, "SAR", "100", null));

        assertThatThrownBy(() -> service.verify(100L, "pay_1", renter))
                .hasMessage("Your payment is still being processed. Please refresh in a moment");
        verify(paymentRepository, never()).save(any());
    }

    @Test
    void paymentAfterWindowClosedIsRejected() {
        booking.setApprovedUntil(NOW.minusMinutes(1));
        gatewayReturns(new GatewayPayment("pay_1", "paid", EXPECTED, "SAR", "100", null));

        assertThatThrownBy(() -> service.verify(100L, "pay_1", renter))
                .hasMessageStartingWith("This booking is no longer awaiting payment");
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.APPROVED);
    }

    @Test
    void replayOfAlreadyRecordedPaymentDoesNothing() {
        Payment existing = new Payment(booking, "MOYASAR", "pay_1", EXPECTED, "SAR");
        existing.markPaid();
        when(paymentRepository.findByProviderPaymentId("pay_1")).thenReturn(Optional.of(existing));
        gatewayReturns(new GatewayPayment("pay_1", "paid", EXPECTED, "SAR", "100", null));

        service.verify(100L, "pay_1", renter);

        verify(paymentRepository, never()).save(any());
        verify(auditService, never()).record(any(), any(), any(), any(), any());
    }

    @Test
    void paymentAlreadyUsedForOtherBookingIsRejected() {
        Booking other = new Booking(booking.getVehicle(), booking.getRenter(), booking.getStartDate(),
                booking.getEndDate(), 3, booking.getPricePerDay(), booking.getTotalCost());
        ReflectionTestUtils.setField(other, "id", 555L);
        Payment existing = new Payment(other, "MOYASAR", "pay_1", EXPECTED, "SAR");
        existing.markPaid();
        when(paymentRepository.findByProviderPaymentId("pay_1")).thenReturn(Optional.of(existing));
        gatewayReturns(new GatewayPayment("pay_1", "paid", EXPECTED, "SAR", "100", null));

        assertThatThrownBy(() -> service.verify(100L, "pay_1", renter))
                .hasMessage("This payment was already used for another booking");
    }

    @Test
    void webhookWithWrongTokenIsRejectedBeforeCallingProvider() {
        assertThatThrownBy(() -> service.handleWebhook("wrong", "pay_1")).isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> service.handleWebhook(null, "pay_1")).isInstanceOf(UnauthorizedException.class);
        verify(gateway, never()).fetchPayment(any());
    }

    @Test
    void webhookConfirmsUsingPaymentFetchedFromProvider() {
        gatewayReturns(new GatewayPayment("pay_1", "paid", EXPECTED, "SAR", "100", null));

        service.handleWebhook("secret-token", "pay_1");

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        verify(auditService).record(eq(null), eq(AuditAction.BOOKING_CONFIRMED), eq(AuditService.BOOKING), eq(100L), any());
    }

    private void gatewayReturns(GatewayPayment payment) {
        when(gateway.fetchPayment(payment.id())).thenReturn(payment);
    }

    private Payment savedPayment() {
        ArgumentCaptor<Payment> captor = ArgumentCaptor.forClass(Payment.class);
        verify(paymentRepository).save(captor.capture());
        return captor.getValue();
    }

    private User user(Long id, Role role) {
        User user = new User("User " + id, "u" + id + "@test.sa", "+966500000000", "hash", role);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
