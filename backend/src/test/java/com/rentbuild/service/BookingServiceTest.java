package com.rentbuild.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import com.rentbuild.dto.AvailabilityResponse;
import com.rentbuild.dto.BookingRequest;
import com.rentbuild.dto.BookingResponse;
import com.rentbuild.entity.AuditAction;
import com.rentbuild.entity.AvailabilityStatus;
import com.rentbuild.entity.Booking;
import com.rentbuild.entity.BookingStatus;
import com.rentbuild.entity.City;
import com.rentbuild.entity.Role;
import com.rentbuild.entity.User;
import com.rentbuild.entity.Vehicle;
import com.rentbuild.entity.VehicleType;
import com.rentbuild.exception.BadRequestException;
import com.rentbuild.exception.ConflictException;
import com.rentbuild.exception.ForbiddenException;
import com.rentbuild.exception.NotFoundException;
import com.rentbuild.repository.BookingRepository;
import com.rentbuild.repository.UserRepository;
import com.rentbuild.repository.VehiclePhotoRepository;
import com.rentbuild.repository.VehicleRepository;
import com.rentbuild.security.CurrentUser;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BookingServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Riyadh");
    private static final LocalDate TODAY = LocalDate.of(2026, 3, 1);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 3, 1, 12, 0);

    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private VehicleRepository vehicleRepository;
    @Mock
    private VehiclePhotoRepository photoRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private AuditService auditService;

    private BookingService service;
    private User owner;
    private User renter;
    private Vehicle vehicle;
    private CurrentUser ownerUser;
    private CurrentUser renterUser;
    private Booking saved;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-03-01T09:00:00Z"), ZONE);
        service = new BookingService(bookingRepository, vehicleRepository, photoRepository, userRepository,
                auditService, clock, 24);
        owner = user(10L, Role.OWNER);
        renter = user(20L, Role.RENTER);
        ownerUser = CurrentUser.from(owner);
        renterUser = CurrentUser.from(renter);
        vehicle = vehicle(1L, owner, "1000.00", 1);

        when(vehicleRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(vehicle));
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(vehicle));
        when(userRepository.getReferenceById(20L)).thenReturn(renter);
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> {
            saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 100L);
            return saved;
        });
        when(bookingRepository.findWithDetailsById(100L)).thenAnswer(inv -> Optional.ofNullable(saved));
    }

    @Test
    void createComputesInclusiveDaysAndTotalCost() {
        BookingResponse response = service.create(request(TODAY.plusDays(2), TODAY.plusDays(4)), renterUser);

        assertThat(response.days()).isEqualTo(3);
        assertThat(response.totalCost()).isEqualByComparingTo("3000.00");
        assertThat(response.status()).isEqualTo(BookingStatus.PENDING);
        assertThat(response.paymentStatus()).isEqualTo("UNPAID");
        verify(auditService).record(eq(20L), eq(AuditAction.BOOKING_CREATED), eq(AuditService.BOOKING), eq(100L), any());
    }

    @Test
    void sameDayBookingCountsAsOneDay() {
        BookingResponse response = service.create(request(TODAY, TODAY), renterUser);

        assertThat(response.days()).isEqualTo(1);
        assertThat(response.totalCost()).isEqualByComparingTo("1000.00");
    }

    @Test
    void createKeepsPriceSnapshot() {
        service.create(request(TODAY.plusDays(1), TODAY.plusDays(1)), renterUser);
        vehicle.setPricePerDay(new BigDecimal("5000.00"));

        assertThat(saved.getPricePerDay()).isEqualByComparingTo("1000.00");
    }

    @Test
    void createRejectsStartInThePast() {
        assertThatThrownBy(() -> service.create(request(TODAY.minusDays(1), TODAY.plusDays(1)), renterUser))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Start date cannot be in the past")
                .satisfies(e -> assertThat(((BadRequestException) e).getFieldErrors()).containsKey("startDate"));
    }

    @Test
    void createRejectsEndBeforeStart() {
        assertThatThrownBy(() -> service.create(request(TODAY.plusDays(5), TODAY.plusDays(4)), renterUser))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("End date must be on or after the start date");
    }

    @Test
    void createRejectsFewerDaysThanMinimum() {
        vehicle.setMinRentalDays(3);

        assertThatThrownBy(() -> service.create(request(TODAY.plusDays(1), TODAY.plusDays(2)), renterUser))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("This vehicle must be rented for at least 3 days");
    }

    @Test
    void createRejectsBookingsLongerThanLimit() {
        assertThatThrownBy(() -> service.create(request(TODAY.plusDays(1), TODAY.plusDays(181)), renterUser))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("A booking can be at most 180 days long");
    }

    @Test
    void createRejectsUnavailableVehicle() {
        vehicle.setAvailabilityStatus(AvailabilityStatus.UNAVAILABLE);

        assertThatThrownBy(() -> service.create(request(TODAY.plusDays(1), TODAY.plusDays(2)), renterUser))
                .isInstanceOf(ConflictException.class)
                .hasMessage("This vehicle is not available for booking right now");
    }

    @Test
    void createRejectsInactiveVehicle() {
        vehicle.setActive(false);

        assertThatThrownBy(() -> service.create(request(TODAY.plusDays(1), TODAY.plusDays(2)), renterUser))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void createRejectsOwnVehicle() {
        assertThatThrownBy(() -> service.create(request(TODAY.plusDays(1), TODAY.plusDays(2)), ownerUser))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void createRejectsOverlapWithApprovedOrConfirmedBooking() {
        when(bookingRepository.existsOverlap(1L, BookingStatus.BLOCKING, TODAY.plusDays(3), TODAY.plusDays(6), -1L))
                .thenReturn(true);

        assertThatThrownBy(() -> service.create(request(TODAY.plusDays(3), TODAY.plusDays(6)), renterUser))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already booked for some of these dates");
        verify(bookingRepository, never()).save(any());
        verify(auditService, never()).record(any(), any(), any(), any(), any());
    }

    @Test
    void createRejectsDuplicatePendingRequestFromSameRenter() {
        when(bookingRepository.existsPendingOverlapForRenter(1L, 20L, TODAY.plusDays(3), TODAY.plusDays(6)))
                .thenReturn(true);

        assertThatThrownBy(() -> service.create(request(TODAY.plusDays(3), TODAY.plusDays(6)), renterUser))
                .isInstanceOf(ConflictException.class)
                .hasMessage("You already have a pending request for this vehicle on these dates");
    }

    @Test
    void createLocksTheVehicleRow() {
        service.create(request(TODAY.plusDays(1), TODAY.plusDays(2)), renterUser);

        verify(vehicleRepository).findByIdForUpdate(1L);
    }

    @Test
    void availabilityReportsOverlapWithoutThrowing() {
        when(bookingRepository.existsOverlap(1L, BookingStatus.BLOCKING, TODAY.plusDays(3), TODAY.plusDays(4), -1L))
                .thenReturn(true);

        AvailabilityResponse response = service.checkAvailability(1L, TODAY.plusDays(3), TODAY.plusDays(4));

        assertThat(response.available()).isFalse();
        assertThat(response.days()).isEqualTo(2);
        assertThat(response.totalCost()).isEqualByComparingTo("2000.00");
    }

    @Test
    void approveOpensPaymentWindowAndAudits() {
        Booking booking = pending(100L, TODAY.plusDays(2), TODAY.plusDays(4));
        stubLock(booking);

        BookingResponse response = service.approve(100L, ownerUser);

        assertThat(response.status()).isEqualTo(BookingStatus.APPROVED);
        assertThat(booking.getApprovedUntil()).isEqualTo(NOW.plusHours(24));
        verify(vehicleRepository).findByIdForUpdate(1L);
        verify(auditService).record(eq(10L), eq(AuditAction.BOOKING_APPROVED), eq(AuditService.BOOKING), eq(100L), any());
    }

    @Test
    void approveByAnotherOwnerIsForbidden() {
        stubLock(pending(100L, TODAY.plusDays(2), TODAY.plusDays(4)));
        CurrentUser stranger = CurrentUser.from(user(99L, Role.OWNER));

        assertThatThrownBy(() -> service.approve(100L, stranger))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("You can only manage requests for your own vehicles");
    }

    @Test
    void approveOfNonPendingBookingIsConflict() {
        Booking booking = pending(100L, TODAY.plusDays(2), TODAY.plusDays(4));
        booking.reject(NOW);
        stubLock(booking);

        assertThatThrownBy(() -> service.approve(100L, ownerUser))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Only pending requests can be approved. This request is rejected");
    }

    @Test
    void approveIsRejectedWhenDatesAreAlreadyTaken() {
        Booking booking = pending(100L, TODAY.plusDays(2), TODAY.plusDays(4));
        stubLock(booking);
        when(bookingRepository.existsOverlap(1L, BookingStatus.BLOCKING, TODAY.plusDays(2), TODAY.plusDays(4), 100L))
                .thenReturn(true);

        assertThatThrownBy(() -> service.approve(100L, ownerUser))
                .isInstanceOf(ConflictException.class)
                .hasMessage("These dates overlap with another approved booking for this vehicle");
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.PENDING);
    }

    @Test
    void approveAutoRejectsOnlyOverlappingPendingRequests() {
        Booking booking = pending(100L, TODAY.plusDays(5), TODAY.plusDays(8));
        Booking overlapping = pending(101L, TODAY.plusDays(8), TODAY.plusDays(10));
        Booking adjacent = pending(102L, TODAY.plusDays(9), TODAY.plusDays(12));
        Booking before = pending(103L, TODAY.plusDays(1), TODAY.plusDays(4));
        stubLock(booking);
        when(bookingRepository.findByVehicleIdAndStatus(1L, BookingStatus.PENDING))
                .thenReturn(List.of(booking, overlapping, adjacent, before));

        service.approve(100L, ownerUser);

        assertThat(overlapping.getStatus()).isEqualTo(BookingStatus.REJECTED);
        assertThat(adjacent.getStatus()).isEqualTo(BookingStatus.PENDING);
        assertThat(before.getStatus()).isEqualTo(BookingStatus.PENDING);
        verify(auditService, times(1)).record(eq(10L), eq(AuditAction.BOOKING_AUTO_REJECTED), eq(AuditService.BOOKING),
                eq(101L), any());
    }

    @Test
    void rejectMarksBookingAndAudits() {
        Booking booking = pending(100L, TODAY.plusDays(2), TODAY.plusDays(4));
        stubLock(booking);

        service.reject(100L, ownerUser);

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.REJECTED);
        assertThat(booking.getDecidedAt()).isEqualTo(NOW);
        verify(auditService).record(10L, AuditAction.BOOKING_REJECTED, AuditService.BOOKING, 100L, null);
    }

    @Test
    void renterCancelsOwnPendingBooking() {
        Booking booking = pending(100L, TODAY.plusDays(2), TODAY.plusDays(4));
        stubLock(booking);

        service.cancel(100L, renterUser);

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        verify(auditService).record(20L, AuditAction.BOOKING_CANCELLED, AuditService.BOOKING, 100L, null);
    }

    @Test
    void renterCannotCancelSomeoneElsesBooking() {
        stubLock(pending(100L, TODAY.plusDays(2), TODAY.plusDays(4)));
        CurrentUser other = CurrentUser.from(user(21L, Role.RENTER));

        assertThatThrownBy(() -> service.cancel(100L, other)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void confirmedBookingCannotBeCancelled() {
        Booking booking = pending(100L, TODAY.plusDays(2), TODAY.plusDays(4));
        booking.approve(NOW, NOW.plusHours(24));
        booking.confirm();
        stubLock(booking);

        assertThatThrownBy(() -> service.cancel(100L, renterUser)).isInstanceOf(ConflictException.class);
    }

    @Test
    void unpaidApprovalExpiresAfterPaymentWindow() {
        Booking booking = pending(100L, TODAY.plusDays(2), TODAY.plusDays(4));
        booking.approve(NOW.minusHours(30), NOW.minusHours(6));
        stubLock(booking);

        assertThat(service.expireIfOverdue(100L)).isTrue();
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.EXPIRED);
        verify(auditService).record(eq(null), eq(AuditAction.BOOKING_EXPIRED), eq(AuditService.BOOKING), eq(100L), any());
    }

    @Test
    void approvalInsideWindowDoesNotExpire() {
        Booking booking = pending(100L, TODAY.plusDays(2), TODAY.plusDays(4));
        booking.approve(NOW.minusHours(1), NOW.plusHours(23));
        stubLock(booking);

        assertThat(service.expireIfOverdue(100L)).isFalse();
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.APPROVED);
    }

    @Test
    void pendingRequestExpiresOnceStartDatePasses() {
        Booking booking = pending(100L, TODAY.minusDays(1), TODAY.plusDays(2));
        stubLock(booking);

        assertThat(service.expireIfOverdue(100L)).isTrue();
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.EXPIRED);
    }

    @Test
    void confirmedBookingNeverExpires() {
        Booking booking = pending(100L, TODAY.plusDays(2), TODAY.plusDays(4));
        booking.approve(NOW.minusHours(30), NOW.minusHours(6));
        booking.confirm();
        stubLock(booking);

        assertThat(service.expireIfOverdue(100L)).isFalse();
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void overlapRuleTreatsSharedDayAsOverlapAndAdjacentDaysAsFree() {
        Booking booking = pending(1L, TODAY.plusDays(5), TODAY.plusDays(8));

        assertThat(booking.overlaps(TODAY.plusDays(8), TODAY.plusDays(9))).isTrue();
        assertThat(booking.overlaps(TODAY.plusDays(1), TODAY.plusDays(5))).isTrue();
        assertThat(booking.overlaps(TODAY.plusDays(6), TODAY.plusDays(7))).isTrue();
        assertThat(booking.overlaps(TODAY.plusDays(1), TODAY.plusDays(20))).isTrue();
        assertThat(booking.overlaps(TODAY.plusDays(9), TODAY.plusDays(12))).isFalse();
        assertThat(booking.overlaps(TODAY.plusDays(1), TODAY.plusDays(4))).isFalse();
    }

    private void stubLock(Booking booking) {
        when(bookingRepository.findVehicleIdById(booking.getId())).thenReturn(Optional.of(1L));
        when(bookingRepository.findById(booking.getId())).thenReturn(Optional.of(booking));
        when(bookingRepository.findByVehicleIdAndStatus(anyLong(), eq(BookingStatus.PENDING))).thenReturn(List.of(booking));
    }

    private Booking pending(Long id, LocalDate start, LocalDate end) {
        int days = (int) (end.toEpochDay() - start.toEpochDay()) + 1;
        Booking booking = new Booking(vehicle, renter, start, end, days, vehicle.getPricePerDay(),
                vehicle.getPricePerDay().multiply(BigDecimal.valueOf(days)));
        ReflectionTestUtils.setField(booking, "id", id);
        return booking;
    }

    private BookingRequest request(LocalDate start, LocalDate end) {
        return new BookingRequest(1L, start, end);
    }

    private Vehicle vehicle(Long id, User owner, String price, int minDays) {
        Vehicle v = new Vehicle(owner);
        ReflectionTestUtils.setField(v, "id", id);
        v.setType(VehicleType.EXCAVATOR);
        v.setModel("CAT 320");
        v.setDescription("Excavator used in unit tests");
        v.setPricePerDay(new BigDecimal(price));
        v.setCity(City.RIYADH);
        v.setArea("Al Malqa");
        v.setManufactureYear(2021);
        v.setMinRentalDays(minDays);
        return v;
    }

    private User user(Long id, Role role) {
        User user = new User("User " + id, "u" + id + "@test.sa", "+966500000000", "hash", role);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
