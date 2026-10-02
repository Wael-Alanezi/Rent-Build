package com.rentbuild.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

import com.rentbuild.entity.AvailabilityStatus;
import com.rentbuild.entity.City;
import com.rentbuild.entity.Role;
import com.rentbuild.entity.User;
import com.rentbuild.entity.Vehicle;
import com.rentbuild.entity.VehicleType;
import com.rentbuild.repository.VehicleRepository;
import com.rentbuild.support.IntegrationTest;

class VehicleSearchIT extends IntegrationTest {

    private static final AtomicInteger NEXT_BAND = new AtomicInteger();

    @Autowired
    private VehicleRepository vehicleRepository;

    private int base;
    private Vehicle excavatorRiyadh;
    private Vehicle excavatorJeddah;
    private Vehicle craneRiyadh;
    private Vehicle hidden;
    private Vehicle deleted;
    private Vehicle unavailable;

    @BeforeEach
    void setUp() {
        base = 200000 + NEXT_BAND.getAndIncrement() * 1000;
        User owner = createUser(Role.OWNER);
        excavatorRiyadh = save(owner, VehicleType.EXCAVATOR, City.RIYADH, base + 100);
        excavatorJeddah = save(owner, VehicleType.EXCAVATOR, City.JEDDAH, base + 300);
        craneRiyadh = save(owner, VehicleType.MOBILE_CRANE, City.RIYADH, base + 200);
        save(owner, VehicleType.FORKLIFT, City.DAMMAM, base + 400);
        save(owner, VehicleType.FORKLIFT, City.DAMMAM, base + 500);

        hidden = save(owner, VehicleType.EXCAVATOR, City.RIYADH, base + 150);
        hidden.setActive(false);
        deleted = save(owner, VehicleType.EXCAVATOR, City.RIYADH, base + 160);
        deleted.setDeletedAt(LocalDateTime.now());
        unavailable = save(owner, VehicleType.EXCAVATOR, City.RIYADH, base + 170);
        unavailable.setAvailabilityStatus(AvailabilityStatus.UNAVAILABLE);
        vehicleRepository.saveAll(List.of(hidden, deleted, unavailable));
    }

    @Test
    void priceRangeOnlyReturnsBookableVehicles() throws Exception {
        inRange().andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.content[*].id", Matchers.not(Matchers.hasItem(hidden.getId().intValue()))))
                .andExpect(jsonPath("$.content[*].id", Matchers.not(Matchers.hasItem(deleted.getId().intValue()))))
                .andExpect(jsonPath("$.content[*].id", Matchers.not(Matchers.hasItem(unavailable.getId().intValue()))));
    }

    @Test
    void filterByType() throws Exception {
        inRange("type", "EXCAVATOR")
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].type", Matchers.everyItem(Matchers.is("EXCAVATOR"))));
    }

    @Test
    void filterByCity() throws Exception {
        inRange("city", "RIYADH")
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].id", Matchers.containsInAnyOrder(
                        excavatorRiyadh.getId().intValue(), craneRiyadh.getId().intValue())));
    }

    @Test
    void filterByTypeAndCity() throws Exception {
        inRange("type", "EXCAVATOR", "city", "JEDDAH")
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(excavatorJeddah.getId()));
    }

    @Test
    void narrowPriceRange() throws Exception {
        mockMvc.perform(get("/api/vehicles").param("minPrice", String.valueOf(base + 150))
                        .param("maxPrice", String.valueOf(base + 350)))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void sortByPriceAscendingAndDescending() throws Exception {
        inRange("sort", "PRICE_ASC")
                .andExpect(jsonPath("$.content[0].id").value(excavatorRiyadh.getId()))
                .andExpect(jsonPath("$.content[1].id").value(craneRiyadh.getId()));
        inRange("sort", "PRICE_DESC")
                .andExpect(jsonPath("$.content[4].id").value(excavatorRiyadh.getId()));
    }

    @Test
    void pagination() throws Exception {
        inRange("size", "2", "page", "1", "sort", "PRICE_ASC")
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].id").value(excavatorJeddah.getId()));
    }

    @Test
    void pageSizeIsCappedAtFifty() throws Exception {
        mockMvc.perform(get("/api/vehicles").param("size", "500"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(50));
    }

    @Test
    void invalidFiltersReturnFieldErrors() throws Exception {
        mockMvc.perform(get("/api/vehicles").param("type", "SPACESHIP"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.type").value("Invalid value for type"));
        mockMvc.perform(get("/api/vehicles").param("minPrice", "500").param("maxPrice", "100"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.maxPrice").value("Maximum price must be greater than minimum price"));
        mockMvc.perform(get("/api/vehicles").param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.page").value("Page cannot be negative"));
    }

    @Test
    void detailsHideRemovedListings() throws Exception {
        mockMvc.perform(get("/api/vehicles/" + excavatorRiyadh.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.model").value(excavatorRiyadh.getModel()));
        mockMvc.perform(get("/api/vehicles/" + unavailable.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availabilityStatus").value("UNAVAILABLE"));
        mockMvc.perform(get("/api/vehicles/" + hidden.getId())).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/vehicles/" + deleted.getId())).andExpect(status().isNotFound());
    }

    @Test
    void compareReturnsVehiclesInRequestedOrder() throws Exception {
        mockMvc.perform(get("/api/vehicles/compare")
                        .param("ids", craneRiyadh.getId() + "," + excavatorRiyadh.getId() + "," + excavatorJeddah.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].id").value(craneRiyadh.getId()))
                .andExpect(jsonPath("$[1].id").value(excavatorRiyadh.getId()));
    }

    @Test
    void compareNeedsTwoToFourVehicles() throws Exception {
        long a = excavatorRiyadh.getId();
        mockMvc.perform(get("/api/vehicles/compare").param("ids", String.valueOf(a)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Choose 2 to 4 different vehicles to compare"));
        mockMvc.perform(get("/api/vehicles/compare").param("ids", a + "," + a))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/vehicles/compare").param("ids", "1,2,3,4,5"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/vehicles/compare").param("ids", a + "," + hidden.getId()))
                .andExpect(status().isNotFound());
    }

    private ResultActions inRange(String... extra) throws Exception {
        var request = get("/api/vehicles").param("minPrice", String.valueOf(base))
                .param("maxPrice", String.valueOf(base + 999));
        for (int i = 0; i < extra.length; i += 2) {
            request.param(extra[i], extra[i + 1]);
        }
        return mockMvc.perform(request);
    }

    private Vehicle save(User owner, VehicleType type, City city, int price) {
        Vehicle vehicle = new Vehicle(owner);
        vehicle.setType(type);
        vehicle.setModel(type.getLabel() + " " + price);
        vehicle.setDescription("Test vehicle used by the search integration test");
        vehicle.setPricePerDay(BigDecimal.valueOf(price));
        vehicle.setCity(city);
        vehicle.setArea("Test area");
        vehicle.setManufactureYear(2020);
        return vehicleRepository.save(vehicle);
    }
}
