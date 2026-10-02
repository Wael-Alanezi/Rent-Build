package com.rentbuild.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.rentbuild.dto.AdminUserResponse;
import com.rentbuild.dto.AuditLogResponse;
import com.rentbuild.dto.BookingResponse;
import com.rentbuild.dto.PageResponse;
import com.rentbuild.dto.VehicleResponse;
import com.rentbuild.entity.AuditAction;
import com.rentbuild.entity.BookingStatus;
import com.rentbuild.entity.Role;
import com.rentbuild.entity.User;
import com.rentbuild.entity.Vehicle;
import com.rentbuild.exception.ConflictException;
import com.rentbuild.exception.NotFoundException;
import com.rentbuild.repository.AuditLogRepository;
import com.rentbuild.repository.BookingRepository;
import com.rentbuild.repository.UserRepository;
import com.rentbuild.repository.VehicleRepository;
import com.rentbuild.security.CurrentUser;

@Service
public class AdminService {

    public static final int MAX_PAGE_SIZE = 50;

    private final UserRepository userRepository;
    private final VehicleRepository vehicleRepository;
    private final BookingRepository bookingRepository;
    private final AuditLogRepository auditLogRepository;
    private final VehicleService vehicleService;
    private final BookingService bookingService;
    private final AuditService auditService;
    private final boolean demoMode;

    public AdminService(UserRepository userRepository, VehicleRepository vehicleRepository,
                        BookingRepository bookingRepository, AuditLogRepository auditLogRepository,
                        VehicleService vehicleService, BookingService bookingService, AuditService auditService,
                        @Value("${app.demo-mode}") boolean demoMode) {
        this.userRepository = userRepository;
        this.vehicleRepository = vehicleRepository;
        this.bookingRepository = bookingRepository;
        this.auditLogRepository = auditLogRepository;
        this.vehicleService = vehicleService;
        this.bookingService = bookingService;
        this.auditService = auditService;
        this.demoMode = demoMode;
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminUserResponse> users(Role role, String query, int page, int size) {
        String q = query == null || query.isBlank() ? null : query.trim();
        return PageResponse.of(userRepository.search(role, q, pageable(page, size, Sort.by("id"))),
                list -> list.stream().map(AdminUserResponse::from).toList());
    }

    @Transactional
    public AdminUserResponse setUserActive(Long userId, boolean active, CurrentUser admin) {
        User user = userRepository.findById(userId).orElseThrow(() -> new NotFoundException("User not found"));
        if (!active) {
            if (user.getId().equals(admin.id())) {
                throw new ConflictException("You cannot deactivate your own account");
            }
            if (user.getRole() == Role.ADMIN) {
                throw new ConflictException("Admin accounts cannot be deactivated here");
            }
            if (demoMode && user.isDemoProtected()) {
                throw new ConflictException("Demo accounts cannot be deactivated on the public demo. "
                        + "Register a new account to try this feature");
            }
        }
        if (user.isActive() != active) {
            user.setActive(active);
            auditService.record(admin.id(), active ? AuditAction.USER_ACTIVATED : AuditAction.USER_DEACTIVATED,
                    AuditService.USER, user.getId(), user.getEmail());
        }
        return AdminUserResponse.from(user);
    }

    @Transactional(readOnly = true)
    public PageResponse<VehicleResponse> vehicles(int page, int size) {
        return PageResponse.of(vehicleRepository.findByDeletedAtIsNull(pageable(page, size, Sort.by("id"))),
                vehicleService::toResponses);
    }

    @Transactional
    public VehicleResponse setVehicleActive(Long vehicleId, boolean active, CurrentUser admin) {
        Vehicle vehicle = vehicleRepository.findWithOwnerById(vehicleId)
                .filter(v -> !v.isDeleted())
                .orElseThrow(() -> new NotFoundException("Vehicle not found"));
        if (vehicle.isActive() != active) {
            vehicle.setActive(active);
            auditService.record(admin.id(), active ? AuditAction.LISTING_ACTIVATED : AuditAction.LISTING_DEACTIVATED,
                    AuditService.VEHICLE, vehicle.getId(), vehicle.getModel());
        }
        return vehicleService.toResponse(vehicle);
    }

    @Transactional(readOnly = true)
    public PageResponse<BookingResponse> bookings(BookingStatus status, int page, int size) {
        PageRequest pageable = pageable(page, size, Sort.by("id").descending());
        return PageResponse.of(status == null ? bookingRepository.findAllBy(pageable)
                : bookingRepository.findByStatus(status, pageable), bookingService::toResponses);
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> auditLogs(int page, int size) {
        return PageResponse.of(auditLogRepository.findAllByOrderByIdDesc(pageable(page, size, Sort.unsorted())),
                list -> list.stream().map(AuditLogResponse::from).toList());
    }

    private PageRequest pageable(int page, int size, Sort sort) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE), sort);
    }
}
