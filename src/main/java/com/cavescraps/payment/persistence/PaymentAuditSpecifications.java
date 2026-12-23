package com.cavescraps.payment.persistence;

import com.cavescraps.payment.domain.PaymentProvider;
import com.cavescraps.payment.domain.PaymentStatus;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;

public final class PaymentAuditSpecifications {

    private PaymentAuditSpecifications() {
    }

    public static Specification<PaymentAuditEntity> tenant(String tenantId) {
        return (root, query, criteriaBuilder) ->
                tenantId == null || tenantId.isBlank()
                        ? null
                        : criteriaBuilder.equal(root.get("tenantId"), tenantId);
    }

    public static Specification<PaymentAuditEntity> app(String appId) {
        return (root, query, criteriaBuilder) ->
                appId == null || appId.isBlank()
                        ? null
                        : criteriaBuilder.equal(root.get("appId"), appId);
    }

    public static Specification<PaymentAuditEntity> provider(PaymentProvider provider) {
        return (root, query, criteriaBuilder) ->
                provider == null ? null : criteriaBuilder.equal(root.get("provider"), provider);
    }

    public static Specification<PaymentAuditEntity> status(PaymentStatus status) {
        return (root, query, criteriaBuilder) ->
                status == null ? null : criteriaBuilder.equal(root.get("paymentStatus"), status);
    }

    public static Specification<PaymentAuditEntity> businessReference(String businessReferenceId) {
        return (root, query, criteriaBuilder) ->
                businessReferenceId == null || businessReferenceId.isBlank()
                        ? null
                        : criteriaBuilder.equal(root.get("businessReferenceId"), businessReferenceId);
    }

    public static Specification<PaymentAuditEntity> providerOrderId(String providerOrderId) {
        return (root, query, criteriaBuilder) ->
                providerOrderId == null || providerOrderId.isBlank()
                        ? null
                        : criteriaBuilder.equal(root.get("providerOrderId"), providerOrderId);
    }

    public static Specification<PaymentAuditEntity> providerPaymentId(String providerPaymentId) {
        return (root, query, criteriaBuilder) ->
                providerPaymentId == null || providerPaymentId.isBlank()
                        ? null
                        : criteriaBuilder.equal(root.get("providerPaymentId"), providerPaymentId);
    }

    public static Specification<PaymentAuditEntity> eventType(String eventType) {
        return (root, query, criteriaBuilder) ->
                eventType == null || eventType.isBlank()
                        ? null
                        : criteriaBuilder.equal(root.get("eventType"), eventType);
    }

    public static Specification<PaymentAuditEntity> createdFrom(Instant createdFrom) {
        return (root, query, criteriaBuilder) ->
                createdFrom == null ? null : criteriaBuilder.greaterThanOrEqualTo(root.get("createdAt"), createdFrom);
    }

    public static Specification<PaymentAuditEntity> createdTo(Instant createdTo) {
        return (root, query, criteriaBuilder) ->
                createdTo == null ? null : criteriaBuilder.lessThanOrEqualTo(root.get("createdAt"), createdTo);
    }
}
