package com.cavescraps.payment.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface PaymentAuditRepository extends
        JpaRepository<PaymentAuditEntity, UUID>,
        JpaSpecificationExecutor<PaymentAuditEntity> {
    Optional<PaymentAuditEntity> findFirstByProviderEventIdOrderByCreatedAtDesc(String providerEventId);

    Optional<PaymentAuditEntity> findFirstByProviderOrderIdOrderByCreatedAtDesc(String providerOrderId);

    Optional<PaymentAuditEntity> findFirstByProviderPaymentIdOrderByCreatedAtDesc(String providerPaymentId);
}
