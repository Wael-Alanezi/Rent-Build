package com.rentbuild.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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
import org.springframework.test.util.ReflectionTestUtils;

import com.rentbuild.dto.VehicleRequest;
import com.rentbuild.dto.VehicleResponse;
import com.rentbuild.entity.AuditAction;
import com.rentbuild.entity.AvailabilityStatus;
import com.rentbuild.entity.BookingStatus;
import com.rentbuild.entity.City;
import com.rentbuild.entity.Role;
import com.rentbuild.entity.User;
import com.rentbuild.entity.Vehicle;
import com.rentbuild.entity.VehicleType;
import com.rentbuild.exception.ConflictException;
import com.rentbuild.exception.ForbiddenException;
import com.rentbuild.exception.NotFoundException;
import com.rentbuild.repository.BookingRepository;
import com.rentbuild.repository.PhotoRef;
import com.rentbuild.repository.UserRepository;
import com.rentbuild.repository.VehiclePhotoRepository;
import com.rentbuild.repository.VehicleRepository;
import com.rentbuild.security.CurrentUser;

@ExtendWith(MockitoExtension.class)
class VehicleServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Riyadh");

    @Mock
    private VehicleRepository vehicleRepository;
    @Mock
    private VehiclePhotoRepository photoRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private AuditService auditService;

    private VehicleService service;
    private User owner;
    private CurrentUser ownerUser;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-03-01T09:00:00Z"), ZONE);
        service = new VehicleService(vehicleRepository, photoRepository, userRepository, bookingRepository,
                auditService, clock, 1000);
        owner = user(10L, Role.OWNER);
        ownerUser = CurrentUser.from(owner);
    }

    @Test
    void createAssignsOwnerAndStartsAvailable() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(owner));

        VehicleResponse response = service.create(request(" CAT 320 "), ownerUser);

        verify(vehicleRepository).save(any(Vehicle.class));
        assertThat(response.model()).isEqualTo("CAT 320");
        assertThat(response.owner().id()).isEqualTo(10L);
        assertThat(response.availabilityStatus()).isEqualTo(AvailabilityStatus.AVAILABLE);
        assertThat(response.capacity()).isNull();
    }

    @Test
    void updateChangesPriceForOwner() {
        Vehicle vehicle = vehicle(1L, owner);
        when(vehicleRepository.findWithOwnerById(1L)).thenReturn(Optional.of(vehicle));
        when(photoRepository.findRefsByVehicleIds(List.of(1L))).thenReturn(List.of(new PhotoRef(1L, 5L)));

        VehicleResponse response = service.update(1L, request("CAT 320"), ownerUser);

        assertThat(response.pricePerDay()).isEqualByComparingTo("1200.00");
        assertThat(response.photoIds()).containsExactly(5L);
    }

    @Test
    void otherOwnerCannotUpdate() {
        Vehicle vehicle = vehicle(1L, owner);
        when(vehicleRepository.findWithOwnerById(1L)).thenReturn(Optional.of(vehicle));
        CurrentUser stranger = CurrentUser.from(user(99L, Role.OWNER));

        assertThatThrownBy(() -> service.update(1L, request("CAT 320"), stranger))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("You can only manage your own vehicles");
    }

    @Test
    void deletedVehicleIsNotFound() {
        Vehicle vehicle = vehicle(1L, owner);
        vehicle.setDeletedAt(LocalDateTime.of(2026, 2, 1, 10, 0));
        when(vehicleRepository.findWithOwnerById(1L)).thenReturn(Optional.of(vehicle));

        assertThatThrownBy(() -> service.getMine(1L, ownerUser)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void setAvailabilityUpdatesStatus() {
        Vehicle vehicle = vehicle(1L, owner);
        when(vehicleRepository.findWithOwnerById(1L)).thenReturn(Optional.of(vehicle));

        VehicleResponse response = service.setAvailability(1L, AvailabilityStatus.UNAVAILABLE, ownerUser);

        assertThat(response.availabilityStatus()).isEqualTo(AvailabilityStatus.UNAVAILABLE);
        assertThat(vehicle.isBookable()).isFalse();
    }

    @Test
    void deleteIsSoftUsesClockAndIsAudited() {
        Vehicle vehicle = vehicle(1L, owner);
        when(vehicleRepository.findWithOwnerById(1L)).thenReturn(Optional.of(vehicle));

        service.delete(1L, ownerUser);

        assertThat(vehicle.getDeletedAt()).isEqualTo(LocalDateTime.of(2026, 3, 1, 12, 0));
        verify(auditService).record(10L, AuditAction.LISTING_DELETED, AuditService.VEHICLE, 1L, "Old model");
    }

    @Test
    void deleteIsBlockedByUpcomingApprovedBooking() {
        Vehicle vehicle = vehicle(1L, owner);
        when(vehicleRepository.findWithOwnerById(1L)).thenReturn(Optional.of(vehicle));
        when(bookingRepository.existsByVehicleIdAndStatusInAndEndDateGreaterThanEqual(
                1L, BookingStatus.BLOCKING, LocalDate.of(2026, 3, 1))).thenReturn(true);

        assertThatThrownBy(() -> service.delete(1L, ownerUser)).isInstanceOf(ConflictException.class);
        assertThat(vehicle.getDeletedAt()).isNull();
    }

    private VehicleRequest request(String model) {
        return new VehicleRequest(VehicleType.EXCAVATOR, model, "A reliable excavator for any job site",
                new BigDecimal("1200.00"), City.RIYADH, "Al Malqa", 2021, " ", 2);
    }

    private Vehicle vehicle(Long id, User owner) {
        Vehicle vehicle = new Vehicle(owner);
        ReflectionTestUtils.setField(vehicle, "id", id);
        vehicle.setType(VehicleType.EXCAVATOR);
        vehicle.setModel("Old model");
        vehicle.setDescription("Old description text here");
        vehicle.setPricePerDay(new BigDecimal("900.00"));
        vehicle.setCity(City.RIYADH);
        vehicle.setArea("Old area");
        vehicle.setManufactureYear(2019);
        return vehicle;
    }

    private User user(Long id, Role role) {
        User user = new User("User " + id, "u" + id + "@test.sa", "+966500000000", "hash", role);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
