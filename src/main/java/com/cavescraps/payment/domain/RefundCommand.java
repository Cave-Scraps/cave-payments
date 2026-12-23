package com.cavescraps.payment.domain;

public record RefundCommand(
        String tenantId,
        String providerPaymentId,
        Long amountMinor,
        String reason
) {
}
