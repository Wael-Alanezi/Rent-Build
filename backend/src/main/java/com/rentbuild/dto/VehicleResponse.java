package com.rentbuild.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

import com.rentbuild.entity.AvailabilityStatus;
import com.rentbuild.entity.City;
import com.rentbuild.entity.Vehicle;
import com.rentbuild.entity.VehicleType;

public record VehicleResponse(
        Long id,
        VehicleType type,
        String typeLabel,
        String model,
        String description,
        BigDecimal pricePerDay,
        City city,
        String cityLabel,
        String area,
        int manufactureYear,
        String capacity,
        int minRentalDays,
        AvailabilityStatus availabilityStatus,
        boolean active,
        OwnerSummary owner,
        List<Long> photoIds,
        OffsetDateTime createdAt) {

    public record OwnerSummary(Long id, String name) {
    }

    public static VehicleResponse from(Vehicle v, List<Long> photoIds) {
        return new VehicleResponse(v.getId(), v.getType(), v.getType().getLabel(), v.getModel(), v.getDescription(),
                v.getPricePerDay(), v.getCity(), v.getCity().getLabel(), v.getArea(), v.getManufactureYear(),
                v.getCapacity(), v.getMinRentalDays(), v.getAvailabilityStatus(), v.isActive(),
                new OwnerSummary(v.getOwner().getId(), v.getOwner().getName()), photoIds, Times.riyadh(v.getCreatedAt()));
    }
}
