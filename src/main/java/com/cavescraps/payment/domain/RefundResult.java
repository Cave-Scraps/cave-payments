package com.cavescraps.payment.domain;

public record RefundResult(
        String providerRefundId,
        String providerPaymentId,
        PaymentStatus status,
        long amountMinor,
        String currency
) {
}
