package com.rentbuild.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.rentbuild.dto.AvailabilityRequest;
import com.rentbuild.dto.VehicleRequest;
import com.rentbuild.dto.VehicleResponse;
import com.rentbuild.security.CurrentUser;
import com.rentbuild.service.PhotoService;
import com.rentbuild.service.VehicleService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/owner/vehicles")
public class OwnerVehicleController {

    private final VehicleService vehicleService;
    private final PhotoService photoService;

    public OwnerVehicleController(VehicleService vehicleService, PhotoService photoService) {
        this.vehicleService = vehicleService;
        this.photoService = photoService;
    }

    @GetMapping
    public List<VehicleResponse> list(@AuthenticationPrincipal CurrentUser user) {
        return vehicleService.listMine(user);
    }

    @GetMapping("/{id}")
    public VehicleResponse get(@PathVariable Long id, @AuthenticationPrincipal CurrentUser user) {
        return vehicleService.getMine(id, user);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VehicleResponse create(@Valid @RequestBody VehicleRequest request, @AuthenticationPrincipal CurrentUser user) {
        return vehicleService.create(request, user);
    }

    @PutMapping("/{id}")
    public VehicleResponse update(@PathVariable Long id, @Valid @RequestBody VehicleRequest request,
                                  @AuthenticationPrincipal CurrentUser user) {
        return vehicleService.update(id, request, user);
    }

    @PatchMapping("/{id}/availability")
    public VehicleResponse setAvailability(@PathVariable Long id, @Valid @RequestBody AvailabilityRequest request,
                                           @AuthenticationPrincipal CurrentUser user) {
        return vehicleService.setAvailability(id, request.status(), user);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, @AuthenticationPrincipal CurrentUser user) {
        vehicleService.delete(id, user);
    }

    @PostMapping(value = "/{id}/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public VehicleResponse uploadPhotos(@PathVariable Long id, @RequestParam("files") List<MultipartFile> files,
                                        @AuthenticationPrincipal CurrentUser user) {
        return photoService.upload(id, files, user);
    }

    @DeleteMapping("/{id}/photos/{photoId}")
    public VehicleResponse deletePhoto(@PathVariable Long id, @PathVariable Long photoId,
                                       @AuthenticationPrincipal CurrentUser user) {
        return photoService.delete(id, photoId, user);
    }
}
