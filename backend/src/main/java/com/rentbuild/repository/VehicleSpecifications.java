package com.rentbuild.repository;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.springframework.data.jpa.domain.Specification;

import com.rentbuild.entity.AvailabilityStatus;
import com.rentbuild.entity.Booking;
import com.rentbuild.entity.BookingStatus;
import com.rentbuild.entity.City;
import com.rentbuild.entity.Vehicle;
import com.rentbuild.entity.VehicleType;

import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

public final class VehicleSpecifications {

    private VehicleSpecifications() {
    }

    public static Specification<Vehicle> bookable() {
        return (root, query, cb) -> cb.and(
                cb.isTrue(root.get("active")),
                cb.isNull(root.get("deletedAt")),
                cb.equal(root.get("availabilityStatus"), AvailabilityStatus.AVAILABLE),
                cb.isTrue(root.get("owner").get("active")));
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

    public static Specification<Vehicle> freeBetween(LocalDate start, LocalDate end) {
        return (root, query, cb) -> {
            if (start == null || end == null) {
                return null;
            }
            Subquery<Long> booked = query.subquery(Long.class);
            Root<Booking> booking = booked.from(Booking.class);
            booked.select(booking.get("id")).where(
                    cb.equal(booking.get("vehicle"), root),
                    booking.get("status").in(BookingStatus.BLOCKING),
                    cb.lessThanOrEqualTo(booking.get("startDate"), end),
                    cb.greaterThanOrEqualTo(booking.get("endDate"), start));
            return cb.not(cb.exists(booked));
        };
    }
}
