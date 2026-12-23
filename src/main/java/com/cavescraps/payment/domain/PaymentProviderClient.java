package com.cavescraps.payment.domain;

public interface PaymentProviderClient {
    PaymentProvider provider();

    PaymentOrder createOrder(CreatePaymentCommand command);

    PaymentDetails fetchPayment(String providerPaymentId);

    RefundResult refundPayment(RefundCommand command);

    boolean verifyCheckoutSignature(String orderId, String paymentId, String signature);

    WebhookResult verifyAndParseWebhook(WebhookCommand command);
}
