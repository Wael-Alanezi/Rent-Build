package com.rentbuild.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.rentbuild.exception.ApiException;

class MoyasarPaymentGatewayTest {

    private static final String API = "https://api.moyasar.com/v1";

    private MockRestServiceServer server;
    private MoyasarPaymentGateway gateway;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        gateway = new MoyasarPaymentGateway(builder, API, "sk_test_abc", "pk_test_xyz");
    }

    @Test
    void fetchesPaymentWithBasicAuthAndParsesFields() {
        String expectedAuth = "Basic " + Base64.getEncoder().encodeToString("sk_test_abc:".getBytes(StandardCharsets.UTF_8));
        server.expect(requestTo(API + "/payments/pay_123"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", expectedAuth))
                .andRespond(withSuccess("""
                        {
                          "id": "pay_123",
                          "status": "paid",
                          "amount": 260000,
                          "fee": 5980,
                          "currency": "SAR",
                          "refunded": 0,
                          "description": "Rent & Build booking #42",
                          "metadata": { "booking_id": "42" },
                          "source": { "type": "creditcard", "company": "mada", "number": "4201-32XX-XXXX-1010" }
                        }
                        """, MediaType.APPLICATION_JSON));

        GatewayPayment payment = gateway.fetchPayment("pay_123");

        server.verify();
        assertThat(payment.id()).isEqualTo("pay_123");
        assertThat(payment.isPaid()).isTrue();
        assertThat(payment.amount()).isEqualTo(260000L);
        assertThat(payment.currency()).isEqualTo("SAR");
        assertThat(payment.bookingId()).isEqualTo("42");
        assertThat(payment.description()).isEqualTo("Rent & Build booking #42");
    }

    @Test
    void missingMetadataLeavesBookingIdEmpty() {
        server.expect(requestTo(API + "/payments/pay_9"))
                .andRespond(withSuccess("""
                        { "id": "pay_9", "status": "failed", "amount": 1000, "currency": "SAR" }
                        """, MediaType.APPLICATION_JSON));

        GatewayPayment payment = gateway.fetchPayment("pay_9");

        assertThat(payment.bookingId()).isNull();
        assertThat(payment.isPaid()).isFalse();
        assertThat(payment.isFinal()).isTrue();
    }

    @Test
    void unknownPaymentIsNotFound() {
        server.expect(requestTo(API + "/payments/nope")).andRespond(withResourceNotFound());

        assertThatThrownBy(() -> gateway.fetchPayment("nope"))
                .isInstanceOf(PaymentProviderException.class)
                .satisfies(e -> assertThat(((ApiException) e).getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void providerOutageIsBadGateway() {
        server.expect(requestTo(API + "/payments/pay_1")).andRespond(withServerError());

        assertThatThrownBy(() -> gateway.fetchPayment("pay_1"))
                .isInstanceOf(PaymentProviderException.class)
                .satisfies(e -> assertThat(((ApiException) e).getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY));
    }

    @Test
    void refusesToStartWithoutKeys() {
        assertThatThrownBy(() -> new MoyasarPaymentGateway(RestClient.builder(), API, "", ""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("MOYASAR_SECRET_KEY");
    }

    @Test
    void publishableKeyIsExposedForTheForm() {
        assertThat(gateway.publishableKey()).isEqualTo("pk_test_xyz");
        assertThat(gateway.name()).isEqualTo("MOYASAR");
    }
}
