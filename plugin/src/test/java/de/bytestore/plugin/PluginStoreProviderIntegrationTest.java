package de.bytestore.plugin;

import de.bytestore.plugin.entity.PluginStoreLicense;
import de.bytestore.plugin.entity.PluginStorePlugin;
import de.bytestore.plugin.entity.PluginStorePurchase;
import de.bytestore.plugin.store.PluginStoreAuthProvider;
import de.bytestore.plugin.store.PluginStorePaymentProvider;
import de.bytestore.plugin.store.PluginStorePluginDto;
import de.bytestore.plugin.store.PluginStorePurchaseResult;
import de.bytestore.plugin.store.PluginStoreService;
import de.bytestore.plugin.store.configuration.PluginStoreProperties;
import io.jmix.core.UnconstrainedDataManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import java.io.ByteArrayOutputStream;
import java.awt.image.BufferedImage;
import java.math.BigDecimal;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import javax.imageio.ImageIO;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties = "jmix.store.auth.enabled=true")
@Import(PluginStoreProviderIntegrationTest.ProviderConfiguration.class)
class PluginStoreProviderIntegrationTest {
    @TestConfiguration(proxyBeanMethods = false)
    static class ProviderConfiguration {
        @Bean
        @Primary
        TestAuthProvider pluginStoreAuthProvider() {
            return new TestAuthProvider();
        }

        @Bean
        @Primary
        TestPaymentProvider pluginStorePaymentProvider() {
            return new TestPaymentProvider();
        }
    }

    static class TestAuthProvider implements PluginStoreAuthProvider {
        private String userId = "publisher";
        private boolean authenticated = true;
        private final Set<String> permissions = new HashSet<>(Set.of("store:publish"));
        private final Set<UUID> purchasedPlugins = new HashSet<>();

        @Override
        public boolean isAuthenticated() {
            return authenticated;
        }

        @Override
        public Optional<String> getCurrentUserId() {
            return authenticated ? Optional.of(userId) : Optional.empty();
        }

        @Override
        public boolean hasPermission(String permission) {
            return authenticated && permissions.contains(permission);
        }

        @Override
        public boolean hasPurchased(String userId, UUID pluginId) {
            return purchasedPlugins.contains(pluginId);
        }
    }

    static class TestPaymentProvider implements PluginStorePaymentProvider {
        private PaymentRequest request;
        private String reference;
        private boolean verified = true;

        @Override
        public CheckoutSession createCheckoutSession(PaymentRequest request) {
            this.request = request;
            this.reference = UUID.randomUUID().toString();
            return new CheckoutSession(reference, URI.create("https://payments.example.test/checkout"));
        }

        @Override
        public PaymentVerification verifyPayment(PaymentConfirmation confirmation) {
            boolean matchingReference = reference != null && reference.equals(confirmation.reference());
            return new PaymentVerification(verified && matchingReference, "transaction-" + reference,
                    request.pluginId(), request.userId(), request.amount(), request.currency());
        }
    }

    @Autowired
    private UnconstrainedDataManager dataManager;

    @Autowired
    private PluginStoreService storeService;

    @Autowired
    private PluginStoreProperties properties;

    @Autowired
    private TestAuthProvider authProvider;

    @Autowired
    private TestPaymentProvider paymentProvider;

    @TempDir
    private Path tempDir;

    @BeforeEach
    void setUp() {
        properties.getUploads().setDirectory(tempDir);
        authProvider.userId = "publisher";
        authProvider.authenticated = true;
        authProvider.permissions.clear();
        authProvider.permissions.add("store:publish");
        authProvider.purchasedPlugins.clear();
        paymentProvider.verified = true;
        paymentProvider.reference = null;
        paymentProvider.request = null;
    }

    @Test
    void publisherCanReleasePluginAndVerifiedBuyerReceivesDownloadEntitlement() throws Exception {
        PluginStorePlugin draft = pluginDraft("paid-plugin-" + UUID.randomUUID());
        PluginStorePlugin plugin = storeService.createPlugin(draft);
        plugin = storeService.uploadArtifact(plugin.getId(), "release.jar", createJar());
        storeService.setPublished(plugin.getId(), true);
        assertEquals(1, storeService.getVersions(plugin.getSlug()).size());
        assertEquals("Release notes", storeService.getVersions(plugin.getSlug()).getFirst().releaseNotes());

        storeService.uploadLogo(plugin.getId(), "image/png", createPng());
        assertTrue(Files.isRegularFile(storeService.getLogoPath(plugin.getSlug())));
        var screenshot = storeService.uploadScreenshot(plugin.getId(), "image/png", "Example screenshot", createPng());
        assertEquals(1, storeService.getScreenshots(plugin.getSlug()).size());

        PluginStorePaymentProvider.CheckoutSession checkout = storeService.createCheckout(plugin.getId());
        assertEquals("https", checkout.checkoutUri().getScheme());
        String pluginSlug = plugin.getSlug();
        PluginStorePurchaseResult purchaseResult = storeService.completePurchase(
                new PluginStorePaymentProvider.PaymentConfirmation(checkout.reference()));

        assertNotNull(purchaseResult.licenseKey());
        PluginStoreLicense license = dataManager.load(PluginStoreLicense.class)
                .query("select l from plugin_StoreLicense l where l.licenseKey = :licenseKey")
                .parameter("licenseKey", purchaseResult.licenseKey()).one();
        assertTrue(license.getActive());
        assertEquals(plugin.getId(), license.getPluginId());
        assertEquals(1, dataManager.load(PluginStorePurchase.class)
                .query("select p from plugin_StorePurchase p where p.pluginId = :pluginId")
                .parameter("pluginId", plugin.getId()).list().size());

        assertThrows(SecurityException.class, () -> storeService.getDownloadPath(pluginSlug));
        authProvider.purchasedPlugins.add(plugin.getId());
        Path download = storeService.getDownloadPath(pluginSlug);
        assertTrue(Files.isRegularFile(download));

        storeService.removeLogo(plugin.getId());
        storeService.removeScreenshot(plugin.getId(), screenshot.getId());
        assertTrue(storeService.getScreenshots(pluginSlug).isEmpty());

        paymentProvider.verified = false;
        assertThrows(SecurityException.class, () -> storeService.completePurchase(
                new PluginStorePaymentProvider.PaymentConfirmation(checkout.reference())));
        assertEquals(1, dataManager.load(PluginStorePurchase.class)
                .query("select p from plugin_StorePurchase p where p.pluginId = :pluginId")
                .parameter("pluginId", plugin.getId()).list().size());
    }

    @Test
    void publishersCannotEditAnotherPublishersPlugin() {
        PluginStorePlugin plugin = storeService.createPlugin(pluginDraft("owned-plugin-" + UUID.randomUUID()));
        authProvider.userId = "another-user";
        PluginStorePluginDto draft = PluginStorePluginDto.from(plugin);
        PluginStorePlugin attemptedUpdate = pluginDraft(plugin.getSlug());
        attemptedUpdate.setName("Unauthorized change");

        assertThrows(SecurityException.class, () -> storeService.updatePlugin(plugin.getId(), attemptedUpdate));
        assertEquals(draft.name(), dataManager.load(PluginStorePlugin.class).id(plugin.getId()).one().getName());
    }

    @Test
    void publisherPermissionIsRequiredToCreatePlugins() {
        authProvider.permissions.clear();
        assertThrows(SecurityException.class,
                () -> storeService.createPlugin(pluginDraft("no-permission-" + UUID.randomUUID())));
    }

    private static PluginStorePlugin pluginDraft(String slug) {
        PluginStorePlugin plugin = new PluginStorePlugin();
        plugin.setSlug(slug);
        plugin.setName("Store test plugin");
        plugin.setSummary("A plugin for store integration tests");
        plugin.setDescription("Release notes");
        plugin.setReleaseNotes("Release notes");
        plugin.setPublisherName("Test publisher");
        plugin.setVersion("1.0.0");
        plugin.setPrice(new BigDecimal("9.99"));
        plugin.setCurrency("EUR");
        plugin.setCategories("development");
        plugin.setTags("test");
        plugin.setCreatedAt(OffsetDateTime.now());
        return plugin;
    }

    private static byte[] createJar() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (JarOutputStream jar = new JarOutputStream(output)) {
            jar.putNextEntry(new JarEntry("META-INF/test.txt"));
            jar.write("test".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            jar.closeEntry();
        }
        return output.toByteArray();
    }

    private static byte[] createPng() throws Exception {
        BufferedImage image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }
}