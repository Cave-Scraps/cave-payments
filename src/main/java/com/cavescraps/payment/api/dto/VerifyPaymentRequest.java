package com.cavescraps.payment.api.dto;

import jakarta.validation.constraints.NotBlank;

public record VerifyPaymentRequest(
        @NotBlank String businessReferenceId,
        @NotBlank String orderId,
        @NotBlank String paymentId,
        @NotBlank String signature
) {
}
