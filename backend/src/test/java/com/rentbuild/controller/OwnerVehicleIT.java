package com.rentbuild.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;

import com.rentbuild.entity.Role;
import com.rentbuild.entity.User;
import com.rentbuild.support.IntegrationTest;

class OwnerVehicleIT extends IntegrationTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 13};

    private User owner;
    private String ownerToken;

    @BeforeEach
    void setUp() {
        owner = createUser(Role.OWNER);
        ownerToken = bearer(owner);
    }

    @Test
    void ownerCreatesEditsTogglesAndDeletesListing() throws Exception {
        long id = createVehicle(ownerToken);

        mockMvc.perform(get("/api/owner/vehicles").header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(id))
                .andExpect(jsonPath("$[0].typeLabel").value("Excavator"))
                .andExpect(jsonPath("$[0].cityLabel").value("Riyadh"))
                .andExpect(jsonPath("$[0].owner.name").value(owner.getName()));

        Map<String, Object> changed = vehicleBody();
        changed.put("pricePerDay", 1550.50);
        mockMvc.perform(put("/api/owner/vehicles/" + id).header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .contentType(MediaType.APPLICATION_JSON).content(json(changed)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pricePerDay").value(1550.50));

        mockMvc.perform(patch("/api/owner/vehicles/" + id + "/availability").header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"UNAVAILABLE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availabilityStatus").value("UNAVAILABLE"));

        mockMvc.perform(delete("/api/owner/vehicles/" + id).header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/owner/vehicles").header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/owner/vehicles/" + id).header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void validationErrorsAreReturnedPerField() throws Exception {
        Map<String, Object> body = vehicleBody();
        body.put("model", "");
        body.put("pricePerDay", 10);
        body.put("description", "too short");
        body.put("minRentalDays", 0);
        body.remove("city");

        mockMvc.perform(post("/api/owner/vehicles").header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .contentType(MediaType.APPLICATION_JSON).content(json(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.model").value("Model is required"))
                .andExpect(jsonPath("$.fieldErrors.pricePerDay").value("Price per day must be at least 50 SAR"))
                .andExpect(jsonPath("$.fieldErrors.description").exists())
                .andExpect(jsonPath("$.fieldErrors.minRentalDays").value("Minimum rental must be at least 1 day"))
                .andExpect(jsonPath("$.fieldErrors.city").value("Choose a city"));
    }

    @Test
    void unknownEnumValueNamesTheField() throws Exception {
        Map<String, Object> body = vehicleBody();
        body.put("type", "SPACESHIP");

        mockMvc.perform(post("/api/owner/vehicles").header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .contentType(MediaType.APPLICATION_JSON).content(json(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.type").value("Invalid value for type"));
    }

    @Test
    void anotherOwnerCannotTouchTheListing() throws Exception {
        long id = createVehicle(ownerToken);
        String otherToken = bearer(createUser(Role.OWNER));

        mockMvc.perform(put("/api/owner/vehicles/" + id).header(HttpHeaders.AUTHORIZATION, otherToken)
                        .contentType(MediaType.APPLICATION_JSON).content(json(vehicleBody())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You can only manage your own vehicles"));
        mockMvc.perform(delete("/api/owner/vehicles/" + id).header(HttpHeaders.AUTHORIZATION, otherToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(multipart("/api/owner/vehicles/" + id + "/photos").file(png())
                        .header(HttpHeaders.AUTHORIZATION, otherToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void renterCannotCreateListing() throws Exception {
        mockMvc.perform(post("/api/owner/vehicles").header(HttpHeaders.AUTHORIZATION, bearer(createUser(Role.RENTER)))
                        .contentType(MediaType.APPLICATION_JSON).content(json(vehicleBody())))
                .andExpect(status().isForbidden());
    }

    @Test
    void photoUploadServeAndDelete() throws Exception {
        long id = createVehicle(ownerToken);

        String body = mockMvc.perform(multipart("/api/owner/vehicles/" + id + "/photos").file(png())
                        .header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photoIds.length()").value(1))
                .andReturn().getResponse().getContentAsString();
        long photoId = jsonMapper.readTree(body).get("photoIds").get(0).asLong();

        mockMvc.perform(get("/api/photos/" + photoId))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, org.hamcrest.Matchers.containsString("max-age")))
                .andExpect(content().bytes(PNG));

        mockMvc.perform(delete("/api/owner/vehicles/" + id + "/photos/" + photoId)
                        .header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photoIds.length()").value(0));
        mockMvc.perform(get("/api/photos/" + photoId)).andExpect(status().isNotFound());
    }

    @Test
    void disguisedFileIsRejected() throws Exception {
        long id = createVehicle(ownerToken);
        MockMultipartFile fake = new MockMultipartFile("files", "virus.png", "image/png", "MZ fake exe".getBytes());

        mockMvc.perform(multipart("/api/owner/vehicles/" + id + "/photos").file(fake)
                        .header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.files").value("Only JPG, PNG or WEBP images are allowed"));
    }

    @Test
    void oversizedFileIsRejected() throws Exception {
        long id = createVehicle(ownerToken);
        byte[] big = new byte[2 * 1024 * 1024 + 10];
        System.arraycopy(PNG, 0, big, 0, PNG.length);

        mockMvc.perform(multipart("/api/owner/vehicles/" + id + "/photos")
                        .file(new MockMultipartFile("files", "big.png", "image/png", big))
                        .header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Each photo must be 2 MB or smaller"));
    }

    @Test
    void seventhPhotoIsRejected() throws Exception {
        long id = createVehicle(ownerToken);
        var request = multipart("/api/owner/vehicles/" + id + "/photos");
        for (int i = 0; i < 6; i++) {
            request.file(png());
        }
        mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, ownerToken)).andExpect(status().isOk());

        mockMvc.perform(multipart("/api/owner/vehicles/" + id + "/photos").file(png())
                        .header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("A vehicle can have at most 6 photos"));
    }

    @Test
    void metaListsTypesAndCities() throws Exception {
        String body = mockMvc.perform(get("/api/meta"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(jsonMapper.readTree(body).get("vehicleTypes").size()).isEqualTo(10);
        assertThat(jsonMapper.readTree(body).get("cities").size()).isEqualTo(6);
    }

    private long createVehicle(String token) throws Exception {
        String body = mockMvc.perform(post("/api/owner/vehicles").header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON).content(json(vehicleBody())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.availabilityStatus").value("AVAILABLE"))
                .andReturn().getResponse().getContentAsString();
        return jsonMapper.readTree(body).get("id").asLong();
    }

    private Map<String, Object> vehicleBody() {
        Map<String, Object> body = new HashMap<>();
        body.put("type", "EXCAVATOR");
        body.put("model", "Caterpillar 320 GC");
        body.put("description", "Reliable excavator for foundations and trenching");
        body.put("pricePerDay", 1450);
        body.put("city", "RIYADH");
        body.put("area", "Al Malqa");
        body.put("manufactureYear", 2021);
        body.put("capacity", "20 t");
        body.put("minRentalDays", 2);
        return body;
    }

    private MockMultipartFile png() {
        return new MockMultipartFile("files", "photo.png", "image/png", PNG);
    }
}
