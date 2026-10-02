package com.rentbuild.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.rentbuild.entity.City;
import com.rentbuild.entity.Role;
import com.rentbuild.entity.User;
import com.rentbuild.support.IntegrationTest;

@TestPropertySource(properties = "app.search.count-limit=3")
class VehicleSearchCapIT extends IntegrationTest {

    @Test
    void exactlyTheCapIsAnExactTotal() throws Exception {
        createVehicles(913000, 3);

        mockMvc.perform(band(913000).param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approximate").value(false))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.hasNext").value(true));
    }

    @Test
    void oneMoreThanTheCapIsApproximate() throws Exception {
        createVehicles(914000, 4);

        mockMvc.perform(band(914000).param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approximate").value(true))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.hasNext").value(true));
    }

    @Test
    void exactlyFullLastPageHasNoNextPage() throws Exception {
        createVehicles(915000, 4);

        mockMvc.perform(band(915000).param("size", "2").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.hasNext").value(false));
    }

    @Test
    void smallResultSetsKeepExactTotals() throws Exception {
        createVehicles(916000, 2);

        mockMvc.perform(band(916000))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approximate").value(false))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.hasNext").value(false));
    }

    private void createVehicles(int basePrice, int count) {
        User owner = createUser(Role.OWNER);
        for (int i = 0; i < count; i++) {
            createVehicle(owner, basePrice + i, City.DAMMAM);
        }
    }

    private MockHttpServletRequestBuilder band(int basePrice) {
        return get("/api/vehicles")
                .param("minPrice", String.valueOf(basePrice))
                .param("maxPrice", String.valueOf(basePrice + 999));
    }
}
