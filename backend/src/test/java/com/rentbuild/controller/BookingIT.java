package com.rentbuild.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.rentbuild.entity.AuditAction;
import com.rentbuild.entity.AuditLog;
import com.rentbuild.entity.City;
import com.rentbuild.entity.Role;
import com.rentbuild.entity.User;
import com.rentbuild.entity.Vehicle;
import com.rentbuild.repository.AuditLogRepository;
import com.rentbuild.service.AuditService;
import com.rentbuild.support.IntegrationTest;

class BookingIT extends IntegrationTest {

    private static final AtomicInteger NEXT_PRICE = new AtomicInteger(300000);

    @Autowired
    private AuditLogRepository auditLogRepository;

    private User owner;
    private String ownerToken;
    private Vehicle vehicle;
    private String renterToken;
    private String secondRenterToken;

    @BeforeEach
    void setUp() {
        owner = createUser(Role.OWNER);
        ownerToken = bearer(owner);
        vehicle = createVehicle(owner);
        renterToken = bearer(createUser(Role.RENTER));
        secondRenterToken = bearer(createUser(Role.RENTER));
    }

    @Test
    void requestApproveThenOverlappingRequestIsRejectedWithClearMessage() throws Exception {
        long bookingId = book(renterToken, 10, 12)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.days").value(3))
                .andExpect(jsonPath("$.totalCost").value(3000.0))
                .andExpect(jsonPath("$.paymentStatus").value("UNPAID"))
                .andExpect(jsonPath("$.vehicle.owner.id").value(owner.getId()))
                .andReturn().getResponse().getContentAsString().transform(this::id);

        mockMvc.perform(get("/api/owner/bookings").param("status", "PENDING").header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(bookingId));

        mockMvc.perform(patch("/api/owner/bookings/" + bookingId + "/approve").header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.approvedUntil").isNotEmpty());

        book(secondRenterToken, 12, 14)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message")
                        .value("The vehicle is already booked for some of these dates. Please choose other dates"));

        book(secondRenterToken, 13, 15).andExpect(status().isCreated());

        mockMvc.perform(get("/api/vehicles/" + vehicle.getId() + "/booked-ranges"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].startDate").value(day(10).toString()))
                .andExpect(jsonPath("$[0].endDate").value(day(12).toString()));

        mockMvc.perform(get("/api/vehicles/" + vehicle.getId() + "/availability")
                        .param("startDate", day(11).toString()).param("endDate", day(11).toString()))
                .andExpect(jsonPath("$.available").value(false));

        assertThat(auditLogRepository.findByEntityTypeAndEntityIdOrderByIdAsc(AuditService.BOOKING, bookingId))
                .extracting(AuditLog::getAction)
                .containsExactly(AuditAction.BOOKING_CREATED, AuditAction.BOOKING_APPROVED);
    }

    @Test
    void approvingAutoRejectsOverlappingPendingRequests() throws Exception {
        long first = id(book(renterToken, 20, 22).andReturn().getResponse().getContentAsString());
        long second = id(book(secondRenterToken, 22, 24).andReturn().getResponse().getContentAsString());

        mockMvc.perform(patch("/api/owner/bookings/" + first + "/approve").header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/bookings/my").header(HttpHeaders.AUTHORIZATION, secondRenterToken))
                .andExpect(jsonPath("$[0].id").value(second))
                .andExpect(jsonPath("$[0].status").value("REJECTED"));
        mockMvc.perform(patch("/api/owner/bookings/" + second + "/approve").header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Only pending requests can be approved. This request is rejected"));
        assertThat(auditLogRepository.findByEntityTypeAndEntityIdOrderByIdAsc(AuditService.BOOKING, second))
                .extracting(AuditLog::getAction)
                .contains(AuditAction.BOOKING_AUTO_REJECTED);
    }

    @Test
    void ownersAndRentersOnlySeeTheirOwnBookings() throws Exception {
        long bookingId = id(book(renterToken, 5, 6).andReturn().getResponse().getContentAsString());

        mockMvc.perform(get("/api/bookings/my").header(HttpHeaders.AUTHORIZATION, secondRenterToken))
                .andExpect(jsonPath("$.length()").value(0));
        String otherOwner = bearer(createUser(Role.OWNER));
        mockMvc.perform(get("/api/owner/bookings").header(HttpHeaders.AUTHORIZATION, otherOwner))
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(patch("/api/owner/bookings/" + bookingId + "/approve").header(HttpHeaders.AUTHORIZATION, otherOwner))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/owner/bookings/" + bookingId + "/approve").header(HttpHeaders.AUTHORIZATION, renterToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/bookings/" + bookingId + "/cancel").header(HttpHeaders.AUTHORIZATION, secondRenterToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void ownerCannotBookAndValidationErrorsNameTheField() throws Exception {
        book(ownerToken, 3, 4).andExpect(status().isForbidden());

        mockMvc.perform(post("/api/bookings").header(HttpHeaders.AUTHORIZATION, renterToken)
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("vehicleId", vehicle.getId()))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.startDate").value("Start date is required"))
                .andExpect(jsonPath("$.fieldErrors.endDate").value("End date is required"));

        book(renterToken, -1, 2)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.startDate").value("Start date cannot be in the past"));
        book(renterToken, 5, 3)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.endDate").value("End date must be on or after the start date"));
    }

    @Test
    void renterCancelsAndCannotCancelTwice() throws Exception {
        long bookingId = id(book(renterToken, 30, 31).andReturn().getResponse().getContentAsString());

        mockMvc.perform(patch("/api/bookings/" + bookingId + "/cancel").header(HttpHeaders.AUTHORIZATION, renterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        mockMvc.perform(patch("/api/bookings/" + bookingId + "/cancel").header(HttpHeaders.AUTHORIZATION, renterToken))
                .andExpect(status().isConflict());
    }

    @Test
    void searchByDatesHidesVehiclesBookedForThoseDates() throws Exception {
        int price = NEXT_PRICE.getAndAdd(1000);
        Vehicle booked = createVehicle(owner, price, City.KHOBAR);
        Vehicle free = createVehicle(owner, price + 1, City.KHOBAR);
        long bookingId = id(mockMvc.perform(post("/api/bookings").header(HttpHeaders.AUTHORIZATION, renterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("vehicleId", booked.getId(), "startDate", day(40).toString(),
                                "endDate", day(42).toString()))))
                .andReturn().getResponse().getContentAsString());
        mockMvc.perform(patch("/api/owner/bookings/" + bookingId + "/approve").header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/vehicles").param("minPrice", String.valueOf(price))
                        .param("maxPrice", String.valueOf(price + 999))
                        .param("startDate", day(41).toString()).param("endDate", day(45).toString()))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(free.getId()));
        mockMvc.perform(get("/api/vehicles").param("minPrice", String.valueOf(price))
                        .param("maxPrice", String.valueOf(price + 999))
                        .param("startDate", day(43).toString()).param("endDate", day(45).toString()))
                .andExpect(jsonPath("$.totalElements").value(2));
        mockMvc.perform(get("/api/vehicles").param("startDate", day(43).toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.endDate").value("Choose both a start and an end date"));
    }

    @Test
    void listingWithUpcomingApprovedBookingCannotBeDeleted() throws Exception {
        long bookingId = id(book(renterToken, 8, 9).andReturn().getResponse().getContentAsString());
        mockMvc.perform(patch("/api/owner/bookings/" + bookingId + "/approve").header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/owner/vehicles/" + vehicle.getId()).header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "This vehicle has upcoming approved bookings. You can delete it after they are completed"));
    }

    private ResultActions book(String token, int startOffset, int endOffset) throws Exception {
        Map<String, Object> body = Map.of("vehicleId", vehicle.getId(),
                "startDate", day(startOffset).toString(), "endDate", day(endOffset).toString());
        return mockMvc.perform(post("/api/bookings").header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private LocalDate day(int offset) {
        return today().plusDays(offset);
    }

    private long id(String body) {
        return jsonMapper.readTree(body).get("id").asLong();
    }
}
