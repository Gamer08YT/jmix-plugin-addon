package de.bytestore.plugin.store;

import java.math.BigDecimal;
import java.net.URI;
import java.util.UUID;

/** Payment integration contract; the store never accepts client-provided payment status as purchase proof. */
public interface PluginStorePaymentProvider {
    /** Creates a checkout session for the supplied plugin, user, amount, and currency. */
    CheckoutSession createCheckoutSession(PaymentRequest request);

    /** Verifies a payment confirmation against the payment processor's trusted records. */
    PaymentVerification verifyPayment(PaymentConfirmation confirmation);

    /** Contains the server-validated information needed to create a checkout session. */
    record PaymentRequest(UUID pluginId, String pluginName, String userId, BigDecimal amount, String currency) {
    }

    /** Identifies a checkout session and the HTTPS URI to which the customer should be redirected. */
    record CheckoutSession(String reference, URI checkoutUri) {
    }

    /** Carries the payment-provider reference returned when a customer completes checkout. */
    record PaymentConfirmation(String reference) {
    }

    /** Contains the payment provider's verified transaction details used to grant a license. */
    record PaymentVerification(boolean verified, String transactionId, UUID pluginId, String userId,
                               BigDecimal amount, String currency) {
    }
}