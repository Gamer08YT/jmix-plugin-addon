package de.bytestore.plugin.store;

import de.bytestore.plugin.entity.PluginStoreLicense;
import de.bytestore.plugin.entity.PluginStorePlugin;
import de.bytestore.plugin.entity.PluginStorePurchase;
import de.bytestore.plugin.store.configuration.PluginStoreProperties;
import io.jmix.core.DataManager;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Verifies purchases and issues licenses using host-provided authentication and payment adapters. */
@Service
@ConditionalOnProperty(prefix = "jmix.store", name = "enabled", havingValue = "true", matchIfMissing = true)
public class PluginStorePaymentService {
    private final DataManager dataManager;
    private final PluginStoreProperties properties;
    private final ObjectProvider<PluginStoreAuthProvider> authProvider;
    private final ObjectProvider<PluginStorePaymentProvider> paymentProvider;

    /** Creates the payment service with persistence, configuration, authentication, and payment providers. */
    public PluginStorePaymentService(DataManager dataManager, PluginStoreProperties properties,
                                     ObjectProvider<PluginStoreAuthProvider> authProvider,
                                     ObjectProvider<PluginStorePaymentProvider> paymentProvider) {
        this.dataManager = dataManager;
        this.properties = properties;
        this.authProvider = authProvider;
        this.paymentProvider = paymentProvider;
    }

    /** Creates a provider checkout session for an active, published paid plugin and current user. */
    public PluginStorePaymentProvider.CheckoutSession createCheckout(UUID pluginId) {
        if (!properties.getPaidPlugins().isEnabled()) {
            throw new IllegalStateException("Paid plugins are disabled");
        }
        PluginStorePlugin plugin = loadById(pluginId);
        if (!plugin.getActive() || !plugin.getPublished() || !plugin.isPaid()) {
            throw new IllegalArgumentException("Plugin is not available for purchase");
        }
        String userId = requireCurrentUser(requireAuthProvider());
        PluginStorePaymentProvider provider = paymentProvider.getIfAvailable();
        if (provider == null) {
            throw new IllegalStateException("No payment provider is configured");
        }
        PluginStorePaymentProvider.CheckoutSession session = provider.createCheckoutSession(
                new PluginStorePaymentProvider.PaymentRequest(
                        plugin.getId(), plugin.getName(), userId, plugin.getPrice(), plugin.getCurrency()));
        if (session == null || session.reference() == null || session.reference().isBlank()
                || session.checkoutUri() == null || !"https".equalsIgnoreCase(session.checkoutUri().getScheme())
                || session.checkoutUri().getHost() == null || session.checkoutUri().getUserInfo() != null) {
            throw new IllegalStateException("Payment provider returned an invalid checkout session");
        }
        return session;
    }

    /** Verifies the provider confirmation before recording a unique purchase and issuing a license. */
    @Transactional
    public PluginStorePurchaseResult completePurchase(PluginStorePaymentProvider.PaymentConfirmation confirmation) {
        if (!properties.getPaidPlugins().isEnabled()) {
            throw new IllegalStateException("Paid plugins are disabled");
        }
        if (confirmation == null || confirmation.reference() == null || confirmation.reference().isBlank()) {
            throw new IllegalArgumentException("Payment reference is required");
        }
        String userId = requireCurrentUser(requireAuthProvider());
        PluginStorePaymentProvider provider = paymentProvider.getIfAvailable();
        if (provider == null) {
            throw new IllegalStateException("No payment provider is configured");
        }
        PluginStorePaymentProvider.PaymentVerification verification = provider.verifyPayment(confirmation);
        if (verification == null || !verification.verified() || verification.pluginId() == null
                || verification.transactionId() == null || verification.transactionId().isBlank()
                || verification.transactionId().length() > 255 || verification.amount() == null
                || verification.currency() == null || !userId.equals(verification.userId())) {
            throw new SecurityException("Payment could not be verified for the current user");
        }
        PluginStorePlugin plugin = loadById(verification.pluginId());
        if (!plugin.isPaid() || !plugin.getPublished() || !plugin.getActive()
                || plugin.getPrice().compareTo(verification.amount()) != 0
                || !plugin.getCurrency().equalsIgnoreCase(verification.currency())) {
            throw new SecurityException("Verified payment does not match the current plugin price");
        }
        boolean duplicate = dataManager.load(PluginStorePurchase.class)
                .query("select p from plugin_StorePurchase p where p.transactionId = :transactionId")
                .parameter("transactionId", verification.transactionId()).optional().isPresent();
        if (duplicate) {
            throw new IllegalArgumentException("Payment transaction was already used");
        }
        PluginStorePurchase purchase = dataManager.create(PluginStorePurchase.class);
        purchase.setPluginId(plugin.getId());
        purchase.setUserId(userId);
        purchase.setTransactionId(verification.transactionId());
        purchase.setPrice(plugin.getPrice());
        purchase.setCurrency(plugin.getCurrency());
        purchase.setPurchasedAt(OffsetDateTime.now());
        purchase = dataManager.save(purchase);

        PluginStoreLicense license = dataManager.create(PluginStoreLicense.class);
        license.setPluginId(plugin.getId());
        license.setPurchaseId(purchase.getId());
        license.setUserId(userId);
        license.setLicenseKey(UUID.randomUUID().toString());
        license.setActive(true);
        license.setCreatedAt(OffsetDateTime.now());
        dataManager.save(license);
        return new PluginStorePurchaseResult(license.getLicenseKey());
    }

    /** Loads a plugin by identifier or reports that it does not exist. */
    private PluginStorePlugin loadById(UUID id) {
        return dataManager.load(PluginStorePlugin.class).id(id).optional()
                .orElseThrow(() -> new IllegalArgumentException("Plugin not found"));
    }

    /** Returns the configured authentication adapter or fails when it is disabled or missing. */
    private PluginStoreAuthProvider requireAuthProvider() {
        if (!properties.getAuth().isEnabled()) {
            throw new SecurityException("Store authentication is not enabled");
        }
        PluginStoreAuthProvider auth = authProvider.getIfAvailable();
        if (auth == null) {
            throw new IllegalStateException("Store authentication is enabled but no auth provider is configured");
        }
        return auth;
    }

    /** Requires an authenticated user with a non-blank stable identifier within the supported length. */
    private static String requireCurrentUser(PluginStoreAuthProvider auth) {
        if (!auth.isAuthenticated()) {
            throw new SecurityException("Authentication is required");
        }
        String userId = auth.getCurrentUserId().filter(value -> !value.isBlank())
                .orElseThrow(() -> new SecurityException("The authenticated user has no stable ID"));
        if (userId.length() > 255) {
            throw new SecurityException("The authenticated user ID exceeds the supported length");
        }
        return userId;
    }
}