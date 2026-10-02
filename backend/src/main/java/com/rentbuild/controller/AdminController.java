package com.rentbuild.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.rentbuild.dto.AdminUserResponse;
import com.rentbuild.dto.AuditLogResponse;
import com.rentbuild.dto.BookingResponse;
import com.rentbuild.dto.PageResponse;
import com.rentbuild.dto.VehicleResponse;
import com.rentbuild.entity.BookingStatus;
import com.rentbuild.entity.Role;
import com.rentbuild.security.CurrentUser;
import com.rentbuild.service.AdminService;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/users")
    public PageResponse<AdminUserResponse> users(@RequestParam(required = false) Role role,
                                                 @RequestParam(required = false) String q,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "20") int size) {
        return adminService.users(role, q, page, size);
    }

    @PatchMapping("/users/{id}/activate")
    public AdminUserResponse activateUser(@PathVariable Long id, @AuthenticationPrincipal CurrentUser admin) {
        return adminService.setUserActive(id, true, admin);
    }

    @PatchMapping("/users/{id}/deactivate")
    public AdminUserResponse deactivateUser(@PathVariable Long id, @AuthenticationPrincipal CurrentUser admin) {
        return adminService.setUserActive(id, false, admin);
    }

    @GetMapping("/vehicles")
    public PageResponse<VehicleResponse> vehicles(@RequestParam(defaultValue = "0") int page,
                                                  @RequestParam(defaultValue = "20") int size) {
        return adminService.vehicles(page, size);
    }

    @PatchMapping("/vehicles/{id}/activate")
    public VehicleResponse activateVehicle(@PathVariable Long id, @AuthenticationPrincipal CurrentUser admin) {
        return adminService.setVehicleActive(id, true, admin);
    }

    @PatchMapping("/vehicles/{id}/deactivate")
    public VehicleResponse deactivateVehicle(@PathVariable Long id, @AuthenticationPrincipal CurrentUser admin) {
        return adminService.setVehicleActive(id, false, admin);
    }

    @GetMapping("/bookings")
    public PageResponse<BookingResponse> bookings(@RequestParam(required = false) BookingStatus status,
                                                  @RequestParam(defaultValue = "0") int page,
                                                  @RequestParam(defaultValue = "20") int size) {
        return adminService.bookings(status, page, size);
    }

    @GetMapping("/audit-logs")
    public PageResponse<AuditLogResponse> auditLogs(@RequestParam(defaultValue = "0") int page,
                                                    @RequestParam(defaultValue = "30") int size) {
        return adminService.auditLogs(page, size);
    }
}
