package com.rentbuild.dto;

import com.rentbuild.entity.AvailabilityStatus;

import jakarta.validation.constraints.NotNull;

public record AvailabilityRequest(
        @NotNull(message = "Status is required")
        AvailabilityStatus status) {
}
