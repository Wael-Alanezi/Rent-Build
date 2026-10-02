package com.rentbuild.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;

import com.rentbuild.entity.City;
import com.rentbuild.entity.VehicleType;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;

public record VehicleSearchParams(
        VehicleType type,
        City city,
        @DecimalMin(value = "0", message = "Minimum price cannot be negative") BigDecimal minPrice,
        @DecimalMin(value = "0", message = "Maximum price cannot be negative") BigDecimal maxPrice,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
        SortOption sort,
        @Min(value = 0, message = "Page cannot be negative") Integer page,
        @Min(value = 1, message = "Size must be at least 1") Integer size) {

    public static final int DEFAULT_SIZE = 12;
    public static final int MAX_SIZE = 50;

    public enum SortOption {
        NEWEST,
        PRICE_ASC,
        PRICE_DESC
    }

    public int pageOrDefault() {
        return page == null ? 0 : page;
    }

    public int sizeOrDefault() {
        return size == null ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
    }

    public SortOption sortOrDefault() {
        return sort == null ? SortOption.NEWEST : sort;
    }
}
