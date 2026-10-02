package com.rentbuild.dto;

import java.math.BigDecimal;

public record AvailabilityResponse(boolean available, int days, BigDecimal pricePerDay, BigDecimal totalCost,
                                   String message) {
}
