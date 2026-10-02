package com.rentbuild.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.rentbuild.dto.AvailabilityResponse;
import com.rentbuild.dto.DateRange;
import com.rentbuild.dto.PageResponse;
import com.rentbuild.dto.VehicleResponse;
import com.rentbuild.dto.VehicleSearchParams;
import com.rentbuild.service.BookingService;
import com.rentbuild.service.VehicleService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/vehicles")
public class VehicleController {

    private final VehicleService vehicleService;
    private final BookingService bookingService;

    public VehicleController(VehicleService vehicleService, BookingService bookingService) {
        this.vehicleService = vehicleService;
        this.bookingService = bookingService;
    }

    @GetMapping
    public PageResponse<VehicleResponse> search(@Valid VehicleSearchParams params) {
        return vehicleService.search(params);
    }

    @GetMapping("/compare")
    public List<VehicleResponse> compare(@RequestParam List<Long> ids) {
        return vehicleService.compare(ids);
    }

    @GetMapping("/{id}")
    public VehicleResponse get(@PathVariable Long id) {
        return vehicleService.getPublic(id);
    }

    @GetMapping("/{id}/availability")
    public AvailabilityResponse availability(@PathVariable Long id,
                                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return bookingService.checkAvailability(id, startDate, endDate);
    }

    @GetMapping("/{id}/booked-ranges")
    public List<DateRange> bookedRanges(@PathVariable Long id) {
        return bookingService.bookedRanges(id);
    }
}
