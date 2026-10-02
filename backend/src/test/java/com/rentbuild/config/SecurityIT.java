package com.rentbuild.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.util.EnumMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.rentbuild.entity.Role;
import com.rentbuild.support.IntegrationTest;

class SecurityIT extends IntegrationTest {

    private final Map<Role, String> tokens = new EnumMap<>(Role.class);

    @BeforeEach
    void setUp() {
        for (Role role : Role.values()) {
            tokens.put(role, bearer(createUser(role)));
        }
    }

    @ParameterizedTest(name = "{0} {1} -> {2}")
    @CsvSource({
            "ANONYMOUS, /api/owner/vehicles, 401",
            "RENTER,    /api/owner/vehicles, 403",
            "ADMIN,     /api/owner/vehicles, 403",
            "OWNER,     /api/owner/vehicles, ALLOWED",
            "ANONYMOUS, /api/admin/users, 401",
            "OWNER,     /api/admin/users, 403",
            "RENTER,    /api/admin/users, 403",
            "ADMIN,     /api/admin/users, ALLOWED",
            "ANONYMOUS, /api/bookings/my, 401",
            "OWNER,     /api/bookings/my, 403",
            "ADMIN,     /api/bookings/my, 403",
            "RENTER,    /api/bookings/my, ALLOWED",
            "ADMIN,     /api/conversations, 403",
            "OWNER,     /api/conversations, ALLOWED",
            "RENTER,    /api/conversations, ALLOWED",
            "ANONYMOUS, /api/vehicles, ALLOWED",
            "ANONYMOUS, /api/meta, ALLOWED",
            "ANONYMOUS, /api/actuator/health, ALLOWED",
            "ANONYMOUS, /api/auth/me, 401"
    })
    void routeRules(String who, String path, String expected) throws Exception {
        MockHttpServletRequestBuilder request = get(path);
        if (!who.equals("ANONYMOUS")) {
            request.header(HttpHeaders.AUTHORIZATION, tokens.get(Role.valueOf(who)));
        }

        int status = mockMvc.perform(request).andReturn().getResponse().getStatus();

        if (expected.equals("ALLOWED")) {
            assertThat(status).isNotIn(401, 403);
        } else {
            assertThat(status).isEqualTo(Integer.parseInt(expected));
        }
    }
}
