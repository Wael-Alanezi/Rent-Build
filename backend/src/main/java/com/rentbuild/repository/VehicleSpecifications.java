package com.rentbuild.repository;

import java.math.BigDecimal;

import org.springframework.data.jpa.domain.Specification;

import com.rentbuild.entity.AvailabilityStatus;
import com.rentbuild.entity.City;
import com.rentbuild.entity.Vehicle;
import com.rentbuild.entity.VehicleType;

public final class VehicleSpecifications {

    private VehicleSpecifications() {
    }

    public static Specification<Vehicle> bookable() {
        return (root, query, cb) -> cb.and(
                cb.isTrue(root.get("active")),
                cb.isNull(root.get("deletedAt")),
                cb.equal(root.get("availabilityStatus"), AvailabilityStatus.AVAILABLE));
    }

    public static Specification<Vehicle> hasType(VehicleType type) {
        return (root, query, cb) -> type == null ? null : cb.equal(root.get("type"), type);
    }

    public static Specification<Vehicle> inCity(City city) {
        return (root, query, cb) -> city == null ? null : cb.equal(root.get("city"), city);
    }

    public static Specification<Vehicle> priceAtLeast(BigDecimal min) {
        return (root, query, cb) -> min == null ? null : cb.greaterThanOrEqualTo(root.get("pricePerDay"), min);
    }

    public static Specification<Vehicle> priceAtMost(BigDecimal max) {
        return (root, query, cb) -> max == null ? null : cb.lessThanOrEqualTo(root.get("pricePerDay"), max);
    }
}
