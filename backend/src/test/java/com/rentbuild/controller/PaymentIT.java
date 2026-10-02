package com.rentbuild.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import com.rentbuild.entity.Booking;
import com.rentbuild.entity.BookingStatus;
import com.rentbuild.entity.Payment;
import com.rentbuild.entity.PaymentStatus;
import com.rentbuild.entity.Role;
import com.rentbuild.entity.User;
import com.rentbuild.entity.Vehicle;
import com.rentbuild.payment.GatewayPayment;
import com.rentbuild.payment.MockPaymentGateway;
import com.rentbuild.repository.BookingRepository;
import com.rentbuild.repository.PaymentRepository;
import com.rentbuild.support.IntegrationTest;

class PaymentIT extends IntegrationTest {

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private MockPaymentGateway mockGateway;

    private String ownerToken;
    private String renterToken;
    private Vehicle vehicle;

    @BeforeEach
    void setUp() {
        User owner = createUser(Role.OWNER);
        ownerToken = bearer(owner);
        renterToken = bearer(createUser(Role.RENTER));
        vehicle = createVehicle(owner);
    }

    @Test
    void configReportsMockProvider() throws Exception {
        mockMvc.perform(get("/api/payments/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.provider").value("MOCK"))
                .andExpect(jsonPath("$.currency").value("SAR"));
    }

    @Test
    void approvedBookingCanBePaidOnceWithMockGateway() throws Exception {
        long bookingId = approvedBooking(10, 12);

        mockMvc.perform(post("/api/payments/mock/bookings/" + bookingId).header(HttpHeaders.AUTHORIZATION, renterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.paymentStatus").value("PAID"));

        mockMvc.perform(post("/api/payments/mock/bookings/" + bookingId).header(HttpHeaders.AUTHORIZATION, renterToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Only approved bookings that are awaiting payment can be paid"));

        assertThat(paymentRepository.findByBookingIdOrderByIdAsc(bookingId))
                .singleElement()
                .satisfies(p -> {
                    assertThat(p.getStatus()).isEqualTo(PaymentStatus.PAID);
                    assertThat(p.getAmountHalalas()).isEqualTo(300000L);
                    assertThat(p.getProvider()).isEqualTo("MOCK");
                });
    }

    @Test
    void pendingBookingCannotBePaid() throws Exception {
        long bookingId = requestBooking(15, 16);

        mockMvc.perform(post("/api/payments/mock/bookings/" + bookingId).header(HttpHeaders.AUTHORIZATION, renterToken))
                .andExpect(status().isConflict());
    }

    @Test
    void otherRenterCannotPay() throws Exception {
        long bookingId = approvedBooking(18, 19);

        mockMvc.perform(post("/api/payments/mock/bookings/" + bookingId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(createUser(Role.RENTER))))
                .andExpect(status().isForbidden());
    }

    @Test
    void verifyIsIdempotentForTheSamePayment() throws Exception {
        long bookingId = approvedBooking(20, 21);
        GatewayPayment payment = mockGateway.createPaidPayment(bookingId, 200000L);
        String body = json(Map.of("bookingId", bookingId, "paymentId", payment.id()));

        mockMvc.perform(post("/api/payments/verify").header(HttpHeaders.AUTHORIZATION, renterToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
        mockMvc.perform(post("/api/payments/verify").header(HttpHeaders.AUTHORIZATION, renterToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        assertThat(paymentRepository.findByBookingIdOrderByIdAsc(bookingId)).hasSize(1);
    }

    @Test
    void wrongAmountIsRejectedAndRecorded() throws Exception {
        long bookingId = approvedBooking(22, 23);
        GatewayPayment payment = mockGateway.createPaidPayment(bookingId, 100L);

        mockMvc.perform(post("/api/payments/verify").header(HttpHeaders.AUTHORIZATION, renterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("bookingId", bookingId, "paymentId", payment.id()))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("The paid amount does not match the booking total"));

        assertThat(bookingRepository.findById(bookingId).orElseThrow().getStatus()).isEqualTo(BookingStatus.APPROVED);
        assertThat(paymentRepository.findByBookingIdOrderByIdAsc(bookingId))
                .singleElement()
                .extracting(Payment::getStatus)
                .isEqualTo(PaymentStatus.FAILED);
    }

    @Test
    void webhookConfirmsBookingAndReplayIsHarmless() throws Exception {
        long bookingId = approvedBooking(25, 26);
        GatewayPayment payment = mockGateway.createPaidPayment(bookingId, 200000L);
        String event = json(Map.of("id", "evt_1", "type", "payment_paid", "secret_token", "test-webhook-secret",
                "live", false, "data", Map.of("id", payment.id(), "status", "paid")));

        mockMvc.perform(post("/api/payments/webhook/moyasar").contentType(MediaType.APPLICATION_JSON).content(event))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/payments/webhook/moyasar").contentType(MediaType.APPLICATION_JSON).content(event))
                .andExpect(status().isOk());

        assertThat(bookingRepository.findById(bookingId).orElseThrow().getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(paymentRepository.findByBookingIdOrderByIdAsc(bookingId)).hasSize(1);
    }

    @Test
    void webhookWithWrongTokenIsUnauthorized() throws Exception {
        String event = json(Map.of("type", "payment_paid", "secret_token", "guess",
                "data", Map.of("id", "mock_anything")));

        mockMvc.perform(post("/api/payments/webhook/moyasar").contentType(MediaType.APPLICATION_JSON).content(event))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void databaseAllowsOnlyOnePaidPaymentPerBooking() throws Exception {
        long bookingId = approvedBooking(28, 29);
        Booking booking = bookingRepository.findById(bookingId).orElseThrow();
        Payment first = new Payment(booking, "MOCK", "mock_first_" + bookingId, 200000L, "SAR");
        first.markPaid();
        paymentRepository.saveAndFlush(first);

        Payment failed = new Payment(booking, "MOCK", "mock_failed_" + bookingId, 200000L, "SAR");
        failed.markFailed("Card declined");
        paymentRepository.saveAndFlush(failed);

        Payment second = new Payment(booking, "MOCK", "mock_second_" + bookingId, 200000L, "SAR");
        second.markPaid();
        assertThatThrownBy(() -> paymentRepository.saveAndFlush(second))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private long approvedBooking(int start, int end) throws Exception {
        long bookingId = requestBooking(start, end);
        mockMvc.perform(patch("/api/owner/bookings/" + bookingId + "/approve").header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isOk());
        return bookingId;
    }

    private long requestBooking(int start, int end) throws Exception {
        String body = mockMvc.perform(post("/api/bookings").header(HttpHeaders.AUTHORIZATION, renterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("vehicleId", vehicle.getId(),
                                "startDate", today().plusDays(start).toString(),
                                "endDate", today().plusDays(end).toString()))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return jsonMapper.readTree(body).get("id").asLong();
    }
}
