package com.cavescraps.payment.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

public record CreatePaymentRequest(
        @NotBlank String businessReferenceId,
        @Positive long amountMinor,
        @NotBlank String currency,
        String receipt
) {
}
