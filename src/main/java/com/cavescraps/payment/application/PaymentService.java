package com.cavescraps.payment.application;

import com.cavescraps.payment.api.dto.CreatePaymentRequest;
import com.cavescraps.payment.api.dto.PaymentResponse;
import com.cavescraps.payment.api.dto.RefundPaymentRequest;
import com.cavescraps.payment.api.dto.RefundResponse;
import com.cavescraps.payment.api.dto.VerifyPaymentRequest;
import com.cavescraps.payment.domain.*;
import com.cavescraps.payment.infrastructure.PaymentProviderFactory;
import com.cavescraps.payment.persistence.PaymentAuditEntity;
import com.cavescraps.payment.persistence.PaymentAuditRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import com.cavescraps.payment.api.dto.PaymentAuditResponse;
import com.cavescraps.payment.persistence.PaymentAuditSpecifications;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class PaymentService {

    private final PaymentProviderFactory factory;
    private final PaymentAuditRepository auditRepository;

    public PaymentService(PaymentProviderFactory factory, PaymentAuditRepository auditRepository) {
        this.factory = factory;
        this.auditRepository = auditRepository;
    }

    @Transactional
    public PaymentResponse createOrder(String tenantId, String appId, CreatePaymentRequest request) {
        String receipt = request.receipt() == null || request.receipt().isBlank()
                ? "payment-" + UUID.randomUUID()
                : request.receipt();

        PaymentProviderClient client = factory.getClient();
        PaymentOrder order = client.createOrder(new CreatePaymentCommand(
                tenantId,
                appId,
                request.businessReferenceId(),
                request.amountMinor(),
                request.currency().toUpperCase(),
                receipt,
                Map.of(
                        "tenantId", tenantId,
                        "appId", appId,
                        "businessReferenceId", request.businessReferenceId()
                )
        ));

        PaymentAuditEntity audit = audit("ORDER_CREATED", tenantId, appId,
                request.businessReferenceId(), client.provider(), order.providerOrderId(), null, null,
                order.status(), order.amountMinor(), order.currency(), null);
        auditRepository.save(audit);

        return new PaymentResponse(
                client.provider(),
                order.providerOrderId(),
                null,
                order.status(),
                order.amountMinor(),
                order.currency(),
                order.receipt()
        );
    }

    @Transactional
    public PaymentResponse verifyPayment(String tenantId, String appId, VerifyPaymentRequest request) {
        PaymentProviderClient client = factory.getClient();
        if (!client.verifyCheckoutSignature(request.orderId(), request.paymentId(), request.signature())) {
            throw new IllegalArgumentException("Invalid payment signature");
        }

        PaymentDetails details = client.fetchPayment(request.paymentId());
        PaymentAuditEntity audit = audit("PAYMENT_VERIFIED", tenantId, appId,
                request.businessReferenceId(), client.provider(), request.orderId(), request.paymentId(), null,
                details.status(), details.amountMinor(), details.currency(), null);
        auditRepository.save(audit);

        return new PaymentResponse(
                client.provider(),
                details.providerOrderId().isBlank() ? request.orderId() : details.providerOrderId(),
                details.providerPaymentId(),
                details.status(),
                details.amountMinor(),
                details.currency(),
                null
        );
    }

    @Transactional
    public RefundResponse refundPayment(
            String tenantId,
            String appId,
            String providerPaymentId,
            RefundPaymentRequest request
    ) {
        PaymentProviderClient client = factory.getClient();
        RefundResult refund = client.refundPayment(new RefundCommand(
                tenantId,
                providerPaymentId,
                request.amountMinor(),
                request.reason()
        ));

        PaymentAuditEntity audit = audit("REFUND_REQUESTED", tenantId, appId,
                request.businessReferenceId(), client.provider(), null, providerPaymentId,
                refund.providerRefundId(), refund.status(), refund.amountMinor(), refund.currency(), null);
        auditRepository.save(audit);

        return new RefundResponse(
                client.provider(),
                refund.providerRefundId(),
                refund.providerPaymentId(),
                refund.status(),
                refund.amountMinor(),
                refund.currency()
        );
    }

    @Transactional
    public PaymentResponse fetchPayment(String tenantId, String appId, String paymentId) {
        PaymentProviderClient client = factory.getClient();
        PaymentDetails details = client.fetchPayment(paymentId);

        PaymentAuditEntity existing = auditRepository.findFirstByProviderPaymentIdOrderByCreatedAtDesc(paymentId)
                .orElse(null);
        if (existing == null
                || !tenantId.equals(existing.getTenantId())
                || !appId.equals(existing.getAppId())) {
            throw new IllegalArgumentException("Payment not found for tenant");
        }

        auditRepository.save(audit("PAYMENT_FETCHED", tenantId, appId,
                existing.getBusinessReferenceId(), client.provider(), details.providerOrderId(), paymentId, null,
                details.status(), details.amountMinor(), details.currency(), null));

        return new PaymentResponse(
                client.provider(),
                details.providerOrderId(),
                details.providerPaymentId(),
                details.status(),
                details.amountMinor(),
                details.currency(),
                null
        );
    }

    @Transactional(readOnly = true)
    public Page<PaymentAuditResponse> getPayments(
            String tenantId,
            String appId,
            PaymentProvider provider,
            PaymentStatus status,
            String businessReferenceId,
            String providerOrderId,
            String providerPaymentId,
            String eventType,
            Instant createdFrom,
            Instant createdTo,
            Pageable pageable
    ) {
        if (createdFrom != null && createdTo != null && createdFrom.isAfter(createdTo)) {
            throw new IllegalArgumentException("createdFrom must be before or equal to createdTo");
        }

        Specification<PaymentAuditEntity> specification = Specification
                .where(PaymentAuditSpecifications.tenant(tenantId))
                .and(PaymentAuditSpecifications.app(appId))
                .and(PaymentAuditSpecifications.provider(provider))
                .and(PaymentAuditSpecifications.status(status))
                .and(PaymentAuditSpecifications.businessReference(businessReferenceId))
                .and(PaymentAuditSpecifications.providerOrderId(providerOrderId))
                .and(PaymentAuditSpecifications.providerPaymentId(providerPaymentId))
                .and(PaymentAuditSpecifications.eventType(eventType))
                .and(PaymentAuditSpecifications.createdFrom(createdFrom))
                .and(PaymentAuditSpecifications.createdTo(createdTo));

        return auditRepository.findAll(specification, pageable)
                .map(this::toAuditResponse);
    }

    @Transactional
    public WebhookResult processWebhook(String rawPayload, String signature) {
        PaymentProviderClient client = factory.getClient();
        WebhookResult result = client.verifyAndParseWebhook(new WebhookCommand(rawPayload, signature));

        if (result.providerOrderId() == null && result.providerPaymentId() == null) {
            throw new IllegalArgumentException("Webhook has no known payment reference");
        }

        PaymentAuditEntity existing = result.providerOrderId() != null
                ? auditRepository.findFirstByProviderOrderIdOrderByCreatedAtDesc(result.providerOrderId()).orElse(null)
                : null;
        if (existing == null && result.providerPaymentId() != null) {
            existing = auditRepository.findFirstByProviderPaymentIdOrderByCreatedAtDesc(result.providerPaymentId()).orElse(null);
        }
        if (existing == null) {
            throw new IllegalArgumentException("Unknown payment reference");
        }

        String providerEventId = result.eventType() + ":" +
                (result.providerPaymentId() == null ? result.providerOrderId() : result.providerPaymentId());
        if (auditRepository.findFirstByProviderEventIdOrderByCreatedAtDesc(providerEventId).isPresent()) {
            return result;
        }

        auditRepository.save(audit("WEBHOOK_" + result.eventType(), existing.getTenantId(), existing.getAppId(),
                existing.getBusinessReferenceId(), client.provider(), result.providerOrderId(),
                result.providerPaymentId(), null, result.status(), result.amountMinor(), result.currency(),
                providerEventId));
        return result;
    }

    private PaymentAuditResponse toAuditResponse(PaymentAuditEntity entity) {
        return new PaymentAuditResponse(
                entity.getId(),
                entity.getTenantId(),
                entity.getAppId(),
                entity.getBusinessReferenceId(),
                entity.getProvider(),
                entity.getProviderEventId(),
                entity.getProviderOrderId(),
                entity.getProviderPaymentId(),
                entity.getProviderRefundId(),
                entity.getEventType(),
                entity.getPaymentStatus(),
                entity.getAmountMinor(),
                entity.getCurrency(),
                entity.getCorrelationId(),
                entity.getCreatedAt()
        );
    }

    private PaymentAuditEntity audit(
            String eventType,
            String tenantId,
            String appId,
            String businessReferenceId,
            PaymentProvider provider,
            String orderId,
            String paymentId,
            String refundId,
            PaymentStatus status,
            long amountMinor,
            String currency,
            String providerEventId
    ) {
        PaymentAuditEntity entity = new PaymentAuditEntity();
        entity.setTenantId(tenantId);
        entity.setAppId(appId);
        entity.setBusinessReferenceId(businessReferenceId);
        entity.setProvider(provider);
        entity.setProviderEventId(providerEventId);
        entity.setProviderOrderId(orderId);
        entity.setProviderPaymentId(paymentId);
        entity.setProviderRefundId(refundId);
        entity.setEventType(eventType);
        entity.setPaymentStatus(status);
        entity.setAmountMinor(amountMinor);
        entity.setCurrency(currency);
        return entity;
    }
}
