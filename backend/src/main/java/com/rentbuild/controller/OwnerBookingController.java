package com.rentbuild.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.rentbuild.dto.BookingResponse;
import com.rentbuild.entity.BookingStatus;
import com.rentbuild.security.CurrentUser;
import com.rentbuild.service.BookingService;

@RestController
@RequestMapping("/api/owner/bookings")
public class OwnerBookingController {

    private final BookingService bookingService;

    public OwnerBookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @GetMapping
    public List<BookingResponse> list(@RequestParam(required = false) BookingStatus status,
                                      @AuthenticationPrincipal CurrentUser user) {
        return bookingService.listForOwner(user, status);
    }

    @PatchMapping("/{id}/approve")
    public BookingResponse approve(@PathVariable Long id, @AuthenticationPrincipal CurrentUser user) {
        return bookingService.approve(id, user);
    }

    @PatchMapping("/{id}/reject")
    public BookingResponse reject(@PathVariable Long id, @AuthenticationPrincipal CurrentUser user) {
        return bookingService.reject(id, user);
    }
}
