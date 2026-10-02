package com.rentbuild.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.rentbuild.dto.AvailabilityResponse;
import com.rentbuild.dto.BookingRequest;
import com.rentbuild.dto.BookingResponse;
import com.rentbuild.dto.DateRange;
import com.rentbuild.entity.AuditAction;
import com.rentbuild.entity.Booking;
import com.rentbuild.entity.BookingStatus;
import com.rentbuild.entity.User;
import com.rentbuild.entity.Vehicle;
import com.rentbuild.exception.BadRequestException;
import com.rentbuild.exception.ConflictException;
import com.rentbuild.exception.ForbiddenException;
import com.rentbuild.exception.NotFoundException;
import com.rentbuild.repository.BookingRepository;
import com.rentbuild.repository.PhotoRef;
import com.rentbuild.repository.UserRepository;
import com.rentbuild.repository.VehiclePhotoRepository;
import com.rentbuild.repository.VehicleRepository;
import com.rentbuild.security.CurrentUser;

@Service
public class BookingService {

    public static final int MAX_DAYS = 180;
    public static final int MAX_DAYS_AHEAD = 365;

    private final BookingRepository bookingRepository;
    private final VehicleRepository vehicleRepository;
    private final VehiclePhotoRepository photoRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final Clock clock;
    private final int paymentWindowHours;

    public BookingService(BookingRepository bookingRepository, VehicleRepository vehicleRepository,
                          VehiclePhotoRepository photoRepository, UserRepository userRepository,
                          AuditService auditService, Clock clock,
                          @Value("${app.payment.window-hours}") int paymentWindowHours) {
        this.bookingRepository = bookingRepository;
        this.vehicleRepository = vehicleRepository;
        this.photoRepository = photoRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.clock = clock;
        this.paymentWindowHours = paymentWindowHours;
    }

    @Transactional(readOnly = true)
    public AvailabilityResponse checkAvailability(Long vehicleId, LocalDate startDate, LocalDate endDate) {
        Vehicle vehicle = vehicleRepository.findById(vehicleId)
                .filter(v -> v.isActive() && !v.isDeleted())
                .orElseThrow(() -> new NotFoundException("Vehicle not found"));
        int days = validateDates(vehicle, startDate, endDate);
        BigDecimal total = totalCost(vehicle.getPricePerDay(), days);
        if (!vehicle.isBookable()) {
            return new AvailabilityResponse(false, days, vehicle.getPricePerDay(), total,
                    "This vehicle is not available for booking right now");
        }
        if (bookingRepository.existsOverlap(vehicleId, BookingStatus.BLOCKING, startDate, endDate, -1L)) {
            return new AvailabilityResponse(false, days, vehicle.getPricePerDay(), total,
                    "The vehicle is already booked for some of these dates");
        }
        return new AvailabilityResponse(true, days, vehicle.getPricePerDay(), total, "Available for your dates");
    }

    @Transactional(readOnly = true)
    public List<DateRange> bookedRanges(Long vehicleId) {
        return bookingRepository.findByVehicleIdAndStatusInAndEndDateGreaterThanEqualOrderByStartDate(
                        vehicleId, BookingStatus.BLOCKING, today())
                .stream()
                .map(b -> new DateRange(b.getStartDate(), b.getEndDate()))
                .toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BookingResponse create(BookingRequest request, CurrentUser renter) {
        Vehicle vehicle = vehicleRepository.findByIdForUpdate(request.vehicleId())
                .filter(v -> v.isActive() && !v.isDeleted())
                .orElseThrow(() -> new NotFoundException("Vehicle not found"));
        if (vehicle.isOwnedBy(renter.id())) {
            throw new ForbiddenException("You cannot book your own vehicle");
        }
        int days = validateDates(vehicle, request.startDate(), request.endDate());
        if (!vehicle.isBookable()) {
            throw new ConflictException("This vehicle is not available for booking right now");
        }
        if (bookingRepository.existsOverlap(vehicle.getId(), BookingStatus.BLOCKING,
                request.startDate(), request.endDate(), -1L)) {
            throw new ConflictException("The vehicle is already booked for some of these dates. Please choose other dates");
        }
        if (bookingRepository.existsPendingOverlapForRenter(vehicle.getId(), renter.id(),
                request.startDate(), request.endDate())) {
            throw new ConflictException("You already have a pending request for this vehicle on these dates");
        }

        User user = userRepository.getReferenceById(renter.id());
        Booking booking = new Booking(vehicle, user, request.startDate(), request.endDate(), days,
                vehicle.getPricePerDay(), totalCost(vehicle.getPricePerDay(), days));
        bookingRepository.save(booking);
        auditService.record(renter.id(), AuditAction.BOOKING_CREATED, AuditService.BOOKING, booking.getId(),
                "Vehicle " + vehicle.getId() + ", " + request.startDate() + " to " + request.endDate()
                        + ", total " + booking.getTotalCost() + " SAR");
        return toResponse(bookingRepository.findWithDetailsById(booking.getId()).orElseThrow());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BookingResponse approve(Long bookingId, CurrentUser owner) {
        Locked locked = lockForOwner(bookingId, owner);
        Booking booking = locked.booking();
        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new ConflictException("Only pending requests can be approved. This request is "
                    + booking.getStatus().name().toLowerCase());
        }
        if (!locked.vehicle().isActive() || locked.vehicle().isDeleted()) {
            throw new ConflictException("This listing is no longer active");
        }
        if (bookingRepository.existsOverlap(locked.vehicle().getId(), BookingStatus.BLOCKING,
                booking.getStartDate(), booking.getEndDate(), booking.getId())) {
            throw new ConflictException("These dates overlap with another approved booking for this vehicle");
        }

        LocalDateTime now = now();
        booking.approve(now, now.plusHours(paymentWindowHours));
        auditService.record(owner.id(), AuditAction.BOOKING_APPROVED, AuditService.BOOKING, booking.getId(),
                "Payment due by " + booking.getApprovedUntil());

        for (Booking other : bookingRepository.findByVehicleIdAndStatus(locked.vehicle().getId(), BookingStatus.PENDING)) {
            if (!other.getId().equals(booking.getId()) && other.overlaps(booking.getStartDate(), booking.getEndDate())) {
                other.reject(now);
                auditService.record(owner.id(), AuditAction.BOOKING_AUTO_REJECTED, AuditService.BOOKING, other.getId(),
                        "Dates taken by booking " + booking.getId());
            }
        }
        return toResponse(booking);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BookingResponse reject(Long bookingId, CurrentUser owner) {
        Booking booking = lockForOwner(bookingId, owner).booking();
        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new ConflictException("Only pending requests can be rejected. This request is "
                    + booking.getStatus().name().toLowerCase());
        }
        booking.reject(now());
        auditService.record(owner.id(), AuditAction.BOOKING_REJECTED, AuditService.BOOKING, booking.getId(), null);
        return toResponse(booking);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BookingResponse cancel(Long bookingId, CurrentUser renter) {
        Booking booking = lock(bookingId).booking();
        if (!booking.getRenter().getId().equals(renter.id())) {
            throw new ForbiddenException("You can only cancel your own bookings");
        }
        if (booking.getStatus() != BookingStatus.PENDING && booking.getStatus() != BookingStatus.APPROVED) {
            throw new ConflictException("Only pending or unpaid approved bookings can be cancelled");
        }
        booking.cancel(now());
        auditService.record(renter.id(), AuditAction.BOOKING_CANCELLED, AuditService.BOOKING, booking.getId(), null);
        return toResponse(booking);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public boolean expireIfOverdue(Long bookingId) {
        Booking booking = lock(bookingId).booking();
        LocalDateTime now = now();
        boolean overduePayment = booking.getStatus() == BookingStatus.APPROVED && !booking.isPaymentWindowOpen(now);
        boolean stalePending = booking.getStatus() == BookingStatus.PENDING && booking.getStartDate().isBefore(today());
        if (!overduePayment && !stalePending) {
            return false;
        }
        booking.expire(now);
        auditService.record(null, AuditAction.BOOKING_EXPIRED, AuditService.BOOKING, booking.getId(),
                overduePayment ? "Payment window passed" : "Start date passed without a decision");
        return true;
    }

    @Transactional(readOnly = true)
    public List<Long> findExpiryCandidates() {
        List<Long> ids = new ArrayList<>(bookingRepository.findOverduePaymentIds(now()));
        ids.addAll(bookingRepository.findStalePendingIds(today()));
        return ids;
    }

    @Transactional(readOnly = true)
    public BookingResponse getForRenter(Long bookingId, CurrentUser renter) {
        return getForRenterOrSystem(bookingId, renter.id());
    }

    public BookingResponse getForRenterOrSystem(Long bookingId, Long renterId) {
        Booking booking = bookingRepository.findWithDetailsById(bookingId)
                .orElseThrow(() -> new NotFoundException("Booking not found"));
        if (renterId != null && !booking.getRenter().getId().equals(renterId)) {
            throw new ForbiddenException("You can only view your own bookings");
        }
        return toResponse(booking);
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> listForRenter(CurrentUser renter) {
        return toResponses(bookingRepository.findByRenterIdOrderByCreatedAtDesc(renter.id()));
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> listForOwner(CurrentUser owner, BookingStatus status) {
        List<Booking> bookings = status == null
                ? bookingRepository.findByVehicleOwnerIdOrderByCreatedAtDesc(owner.id())
                : bookingRepository.findByVehicleOwnerIdAndStatusOrderByCreatedAtDesc(owner.id(), status);
        return toResponses(bookings);
    }

    int validateDates(Vehicle vehicle, LocalDate startDate, LocalDate endDate) {
        LocalDate today = today();
        if (startDate.isBefore(today)) {
            throw BadRequestException.field("startDate", "Start date cannot be in the past");
        }
        if (startDate.isAfter(today.plusDays(MAX_DAYS_AHEAD))) {
            throw BadRequestException.field("startDate", "Bookings can start at most one year ahead");
        }
        if (endDate.isBefore(startDate)) {
            throw BadRequestException.field("endDate", "End date must be on or after the start date");
        }
        int days = (int) ChronoUnit.DAYS.between(startDate, endDate) + 1;
        if (days > MAX_DAYS) {
            throw BadRequestException.field("endDate", "A booking can be at most " + MAX_DAYS + " days long");
        }
        if (days < vehicle.getMinRentalDays()) {
            throw BadRequestException.field("endDate",
                    "This vehicle must be rented for at least " + vehicle.getMinRentalDays() + " days");
        }
        return days;
    }

    static BigDecimal totalCost(BigDecimal pricePerDay, int days) {
        return pricePerDay.multiply(BigDecimal.valueOf(days)).setScale(2);
    }

    private Locked lockForOwner(Long bookingId, CurrentUser owner) {
        Locked locked = lock(bookingId);
        if (!locked.vehicle().isOwnedBy(owner.id())) {
            throw new ForbiddenException("You can only manage requests for your own vehicles");
        }
        return locked;
    }

    private Locked lock(Long bookingId) {
        Long vehicleId = bookingRepository.findVehicleIdById(bookingId)
                .orElseThrow(() -> new NotFoundException("Booking not found"));
        Vehicle vehicle = vehicleRepository.findByIdForUpdate(vehicleId).orElseThrow();
        Booking booking = bookingRepository.findById(bookingId).orElseThrow();
        return new Locked(vehicle, booking);
    }

    private BookingResponse toResponse(Booking booking) {
        return toResponses(List.of(booking)).get(0);
    }

    private List<BookingResponse> toResponses(List<Booking> bookings) {
        if (bookings.isEmpty()) {
            return List.of();
        }
        Map<Long, Long> firstPhoto = new HashMap<>();
        List<Long> vehicleIds = bookings.stream().map(b -> b.getVehicle().getId()).distinct().toList();
        for (PhotoRef ref : photoRepository.findRefsByVehicleIds(vehicleIds)) {
            firstPhoto.putIfAbsent(ref.vehicleId(), ref.photoId());
        }
        return bookings.stream().map(b -> BookingResponse.from(b, firstPhoto.get(b.getVehicle().getId()))).toList();
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    private record Locked(Vehicle vehicle, Booking booking) {
    }
}
