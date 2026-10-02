package com.rentbuild.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import com.rentbuild.entity.Role;
import com.rentbuild.exception.BadRequestException;
import com.rentbuild.repository.VehiclePhotoRepository;
import com.rentbuild.security.CurrentUser;

@ExtendWith(MockitoExtension.class)
class PhotoServiceTest {

    private static final CurrentUser OWNER = new CurrentUser(1L, "o@test.sa", "Owner", Role.OWNER);

    @Mock
    private VehiclePhotoRepository photoRepository;
    @Mock
    private VehicleService vehicleService;
    @InjectMocks
    private PhotoService photoService;

    @Test
    void detectsJpegPngAndWebpBySignature() {
        assertThat(PhotoService.detectContentType(bytes(0xFF, 0xD8, 0xFF, 0xE0))).isEqualTo("image/jpeg");
        assertThat(PhotoService.detectContentType(bytes(0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)))
                .isEqualTo("image/png");
        assertThat(PhotoService.detectContentType(bytes('R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P')))
                .isEqualTo("image/webp");
    }

    @Test
    void rejectsFilesThatOnlyPretendToBeImages() {
        assertThat(PhotoService.detectContentType("<html>hello</html>".getBytes())).isNull();
        assertThat(PhotoService.detectContentType(bytes('G', 'I', 'F', '8', '9', 'a'))).isNull();
        assertThat(PhotoService.detectContentType(new byte[0])).isNull();
    }

    @Test
    void uploadRejectsMoreThanSixPhotos() {
        when(photoRepository.countByVehicleId(5L)).thenReturn(5L);
        List<MultipartFile> files = List.of(jpeg("a.jpg"), jpeg("b.jpg"));

        assertThatThrownBy(() -> photoService.upload(5L, files, OWNER))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("A vehicle can have at most 6 photos");
    }

    @Test
    void uploadRejectsEmptyList() {
        assertThatThrownBy(() -> photoService.upload(5L, Collections.emptyList(), OWNER))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Choose at least one photo");
    }

    @Test
    void uploadRejectsOversizedFile() {
        when(photoRepository.countByVehicleId(5L)).thenReturn(0L);
        byte[] big = new byte[(int) PhotoService.MAX_BYTES + 1];
        big[0] = (byte) 0xFF;
        big[1] = (byte) 0xD8;
        big[2] = (byte) 0xFF;
        MultipartFile file = new MockMultipartFile("files", "big.jpg", "image/jpeg", big);

        assertThatThrownBy(() -> photoService.upload(5L, List.of(file), OWNER))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Each photo must be 2 MB or smaller");
    }

    @Test
    void uploadRejectsDisguisedFile() {
        when(photoRepository.countByVehicleId(5L)).thenReturn(0L);
        MultipartFile fake = new MockMultipartFile("files", "photo.png", "image/png", "not an image".getBytes());

        assertThatThrownBy(() -> photoService.upload(5L, List.of(fake), OWNER))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Only JPG, PNG or WEBP images are allowed");
    }

    private MultipartFile jpeg(String name) {
        return new MockMultipartFile("files", name, "image/jpeg", bytes(0xFF, 0xD8, 0xFF, 0xE0, 1, 2, 3));
    }

    private static byte[] bytes(int... values) {
        byte[] result = new byte[values.length];
        for (int i = 0; i < values.length; i++) {
            result[i] = (byte) values[i];
        }
        return result;
    }
}
