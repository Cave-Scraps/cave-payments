package com.cavescraps.payment.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

public record RefundPaymentRequest(
        @NotBlank String businessReferenceId,
        @Positive Long amountMinor,
        String reason
) {
}
