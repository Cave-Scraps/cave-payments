package com.cavescraps.payment.domain;

import java.util.Map;

public record CreatePaymentCommand(
        String tenantId,
        String appId,
        String businessReferenceId,
        long amountMinor,
        String currency,
        String receipt,
        Map<String, String> metadata
) {
}
