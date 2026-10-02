package com.rentbuild.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.rentbuild.dto.PageResponse;
import com.rentbuild.dto.VehicleRequest;
import com.rentbuild.dto.VehicleResponse;
import com.rentbuild.dto.VehicleSearchParams;
import com.rentbuild.entity.AuditAction;
import com.rentbuild.entity.AvailabilityStatus;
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
import com.rentbuild.repository.VehicleSpecifications;
import com.rentbuild.security.CurrentUser;

@Service
public class VehicleService {

    private final VehicleRepository vehicleRepository;
    private final VehiclePhotoRepository photoRepository;
    private final UserRepository userRepository;
    private final BookingRepository bookingRepository;
    private final AuditService auditService;
    private final Clock clock;
    private final int countLimit;

    public VehicleService(VehicleRepository vehicleRepository, VehiclePhotoRepository photoRepository,
                          UserRepository userRepository, BookingRepository bookingRepository,
                          AuditService auditService, Clock clock,
                          @Value("${app.search.count-limit:1000}") int countLimit) {
        this.vehicleRepository = vehicleRepository;
        this.photoRepository = photoRepository;
        this.userRepository = userRepository;
        this.bookingRepository = bookingRepository;
        this.auditService = auditService;
        this.clock = clock;
        this.countLimit = countLimit;
    }

    @Transactional(readOnly = true)
    public PageResponse<VehicleResponse> search(VehicleSearchParams params) {
        if (params.minPrice() != null && params.maxPrice() != null
                && params.minPrice().compareTo(params.maxPrice()) > 0) {
            throw BadRequestException.field("maxPrice", "Maximum price must be greater than minimum price");
        }
        if ((params.startDate() == null) != (params.endDate() == null)) {
            throw BadRequestException.field(params.startDate() == null ? "startDate" : "endDate",
                    "Choose both a start and an end date");
        }
        if (params.startDate() != null && params.endDate().isBefore(params.startDate())) {
            throw BadRequestException.field("endDate", "End date must be on or after the start date");
        }
        Specification<Vehicle> spec = Specification.allOf(
                VehicleSpecifications.bookable(),
                VehicleSpecifications.hasType(params.type()),
                VehicleSpecifications.inCity(params.city()),
                VehicleSpecifications.priceAtLeast(params.minPrice()),
                VehicleSpecifications.priceAtMost(params.maxPrice()),
                VehicleSpecifications.freeBetween(params.startDate(), params.endDate()));
        PageRequest pageRequest = PageRequest.of(params.pageOrDefault(), params.sizeOrDefault(),
                sortFor(params.sortOrDefault()));
        List<Vehicle> vehicles = vehicleRepository.findPagePlusOne(spec, pageRequest);
        boolean hasNext = vehicles.size() > pageRequest.getPageSize();
        if (hasNext) {
            vehicles = vehicles.subList(0, pageRequest.getPageSize());
        }
        long counted = vehicleRepository.countUpTo(spec, countLimit + 1);
        return PageResponse.capped(toResponses(vehicles), pageRequest.getPageNumber(), pageRequest.getPageSize(),
                counted, countLimit, hasNext);
    }

    @Transactional(readOnly = true)
    public VehicleResponse getPublic(Long id) {
        return toResponse(loadPublic(id));
    }

    @Transactional(readOnly = true)
    public List<VehicleResponse> compare(List<Long> ids) {
        Set<Long> unique = new LinkedHashSet<>(ids);
        if (unique.size() < 2 || unique.size() > 4) {
            throw BadRequestException.field("ids", "Choose 2 to 4 different vehicles to compare");
        }
        Map<Long, Vehicle> found = new HashMap<>();
        for (Vehicle vehicle : vehicleRepository.findWithOwnerByIdIn(new ArrayList<>(unique))) {
            if (vehicle.isListed()) {
                found.put(vehicle.getId(), vehicle);
            }
        }
        if (found.size() != unique.size()) {
            throw new NotFoundException("One or more vehicles are no longer listed");
        }
        return toResponses(unique.stream().map(found::get).toList());
    }

    public Vehicle loadPublic(Long id) {
        return vehicleRepository.findWithOwnerById(id)
                .filter(Vehicle::isListed)
                .orElseThrow(() -> new NotFoundException("Vehicle not found"));
    }

    @Transactional(readOnly = true)
    public List<VehicleResponse> listMine(CurrentUser user) {
        return toResponses(vehicleRepository.findByOwnerIdAndDeletedAtIsNullOrderByCreatedAtDesc(user.id()));
    }

    @Transactional(readOnly = true)
    public VehicleResponse getMine(Long id, CurrentUser user) {
        return toResponse(loadOwned(id, user));
    }

    @Transactional
    public VehicleResponse create(VehicleRequest request, CurrentUser user) {
        User owner = userRepository.findById(user.id()).orElseThrow(() -> new NotFoundException("User not found"));
        Vehicle vehicle = new Vehicle(owner);
        apply(vehicle, request);
        vehicleRepository.save(vehicle);
        auditService.record(user.id(), AuditAction.LISTING_CREATED, AuditService.VEHICLE, vehicle.getId(),
                vehicle.getModel() + ", " + vehicle.getPricePerDay() + " SAR per day");
        return toResponse(vehicle);
    }

    @Transactional
    public VehicleResponse update(Long id, VehicleRequest request, CurrentUser user) {
        Vehicle vehicle = loadOwned(id, user);
        apply(vehicle, request);
        return toResponse(vehicle);
    }

    @Transactional
    public VehicleResponse setAvailability(Long id, AvailabilityStatus status, CurrentUser user) {
        Vehicle vehicle = loadOwned(id, user);
        vehicle.setAvailabilityStatus(status);
        return toResponse(vehicle);
    }

    @Transactional
    public void delete(Long id, CurrentUser user) {
        Vehicle vehicle = loadOwned(id, user);
        if (bookingRepository.existsByVehicleIdAndStatusInAndEndDateGreaterThanEqual(
                id, BookingStatus.BLOCKING, LocalDate.now(clock))) {
            throw new ConflictException("This vehicle has upcoming approved bookings. "
                    + "You can delete it after they are completed");
        }
        vehicle.setDeletedAt(LocalDateTime.now(clock));
        auditService.record(user.id(), AuditAction.LISTING_DELETED, AuditService.VEHICLE, id, vehicle.getModel());
    }

    public Vehicle loadOwned(Long id, CurrentUser user) {
        Vehicle vehicle = vehicleRepository.findWithOwnerById(id)
                .filter(v -> !v.isDeleted())
                .orElseThrow(() -> new NotFoundException("Vehicle not found"));
        if (!vehicle.isOwnedBy(user.id())) {
            throw new ForbiddenException("You can only manage your own vehicles");
        }
        return vehicle;
    }

    public VehicleResponse toResponse(Vehicle vehicle) {
        return toResponses(List.of(vehicle)).get(0);
    }

    public List<VehicleResponse> toResponses(List<Vehicle> vehicles) {
        if (vehicles.isEmpty()) {
            return List.of();
        }
        Map<Long, List<Long>> photos = new HashMap<>();
        List<Long> ids = vehicles.stream().map(Vehicle::getId).toList();
        for (PhotoRef ref : photoRepository.findRefsByVehicleIds(ids)) {
            photos.computeIfAbsent(ref.vehicleId(), k -> new ArrayList<>()).add(ref.photoId());
        }
        return vehicles.stream()
                .map(v -> VehicleResponse.from(v, photos.getOrDefault(v.getId(), List.of())))
                .toList();
    }

    private Sort sortFor(VehicleSearchParams.SortOption option) {
        return switch (option) {
            case PRICE_ASC -> Sort.by("pricePerDay").ascending().and(Sort.by("id"));
            case PRICE_DESC -> Sort.by("pricePerDay").descending().and(Sort.by("id"));
            case NEWEST -> Sort.by("createdAt").descending().and(Sort.by("id").descending());
        };
    }

    private void apply(Vehicle vehicle, VehicleRequest request) {
        vehicle.setType(request.type());
        vehicle.setModel(request.model().trim());
        vehicle.setDescription(request.description().trim());
        vehicle.setPricePerDay(request.pricePerDay());
        vehicle.setCity(request.city());
        vehicle.setArea(request.area().trim());
        vehicle.setManufactureYear(request.manufactureYear());
        vehicle.setCapacity(request.capacity() == null || request.capacity().isBlank() ? null : request.capacity().trim());
        vehicle.setMinRentalDays(request.minRentalDays());
    }
}
