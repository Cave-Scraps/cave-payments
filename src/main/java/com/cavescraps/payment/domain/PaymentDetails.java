package com.cavescraps.payment.domain;

public record PaymentDetails(
        String providerPaymentId,
        String providerOrderId,
        PaymentStatus status,
        long amountMinor,
        String currency,
        long amountRefundedMinor
) {
}
