package com.cavescraps.payment.infrastructure.razorpay;

import com.cavescraps.payment.domain.*;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;

@Component
public class RazorpayPaymentClient implements PaymentProviderClient {

    private final RestClient restClient;
    private final String keySecret;

    public RazorpayPaymentClient(
            @Value("${razorpay.key-id}") String keyId,
            @Value("${razorpay.key-secret}") String keySecret,
            @Value("${razorpay.api-base-url:https://api.razorpay.com/v1}") String apiBaseUrl
    ) {
        this.keySecret = keySecret;
        String credentials = Base64.getEncoder()
                .encodeToString((keyId + ":" + keySecret).getBytes(StandardCharsets.UTF_8));
        this.restClient = RestClient.builder()
                .baseUrl(apiBaseUrl)
                .defaultHeader("Authorization", "Basic " + credentials)
                .build();
    }

    @Override
    public PaymentProvider provider() {
        return PaymentProvider.RAZORPAY;
    }

    @Override
    public PaymentOrder createOrder(CreatePaymentCommand command) {
        JsonNode response = restClient.post()
                .uri("/orders")
                .body(Map.of(
                        "amount", command.amountMinor(),
                        "currency", command.currency(),
                        "receipt", command.receipt(),
                        "notes", command.metadata()
                ))
                .retrieve()
                .body(JsonNode.class);

        if (response == null) {
            throw new IllegalStateException("Razorpay returned an empty order response");
        }
        return new PaymentOrder(
                response.path("id").asText(),
                normalizeStatus(response.path("status").asText()),
                response.path("amount").asLong(command.amountMinor()),
                response.path("currency").asText(command.currency()),
                response.path("receipt").asText(command.receipt())
        );
    }

    @Override
    public PaymentDetails fetchPayment(String providerPaymentId) {
        JsonNode response = restClient.get()
                .uri("/payments/{id}", providerPaymentId)
                .retrieve()
                .body(JsonNode.class);

        if (response == null) {
            throw new IllegalStateException("Razorpay returned an empty payment response");
        }
        return new PaymentDetails(
                response.path("id").asText(providerPaymentId),
                response.path("order_id").asText(),
                normalizeStatus(response.path("status").asText()),
                response.path("amount").asLong(),
                response.path("currency").asText("INR"),
                response.path("amount_refunded").asLong()
        );
    }

    @Override
    public RefundResult refundPayment(RefundCommand command) {
        java.util.LinkedHashMap<String, Object> body = new java.util.LinkedHashMap<>();
        if (command.amountMinor() != null) {
            body.put("amount", command.amountMinor());
        }
        if (command.reason() != null && !command.reason().isBlank()) {
            body.put("notes", Map.of("reason", command.reason()));
        }

        JsonNode response = restClient.post()
                .uri("/payments/{id}/refund", command.providerPaymentId())
                .body(body)
                .retrieve()
                .body(JsonNode.class);

        if (response == null) {
            throw new IllegalStateException("Razorpay returned an empty refund response");
        }
        return new RefundResult(
                response.path("id").asText(),
                response.path("payment_id").asText(command.providerPaymentId()),
                normalizeRefundStatus(response.path("status").asText()),
                response.path("amount").asLong(),
                response.path("currency").asText("INR")
        );
    }

    @Override
    public boolean verifyCheckoutSignature(String orderId, String paymentId, String signature) {
        if (keySecret.isBlank() || signature == null || signature.isBlank()) {
            return false;
        }
        String expected = hmacSha256(orderId + "|" + paymentId, keySecret);
        return constantTimeEquals(expected, signature);
    }

    @Override
    public WebhookResult verifyAndParseWebhook(WebhookCommand command) {
        if (keySecret.isBlank() || command.signature() == null) {
            throw new IllegalArgumentException("Invalid Razorpay webhook signature");
        }
        String expected = hmacSha256(command.rawPayload(), keySecret);
        if (!constantTimeEquals(expected, command.signature())) {
            throw new IllegalArgumentException("Invalid Razorpay webhook signature");
        }

        try {
            JsonNode root = com.fasterxml.jackson.databind.json.JsonMapper.builder().build()
                    .readTree(command.rawPayload());
            String eventId = root.path("event").asText("");
            String eventType = root.path("event").asText("");
            JsonNode payload = root.path("payload");

            JsonNode entity;
            if (payload.path("payment").path("entity").isObject()) {
                entity = payload.path("payment").path("entity");
            } else if (payload.path("refund").path("entity").isObject()) {
                entity = payload.path("refund").path("entity");
            } else {
                entity = payload;
            }

            return new WebhookResult(
                    eventId,
                    eventType,
                    entity.path("order_id").asText(),
                    entity.path("payment_id").isMissingNode()
                            ? entity.path("id").asText()
                            : entity.path("payment_id").asText(),
                    normalizeWebhookStatus(eventType, entity.path("status").asText()),
                    entity.path("amount").asLong(),
                    entity.path("currency").asText("INR")
            );
        } catch (Exception exception) {
            throw new IllegalArgumentException("Invalid Razorpay webhook payload", exception);
        }
    }

    private PaymentStatus normalizeStatus(String status) {
        if (status == null) {
            return PaymentStatus.UNKNOWN;
        }
        return switch (status.toLowerCase()) {
            case "created" -> PaymentStatus.CREATED;
            case "authorized", "pending" -> PaymentStatus.PENDING;
            case "captured", "paid", "processed" -> PaymentStatus.SUCCESS;
            case "failed" -> PaymentStatus.FAILED;
            case "cancelled", "canceled" -> PaymentStatus.CANCELLED;
            case "refunded" -> PaymentStatus.REFUNDED;
            case "partially_refunded", "partially refunded" -> PaymentStatus.PARTIALLY_REFUNDED;
            default -> PaymentStatus.UNKNOWN;
        };
    }

    private PaymentStatus normalizeWebhookStatus(String eventType, String status) {
        if (eventType != null && eventType.contains("refunded")) {
            return status.equalsIgnoreCase("processed")
                    ? PaymentStatus.REFUNDED
                    : normalizeStatus(status);
        }
        return normalizeStatus(status);
    }

    private PaymentStatus normalizeRefundStatus(String status) {
        if (status == null) {
            return PaymentStatus.UNKNOWN;
        }
        return switch (status.toLowerCase()) {
            case "processed", "refunded" -> PaymentStatus.REFUNDED;
            case "pending" -> PaymentStatus.PENDING;
            case "failed" -> PaymentStatus.FAILED;
            default -> PaymentStatus.UNKNOWN;
        };
    }

    private String hmacSha256(String value, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to calculate Razorpay HMAC", exception);
        }
    }

    private boolean constantTimeEquals(String left, String right) {
        return MessageDigest.isEqual(
                left.toLowerCase().getBytes(StandardCharsets.UTF_8),
                right.toLowerCase().getBytes(StandardCharsets.UTF_8)
        );
    }
}
