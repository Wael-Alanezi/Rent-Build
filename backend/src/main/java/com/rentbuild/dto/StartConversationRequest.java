package com.rentbuild.dto;

import jakarta.validation.constraints.NotNull;

public record StartConversationRequest(
        @NotNull(message = "Vehicle is required")
        Long vehicleId) {
}
