package com.rentbuild.service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.rentbuild.dto.VehicleResponse;
import com.rentbuild.entity.Vehicle;
import com.rentbuild.entity.VehiclePhoto;
import com.rentbuild.exception.BadRequestException;
import com.rentbuild.exception.NotFoundException;
import com.rentbuild.repository.VehiclePhotoRepository;
import com.rentbuild.security.CurrentUser;

@Service
public class PhotoService {

    public static final int MAX_PHOTOS = 6;
    public static final long MAX_BYTES = 2L * 1024 * 1024;

    private final VehiclePhotoRepository photoRepository;
    private final VehicleService vehicleService;

    public PhotoService(VehiclePhotoRepository photoRepository, VehicleService vehicleService) {
        this.photoRepository = photoRepository;
        this.vehicleService = vehicleService;
    }

    @Transactional
    public VehicleResponse upload(Long vehicleId, List<MultipartFile> files, CurrentUser user) {
        Vehicle vehicle = vehicleService.loadOwned(vehicleId, user);
        if (files == null || files.isEmpty()) {
            throw BadRequestException.field("files", "Choose at least one photo");
        }
        if (photoRepository.countByVehicleId(vehicleId) + files.size() > MAX_PHOTOS) {
            throw BadRequestException.field("files", "A vehicle can have at most " + MAX_PHOTOS + " photos");
        }

        List<VehiclePhoto> photos = new ArrayList<>();
        int sortOrder = photoRepository.findMaxSortOrder(vehicleId);
        for (MultipartFile file : files) {
            byte[] data = read(file);
            String contentType = detectContentType(data);
            if (contentType == null) {
                throw BadRequestException.field("files", "Only JPG, PNG or WEBP images are allowed");
            }
            photos.add(new VehiclePhoto(vehicle, contentType, data, ++sortOrder));
        }
        photoRepository.saveAll(photos);
        return vehicleService.toResponse(vehicle);
    }

    @Transactional
    public VehicleResponse delete(Long vehicleId, Long photoId, CurrentUser user) {
        Vehicle vehicle = vehicleService.loadOwned(vehicleId, user);
        VehiclePhoto photo = photoRepository.findByIdAndVehicleId(photoId, vehicleId)
                .orElseThrow(() -> new NotFoundException("Photo not found"));
        photoRepository.delete(photo);
        photoRepository.flush();
        return vehicleService.toResponse(vehicle);
    }

    @Transactional(readOnly = true)
    public VehiclePhoto get(Long photoId) {
        return photoRepository.findById(photoId).orElseThrow(() -> new NotFoundException("Photo not found"));
    }

    public static String detectContentType(byte[] data) {
        if (data.length >= 3 && (data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8 && (data[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (data.length >= 8 && (data[0] & 0xFF) == 0x89 && data[1] == 'P' && data[2] == 'N' && data[3] == 'G'
                && data[4] == 0x0D && data[5] == 0x0A && data[6] == 0x1A && data[7] == 0x0A) {
            return "image/png";
        }
        if (data.length >= 12 && data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F'
                && data[8] == 'W' && data[9] == 'E' && data[10] == 'B' && data[11] == 'P') {
            return "image/webp";
        }
        return null;
    }

    private byte[] read(MultipartFile file) {
        if (file.isEmpty()) {
            throw BadRequestException.field("files", "One of the files is empty");
        }
        if (file.getSize() > MAX_BYTES) {
            throw BadRequestException.field("files", "Each photo must be 2 MB or smaller");
        }
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw BadRequestException.field("files", "Could not read the uploaded file");
        }
    }
}
