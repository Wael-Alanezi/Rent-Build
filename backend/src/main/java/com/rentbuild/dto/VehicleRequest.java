package com.rentbuild.dto;

import java.math.BigDecimal;

import com.rentbuild.entity.City;
import com.rentbuild.entity.VehicleType;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record VehicleRequest(
        @NotNull(message = "Choose a vehicle type")
        VehicleType type,

        @NotBlank(message = "Model is required")
        @Size(max = 100, message = "Model must be at most 100 characters")
        String model,

        @NotBlank(message = "Description is required")
        @Size(min = 20, max = 2000, message = "Description must be between 20 and 2000 characters")
        String description,

        @NotNull(message = "Price per day is required")
        @DecimalMin(value = "50.00", message = "Price per day must be at least 50 SAR")
        @DecimalMax(value = "100000.00", message = "Price per day must be at most 100,000 SAR")
        @Digits(integer = 6, fraction = 2, message = "Price can have at most 2 decimal places")
        BigDecimal pricePerDay,

        @NotNull(message = "Choose a city")
        City city,

        @NotBlank(message = "Area is required")
        @Size(max = 100, message = "Area must be at most 100 characters")
        String area,

        @NotNull(message = "Manufacture year is required")
        @Min(value = 1980, message = "Manufacture year must be 1980 or later")
        @Max(value = 2030, message = "Manufacture year is not valid")
        Integer manufactureYear,

        @Size(max = 60, message = "Capacity must be at most 60 characters")
        String capacity,

        @NotNull(message = "Minimum rental days is required")
        @Min(value = 1, message = "Minimum rental must be at least 1 day")
        @Max(value = 365, message = "Minimum rental must be at most 365 days")
        Integer minRentalDays) {
}
