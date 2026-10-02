package com.rentbuild.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.rentbuild.dto.VehicleRequest;
import com.rentbuild.dto.VehicleResponse;
import com.rentbuild.entity.AvailabilityStatus;
import com.rentbuild.entity.User;
import com.rentbuild.entity.Vehicle;
import com.rentbuild.exception.ForbiddenException;
import com.rentbuild.exception.NotFoundException;
import com.rentbuild.repository.PhotoRef;
import com.rentbuild.repository.UserRepository;
import com.rentbuild.repository.VehiclePhotoRepository;
import com.rentbuild.repository.VehicleRepository;
import com.rentbuild.security.CurrentUser;

@Service
public class VehicleService {

    private final VehicleRepository vehicleRepository;
    private final VehiclePhotoRepository photoRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public VehicleService(VehicleRepository vehicleRepository, VehiclePhotoRepository photoRepository,
                          UserRepository userRepository, Clock clock) {
        this.vehicleRepository = vehicleRepository;
        this.photoRepository = photoRepository;
        this.userRepository = userRepository;
        this.clock = clock;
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
        vehicle.setDeletedAt(LocalDateTime.now(clock));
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
