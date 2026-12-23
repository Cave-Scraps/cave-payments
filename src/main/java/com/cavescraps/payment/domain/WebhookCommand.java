package com.cavescraps.payment.domain;

public record WebhookCommand(String rawPayload, String signature) {
}
