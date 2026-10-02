package com.rentbuild.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.rentbuild.entity.Role;
import com.rentbuild.entity.User;
import com.rentbuild.support.IntegrationTest;

class AuthIT extends IntegrationTest {

    @Test
    void registerCreatesAccountAndReturnsToken() throws Exception {
        String email = "new-" + UUID.randomUUID() + "@test.sa";

        register(Map.of("name", "Sara Owner", "email", email, "phone", "+966511112222",
                "password", "Secret123", "role", "OWNER"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(jsonPath("$.user.role").value("OWNER"))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist());
    }

    @Test
    void registerValidationReturnsFieldErrors() throws Exception {
        register(Map.of("name", "", "email", "not-an-email", "phone", "12", "password", "short", "role", "ADMIN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Please correct the highlighted fields"))
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.email").value("Enter a valid email address"))
                .andExpect(jsonPath("$.fieldErrors.phone").exists())
                .andExpect(jsonPath("$.fieldErrors.password")
                        .value("Password must be 8 to 72 characters and include a letter and a number"))
                .andExpect(jsonPath("$.fieldErrors.role").value("Account type must be OWNER or RENTER"));
    }

    @Test
    void registerWithDuplicateEmailIsConflict() throws Exception {
        User existing = createUser(Role.RENTER);

        register(Map.of("name", "Copy", "email", existing.getEmail().toUpperCase(), "phone", "+966511112222",
                "password", "Secret123", "role", "RENTER"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("An account with this email already exists"));
    }

    @Test
    void loginReturnsTokenThatWorksForMe() throws Exception {
        User user = createUser(Role.RENTER);

        String body = login(user.getEmail(), PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("RENTER"))
                .andReturn().getResponse().getContentAsString();
        String token = jsonMapper.readTree(body).get("token").asString();

        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(user.getId()))
                .andExpect(jsonPath("$.role").value("RENTER"));
    }

    @Test
    void loginWithWrongPasswordIsUnauthorized() throws Exception {
        User user = createUser(Role.OWNER);

        login(user.getEmail(), "WrongPass1")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Email or password is incorrect"));
    }

    @Test
    void meWithoutTokenIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Please log in to continue"));
    }

    @Test
    void meWithGarbageTokenIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer not.a.token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void inactiveUserCannotLoginAndTokenStopsWorking() throws Exception {
        User user = createUser(Role.RENTER);
        String token = bearer(user);
        user.setActive(false);
        userRepository.save(user);

        login(user.getEmail(), PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Your account has been deactivated. Contact support"));
        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Your account has been deactivated. Contact support"));
    }

    @Test
    void sixthFailedLoginIsRateLimited() throws Exception {
        User user = createUser(Role.OWNER);
        for (int i = 0; i < 5; i++) {
            login(user.getEmail(), "WrongPass1").andExpect(status().isUnauthorized());
        }

        login(user.getEmail(), PASSWORD)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.message").value("Too many failed login attempts. Try again in 15 minutes"));
    }

    private ResultActions register(Map<String, String> body) throws Exception {
        return mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("email", email, "password", password))));
    }
}
