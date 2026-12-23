package com.cavescraps.payment.api.dto;

import com.cavescraps.payment.domain.PaymentProvider;
import com.cavescraps.payment.domain.PaymentStatus;

import java.time.Instant;
import java.util.UUID;

public record PaymentAuditResponse(
        UUID id,
        String tenantId,
        String appId,
        String businessReferenceId,
        PaymentProvider provider,
        String providerEventId,
        String providerOrderId,
        String providerPaymentId,
        String providerRefundId,
        String eventType,
        PaymentStatus paymentStatus,
        long amountMinor,
        String currency,
        String correlationId,
        Instant createdAt
) {
}
