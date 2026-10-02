package com.rentbuild.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;

import com.rentbuild.entity.AuditAction;
import com.rentbuild.entity.AuditLog;
import com.rentbuild.entity.City;
import com.rentbuild.entity.Role;
import com.rentbuild.entity.User;
import com.rentbuild.entity.Vehicle;
import com.rentbuild.repository.AuditLogRepository;
import com.rentbuild.service.AuditService;
import com.rentbuild.support.IntegrationTest;

class AdminIT extends IntegrationTest {

    @Autowired
    private AuditLogRepository auditLogRepository;

    private User admin;
    private String adminToken;

    @BeforeEach
    void setUp() {
        admin = createUser(Role.ADMIN);
        adminToken = bearer(admin);
    }

    @Test
    void deactivatedUserIsLockedOutImmediatelyAndAudited() throws Exception {
        User renter = createUser(Role.RENTER);
        String renterToken = bearer(renter);
        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, renterToken)).andExpect(status().isOk());

        mockMvc.perform(patch("/api/admin/users/" + renter.getId() + "/deactivate").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, renterToken))
                .andExpect(status().isUnauthorized());
        assertThat(auditLogRepository.findByEntityTypeAndEntityIdOrderByIdAsc(AuditService.USER, renter.getId()))
                .extracting(AuditLog::getAction)
                .containsExactly(AuditAction.USER_DEACTIVATED);

        mockMvc.perform(patch("/api/admin/users/" + renter.getId() + "/activate").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(jsonPath("$.active").value(true));
        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, renterToken)).andExpect(status().isOk());
    }

    @Test
    void deactivatingOwnerHidesTheirListings() throws Exception {
        User owner = createUser(Role.OWNER);
        Vehicle vehicle = createVehicle(owner, 456789, City.MADINAH);
        mockMvc.perform(get("/api/vehicles/" + vehicle.getId())).andExpect(status().isOk());

        mockMvc.perform(patch("/api/admin/users/" + owner.getId() + "/deactivate").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/vehicles/" + vehicle.getId())).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/vehicles").param("minPrice", "456789").param("maxPrice", "456789"))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void adminCannotDeactivateSelfOrOtherAdmins() throws Exception {
        mockMvc.perform(patch("/api/admin/users/" + admin.getId() + "/deactivate").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("You cannot deactivate your own account"));
        User other = createUser(Role.ADMIN);
        mockMvc.perform(patch("/api/admin/users/" + other.getId() + "/deactivate").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isConflict());
    }

    @Test
    void hiddenListingDisappearsFromPublicViewAndIsAudited() throws Exception {
        Vehicle vehicle = createVehicle(createUser(Role.OWNER));

        mockMvc.perform(patch("/api/admin/vehicles/" + vehicle.getId() + "/deactivate").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        mockMvc.perform(get("/api/vehicles/" + vehicle.getId())).andExpect(status().isNotFound());
        assertThat(auditLogRepository.findByEntityTypeAndEntityIdOrderByIdAsc(AuditService.VEHICLE, vehicle.getId()))
                .extracting(AuditLog::getAction)
                .containsExactly(AuditAction.LISTING_DEACTIVATED);

        mockMvc.perform(patch("/api/admin/vehicles/" + vehicle.getId() + "/activate").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(jsonPath("$.active").value(true));
        mockMvc.perform(get("/api/vehicles/" + vehicle.getId())).andExpect(status().isOk());
    }

    @Test
    void listsArePagedAndFilterable() throws Exception {
        User owner = createUser(Role.OWNER);
        createVehicle(owner);

        mockMvc.perform(get("/api/admin/users").param("role", "OWNER").param("q", owner.getEmail())
                        .header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].email").value(owner.getEmail()));
        mockMvc.perform(get("/api/admin/vehicles").param("size", "2").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.content.length()").value(2));
        mockMvc.perform(get("/api/admin/bookings").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0));
        mockMvc.perform(get("/api/admin/audit-logs").param("size", "500").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(50));
    }

    @Test
    void nonAdminsAreForbidden() throws Exception {
        mockMvc.perform(get("/api/admin/audit-logs").header(HttpHeaders.AUTHORIZATION, bearer(createUser(Role.OWNER))))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/admin/users/1/deactivate").header(HttpHeaders.AUTHORIZATION, bearer(createUser(Role.RENTER))))
                .andExpect(status().isForbidden());
    }
}
