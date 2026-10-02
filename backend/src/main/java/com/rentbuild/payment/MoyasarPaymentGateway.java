package com.rentbuild.payment;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import tools.jackson.databind.JsonNode;

@Component
@ConditionalOnProperty(name = "app.payment.provider", havingValue = "moyasar")
public class MoyasarPaymentGateway implements PaymentGateway {

    private final RestClient restClient;
    private final String publishableKey;

    public MoyasarPaymentGateway(RestClient.Builder builder,
                                 @Value("${app.moyasar.api-url}") String apiUrl,
                                 @Value("${app.moyasar.secret-key}") String secretKey,
                                 @Value("${app.moyasar.publishable-key}") String publishableKey) {
        if (secretKey.isBlank() || publishableKey.isBlank()) {
            throw new IllegalStateException("MOYASAR_SECRET_KEY and MOYASAR_PUBLISHABLE_KEY must be set "
                    + "when PAYMENT_PROVIDER=moyasar");
        }
        this.restClient = builder.baseUrl(apiUrl)
                .defaultHeaders(headers -> headers.setBasicAuth(secretKey, ""))
                .build();
        this.publishableKey = publishableKey;
    }

    @Override
    public String name() {
        return "MOYASAR";
    }

    @Override
    public String publishableKey() {
        return publishableKey;
    }

    @Override
    public GatewayPayment fetchPayment(String paymentId) {
        JsonNode body;
        try {
            body = restClient.get().uri("/payments/{id}", paymentId).retrieve().body(JsonNode.class);
        } catch (HttpClientErrorException.NotFound e) {
            throw new PaymentProviderException(HttpStatus.NOT_FOUND, "Payment not found at the payment provider");
        } catch (RestClientException e) {
            throw new PaymentProviderException(HttpStatus.BAD_GATEWAY,
                    "Could not reach the payment provider. Please try again shortly");
        }
        JsonNode metadata = body.path("metadata");
        String bookingId = metadata.hasNonNull("booking_id") ? metadata.get("booking_id").asString() : null;
        return new GatewayPayment(body.path("id").asString(), body.path("status").asString(),
                body.path("amount").asLong(), body.path("currency").asString(), bookingId,
                body.path("description").asString(null));
    }
}
