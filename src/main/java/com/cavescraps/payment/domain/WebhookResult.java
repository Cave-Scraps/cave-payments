package com.cavescraps.payment.domain;

public record WebhookResult(
        String eventId,
        String eventType,
        String providerOrderId,
        String providerPaymentId,
        PaymentStatus status,
        long amountMinor,
        String currency
) {
}
