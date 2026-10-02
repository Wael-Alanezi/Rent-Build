package com.rentbuild.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;

public record BookingRequest(
        @NotNull(message = "Vehicle is required")
        Long vehicleId,

        @NotNull(message = "Start date is required")
        LocalDate startDate,

        @NotNull(message = "End date is required")
        LocalDate endDate) {
}
