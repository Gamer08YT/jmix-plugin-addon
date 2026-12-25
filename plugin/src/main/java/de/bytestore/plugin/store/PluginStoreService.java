package de.bytestore.plugin.store;

import de.bytestore.plugin.entity.PluginStoreImage;
import de.bytestore.plugin.entity.PluginStorePlugin;
import de.bytestore.plugin.entity.PluginStoreVersion;
import de.bytestore.plugin.store.configuration.PluginStoreProperties;
import io.jmix.core.DataManager;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

/** Facade that delegates catalog, publisher, payment, and download operations to focused services. */
@Service
@ConditionalOnProperty(prefix = "jmix.store", name = "enabled", havingValue = "true", matchIfMissing = true)
public class PluginStoreService {
    private final DataManager dataManager;
    private final PluginStoreProperties properties;
    private final ObjectProvider<PluginStoreFileStorage> fileStorage;
    private final PluginStoreSearchService searchService;
    private final PluginStoreManagementService managementService;
    private final PluginStorePaymentService paymentService;
    private final PluginStoreDownloadService downloadService;

    /** Creates the facade with its persistence, configuration, and feature-specific collaborators. */
    public PluginStoreService(DataManager dataManager, PluginStoreProperties properties,
                              ObjectProvider<PluginStoreFileStorage> fileStorage,
                              PluginStoreSearchService searchService,
                              PluginStoreManagementService managementService,
                              PluginStorePaymentService paymentService,
                              PluginStoreDownloadService downloadService) {
        this.dataManager = dataManager;
        this.properties = properties;
        this.fileStorage = fileStorage;
        this.searchService = searchService;
        this.managementService = managementService;
        this.paymentService = paymentService;
        this.downloadService = downloadService;
    }

    /** Searches the public catalog using the requested filters and pagination. */
    public PluginStorePage search(PluginStoreSearch search) {
        return searchService.search(search);
    }

    /** Loads an active published plugin, hiding paid entries when paid plugins are disabled. */
    public PluginStorePlugin getPublishedPlugin(String slug) {
        String priceFilter = properties.getPaidPlugins().isEnabled() ? "" : " and p.price = 0";
        return dataManager.load(PluginStorePlugin.class)
                .query("select p from plugin_StorePlugin p where p.slug = :slug and p.published = true and p.active = true" + priceFilter)
                .parameter("slug", slug).optional()
                .orElseThrow(() -> new IllegalArgumentException("Plugin not found"));
    }

    /** Creates an unpublished plugin draft owned by the authenticated publisher. */
    public PluginStorePlugin createPlugin(PluginStorePlugin draft) {
        return managementService.createPlugin(draft);
    }

    /** Updates editable metadata for a plugin the current user is allowed to manage. */
    public PluginStorePlugin updatePlugin(UUID id, PluginStorePlugin draft) {
        return managementService.updatePlugin(id, draft);
    }

    /** Changes a managed plugin's publication state. */
    public PluginStorePlugin setPublished(UUID id, boolean published) {
        return managementService.setPublished(id, published);
    }

    /** Stores a plugin JAR and records its release metadata. */
    public PluginStorePlugin uploadArtifact(UUID id, String filename, byte[] content) {
        return managementService.uploadArtifact(id, filename, content);
    }

    /** Stores or replaces the catalog logo for a managed plugin. */
    public PluginStorePlugin uploadLogo(UUID id, String contentType, byte[] content) {
        return managementService.uploadLogo(id, contentType, content);
    }

    /** Stores a screenshot and associates it with a managed plugin. */
    public PluginStoreImage uploadScreenshot(UUID id, String contentType, String altText, byte[] content) {
        return managementService.uploadScreenshot(id, contentType, altText, content);
    }

    /** Removes the logo associated with a managed plugin, if one exists. */
    public void removeLogo(UUID id) {
        managementService.removeLogo(id);
    }

    /** Removes a screenshot after validating its association with the managed plugin. */
    public void removeScreenshot(UUID pluginId, UUID imageId) {
        managementService.removeScreenshot(pluginId, imageId);
    }

    /** Resolves the stored logo path for a publicly visible plugin. */
    public Path getLogoPath(String slug) {
        PluginStorePlugin plugin = getPublishedPlugin(slug);
        if (plugin.getLogoPath() == null) {
            throw new IllegalArgumentException("Plugin logo is not available");
        }
        return requireFileStorage().resolve(plugin.getLogoPath());
    }

    /** Resolves a screenshot path only when the image belongs to the published plugin. */
    public Path getScreenshotPath(String slug, UUID imageId) {
        PluginStorePlugin plugin = getPublishedPlugin(slug);
        PluginStoreImage image = dataManager.load(PluginStoreImage.class).id(imageId).optional()
                .orElseThrow(() -> new IllegalArgumentException("Plugin image not found"));
        if (!plugin.getId().equals(image.getPluginId())) {
            throw new IllegalArgumentException("Plugin image not found");
        }
        return requireFileStorage().resolve(image.getStoragePath());
    }

    /** Returns the screenshot metadata for a published plugin in display order. */
    public List<PluginStoreImageDto> getScreenshots(String slug) {
        PluginStorePlugin plugin = getPublishedPlugin(slug);
        return dataManager.load(PluginStoreImage.class)
                .query("select i from plugin_StoreImage i where i.pluginId = :pluginId order by i.displayOrder asc")
                .parameter("pluginId", plugin.getId()).list().stream()
                .map(image -> new PluginStoreImageDto(image.getId(), image.getAltText(), image.getDisplayOrder()))
                .toList();
    }

    /** Returns the release history for a published plugin, newest release first. */
    public List<PluginStoreVersionDto> getVersions(String slug) {
        PluginStorePlugin plugin = getPublishedPlugin(slug);
        return dataManager.load(PluginStoreVersion.class)
                .query("select v from plugin_StoreVersion v where v.pluginId = :pluginId order by v.releasedAt desc")
                .parameter("pluginId", plugin.getId()).list().stream()
                .map(PluginStoreVersionDto::from).toList();
    }

    /** Starts a checkout session for a paid plugin through the configured payment provider. */
    public PluginStorePaymentProvider.CheckoutSession createCheckout(UUID pluginId) {
        return paymentService.createCheckout(pluginId);
    }

    /** Verifies payment and creates a purchase record and license for the current user. */
    public PluginStorePurchaseResult completePurchase(PluginStorePaymentProvider.PaymentConfirmation confirmation) {
        return paymentService.completePurchase(confirmation);
    }

    /** Resolves the current artifact after checking the plugin's download authorization rules. */
    public Path getDownloadPath(String slug) {
        return downloadService.getDownloadPath(slug);
    }

    /** Resolves a specific release artifact after checking the plugin's download authorization rules. */
    public Path getVersionDownloadPath(String slug, String version) {
        return downloadService.getVersionDownloadPath(slug, version);
    }

    /** Returns the configured file store or fails when uploads are disabled. */
    private PluginStoreFileStorage requireFileStorage() {
        PluginStoreFileStorage storage = fileStorage.getIfAvailable();
        if (storage == null) {
            throw new IllegalStateException("Plugin Store uploads are disabled");
        }
        return storage;
    }
}