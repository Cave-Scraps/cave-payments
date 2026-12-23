package com.cavescraps.payment.api.dto;

import com.cavescraps.payment.domain.PaymentProvider;
import com.cavescraps.payment.domain.PaymentStatus;

public record RefundResponse(
        PaymentProvider provider,
        String providerRefundId,
        String providerPaymentId,
        PaymentStatus status,
        long amountMinor,
        String currency
) {
}
