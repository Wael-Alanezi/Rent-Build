package com.rentbuild.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.rentbuild.entity.Booking;
import com.rentbuild.entity.BookingStatus;
import com.rentbuild.entity.Vehicle;

public record BookingResponse(
        Long id,
        VehicleSummary vehicle,
        PersonSummary renter,
        LocalDate startDate,
        LocalDate endDate,
        int days,
        BigDecimal pricePerDay,
        BigDecimal totalCost,
        BookingStatus status,
        String paymentStatus,
        LocalDateTime approvedUntil,
        LocalDateTime decidedAt,
        LocalDateTime createdAt) {

    public record VehicleSummary(Long id, String model, String typeLabel, String cityLabel, String area,
                                 Long photoId, PersonSummary owner) {
    }

    public record PersonSummary(Long id, String name) {
    }

    public static BookingResponse from(Booking booking, Long photoId) {
        Vehicle v = booking.getVehicle();
        VehicleSummary vehicle = new VehicleSummary(v.getId(), v.getModel(), v.getType().getLabel(),
                v.getCity().getLabel(), v.getArea(), photoId,
                new PersonSummary(v.getOwner().getId(), v.getOwner().getName()));
        return new BookingResponse(booking.getId(), vehicle,
                new PersonSummary(booking.getRenter().getId(), booking.getRenter().getName()),
                booking.getStartDate(), booking.getEndDate(), booking.getDays(), booking.getPricePerDay(),
                booking.getTotalCost(), booking.getStatus(),
                booking.getStatus() == BookingStatus.CONFIRMED ? "PAID" : "UNPAID",
                booking.getApprovedUntil(), booking.getDecidedAt(), booking.getCreatedAt());
    }
}
