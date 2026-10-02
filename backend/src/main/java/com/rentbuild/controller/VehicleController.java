package com.rentbuild.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.rentbuild.dto.PageResponse;
import com.rentbuild.dto.VehicleResponse;
import com.rentbuild.dto.VehicleSearchParams;
import com.rentbuild.service.VehicleService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/vehicles")
public class VehicleController {

    private final VehicleService vehicleService;

    public VehicleController(VehicleService vehicleService) {
        this.vehicleService = vehicleService;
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
}
