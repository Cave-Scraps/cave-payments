package com.cavescraps.payment.api.dto;

import com.cavescraps.payment.domain.PaymentProvider;
import com.cavescraps.payment.domain.PaymentStatus;

public record PaymentResponse(
        PaymentProvider provider,
        String providerOrderId,
        String providerPaymentId,
        PaymentStatus status,
        long amountMinor,
        String currency,
        String receipt
) {
}
