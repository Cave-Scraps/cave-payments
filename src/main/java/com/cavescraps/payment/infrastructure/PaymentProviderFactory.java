package com.cavescraps.payment.infrastructure;

import com.cavescraps.payment.domain.PaymentProvider;
import com.cavescraps.payment.domain.PaymentProviderClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class PaymentProviderFactory {

    private final PaymentProvider configuredProvider;
    private final Map<PaymentProvider, PaymentProviderClient> clients;

    public PaymentProviderFactory(
            @Value("${payment.provider:RAZORPAY}") PaymentProvider configuredProvider,
            List<PaymentProviderClient> clientBeans
    ) {
        this.configuredProvider = configuredProvider;
        this.clients = clientBeans.stream()
                .collect(Collectors.toUnmodifiableMap(PaymentProviderClient::provider, Function.identity()));
    }

    public PaymentProviderClient getClient() {
        PaymentProviderClient client = clients.get(configuredProvider);
        if (client == null) {
            throw new IllegalStateException("No payment provider client configured for " + configuredProvider);
        }
        return client;
    }
}
