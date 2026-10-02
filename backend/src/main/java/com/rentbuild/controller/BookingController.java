package com.rentbuild.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.rentbuild.dto.BookingRequest;
import com.rentbuild.dto.BookingResponse;
import com.rentbuild.security.CurrentUser;
import com.rentbuild.service.BookingService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookingResponse create(@Valid @RequestBody BookingRequest request, @AuthenticationPrincipal CurrentUser user) {
        return bookingService.create(request, user);
    }

    @GetMapping("/my")
    public List<BookingResponse> mine(@AuthenticationPrincipal CurrentUser user) {
        return bookingService.listForRenter(user);
    }

    @GetMapping("/{id}")
    public BookingResponse get(@PathVariable Long id, @AuthenticationPrincipal CurrentUser user) {
        return bookingService.getForRenter(id, user);
    }

    @PatchMapping("/{id}/cancel")
    public BookingResponse cancel(@PathVariable Long id, @AuthenticationPrincipal CurrentUser user) {
        return bookingService.cancel(id, user);
    }
}
