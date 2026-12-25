package de.bytestore.plugin.store;

import java.math.BigDecimal;
import java.net.URI;
import java.util.UUID;

/** Payment integration contract. The store never treats client-provided payment status as proof of purchase. */
public interface PluginStorePaymentProvider {
    CheckoutSession createCheckoutSession(PaymentRequest request);

    PaymentVerification verifyPayment(PaymentConfirmation confirmation);

    record PaymentRequest(UUID pluginId, String pluginName, String userId, BigDecimal amount, String currency) {
    }

    record CheckoutSession(String reference, URI checkoutUri) {
    }

    record PaymentConfirmation(String reference) {
    }

    record PaymentVerification(boolean verified, String transactionId, UUID pluginId, String userId,
                               BigDecimal amount, String currency) {
    }
}