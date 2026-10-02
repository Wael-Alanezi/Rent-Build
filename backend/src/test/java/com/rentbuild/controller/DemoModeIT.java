package com.rentbuild.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;

import com.rentbuild.entity.Role;
import com.rentbuild.entity.User;
import com.rentbuild.support.IntegrationTest;

@TestPropertySource(properties = "app.demo-mode=true")
class DemoModeIT extends IntegrationTest {

    @Test
    void demoAccountsAreProtectedButOthersAreNot() throws Exception {
        String adminToken = bearer(createUser(Role.ADMIN));
        User demoRenter = createUser(Role.RENTER);
        demoRenter.setDemoProtected(true);
        userRepository.save(demoRenter);
        User regular = createUser(Role.RENTER);

        mockMvc.perform(patch("/api/admin/users/" + demoRenter.getId() + "/deactivate").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "Demo accounts cannot be deactivated on the public demo. Register a new account to try this feature"));
        mockMvc.perform(patch("/api/admin/users/" + regular.getId() + "/deactivate").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
    }
}
