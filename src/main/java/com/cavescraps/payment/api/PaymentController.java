package com.cavescraps.payment.api;

import com.cavescraps.payment.api.dto.*;
import com.cavescraps.payment.application.PaymentService;
import com.cavescraps.payment.domain.WebhookResult;
import com.cavescraps.payment.domain.PaymentProvider;
import com.cavescraps.payment.domain.PaymentStatus;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentResponse createOrder(
            @RequestHeader("X-Tenant-Id") String tenantId,
            @RequestHeader("X-App-Id") String appId,
            @Valid @RequestBody CreatePaymentRequest request
    ) {
        return paymentService.createOrder(tenantId, appId, request);
    }

    @PostMapping("/verify")
    public PaymentResponse verify(
            @RequestHeader("X-Tenant-Id") String tenantId,
            @RequestHeader("X-App-Id") String appId,
            @Valid @RequestBody VerifyPaymentRequest request
    ) {
        return paymentService.verifyPayment(tenantId, appId, request);
    }

    @PostMapping("/{paymentId}/refund")
    public RefundResponse refund(
            @RequestHeader("X-Tenant-Id") String tenantId,
            @RequestHeader("X-App-Id") String appId,
            @PathVariable String paymentId,
            @Valid @RequestBody RefundPaymentRequest request
    ) {
        return paymentService.refundPayment(tenantId, appId, paymentId, request);
    }

    @GetMapping("/{paymentId}")
    public PaymentResponse fetch(
            @PathVariable String paymentId,
            @RequestHeader("X-Tenant-Id") String tenantId,
            @RequestHeader("X-App-Id") String appId
    ) {
        return paymentService.fetchPayment(tenantId, appId, paymentId);
    }

    @GetMapping
    public Page<PaymentAuditResponse> getPayments(
            @RequestHeader(value = "X-Tenant-Id", required = false) String tenantId,
            @RequestHeader(value = "X-App-Id", required = false) String appId,
            @RequestParam(required = false) PaymentProvider provider,
            @RequestParam(required = false) PaymentStatus status,
            @RequestParam(required = false) String businessReferenceId,
            @RequestParam(required = false) String providerOrderId,
            @RequestParam(required = false) String providerPaymentId,
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant createdFrom,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant createdTo,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        if (page < 0) {
            throw new IllegalArgumentException("page must be zero or greater");
        }
        if (size < 1 || size > 100) {
            throw new IllegalArgumentException("size must be between 1 and 100");
        }

        return paymentService.getPayments(
                tenantId,
                appId,
                provider,
                status,
                businessReferenceId,
                providerOrderId,
                providerPaymentId,
                eventType,
                createdFrom,
                createdTo,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"))
        );
    }

    @PostMapping("/webhooks/razorpay")
    public WebhookResult webhook(
            @RequestHeader("x-razorpay-signature") String signature,
            @RequestBody String rawPayload
    ) {
        return paymentService.processWebhook(rawPayload, signature);
    }
}
