package com.cavescraps.payment.domain;

public record PaymentOrder(
        String providerOrderId,
        PaymentStatus status,
        long amountMinor,
        String currency,
        String receipt
) {
}
