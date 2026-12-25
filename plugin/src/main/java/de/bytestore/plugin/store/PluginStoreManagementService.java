package de.bytestore.plugin.store;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.bytestore.plugin.entity.PluginStoreImage;
import de.bytestore.plugin.entity.PluginStorePlugin;
import de.bytestore.plugin.entity.PluginStoreVersion;
import de.bytestore.plugin.store.configuration.PluginStoreProperties;
import io.jmix.core.DataManager;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@ConditionalOnProperty(prefix = "jmix.store", name = "enabled", havingValue = "true", matchIfMissing = true)
public class PluginStoreManagementService {
    private static final String ADMIN_PERMISSION = "store:admin";
    private static final String PUBLISH_PERMISSION = "store:publish";

    private final DataManager dataManager;
    private final PluginStoreProperties properties;
    private final ObjectProvider<PluginStoreAuthProvider> authProvider;
    private final ObjectProvider<PluginStoreFileStorage> fileStorage;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public PluginStoreManagementService(DataManager dataManager, PluginStoreProperties properties,
                                        ObjectProvider<PluginStoreAuthProvider> authProvider,
                                        ObjectProvider<PluginStoreFileStorage> fileStorage) {
        this.dataManager = dataManager;
        this.properties = properties;
        this.authProvider = authProvider;
        this.fileStorage = fileStorage;
    }

    @Transactional
    public PluginStorePlugin createPlugin(PluginStorePlugin draft) {
        ensureDeveloperPortalEnabled();
        PluginStoreAuthProvider auth = requireAuthProvider();
        String userId = requireCurrentUser(auth);
        if (!auth.hasPermission(PUBLISH_PERMISSION) && !auth.hasPermission(ADMIN_PERMISSION)) {
            throw new SecurityException("The current user cannot publish plugins");
        }
        validateMetadata(draft);
        validatePaidPluginFeature(draft.getPrice());
        PluginStorePlugin plugin = dataManager.create(PluginStorePlugin.class);
        copyEditableMetadata(draft, plugin);
        plugin.setPublisherId(userId);
        plugin.setPublisherName(requiredText(draft.getPublisherName(), "Publisher name", 200));
        plugin.setCurrency(normalizeCurrency(draft.getCurrency()));
        plugin.setPrice(normalizePrice(draft.getPrice()));
        plugin.setCategories(normalizeTokens(draft.getCategories()));
        plugin.setTags(normalizeTokens(draft.getTags()));
        plugin.setPublished(false);
        plugin.setActive(true);
        plugin.setDownloadCount(0L);
        OffsetDateTime now = OffsetDateTime.now();
        plugin.setCreatedAt(now);
        plugin.setUpdatedAt(now);
        return dataManager.save(plugin);
    }

    @Transactional
    public PluginStorePlugin updatePlugin(UUID id, PluginStorePlugin draft) {
        ensureDeveloperPortalEnabled();
        PluginStorePlugin plugin = loadById(id);
        requirePluginManager(plugin);
        validateMetadata(draft);
        validatePaidPluginFeature(draft.getPrice());
        copyEditableMetadata(draft, plugin);
        plugin.setPublisherName(requiredText(draft.getPublisherName(), "Publisher name", 200));
        plugin.setCurrency(normalizeCurrency(draft.getCurrency()));
        plugin.setPrice(normalizePrice(draft.getPrice()));
        plugin.setCategories(normalizeTokens(draft.getCategories()));
        plugin.setTags(normalizeTokens(draft.getTags()));
        plugin.setUpdatedAt(OffsetDateTime.now());
        return dataManager.save(plugin);
    }

    @Transactional
    public PluginStorePlugin setPublished(UUID id, boolean published) {
        ensureDeveloperPortalEnabled();
        PluginStorePlugin plugin = loadById(id);
        requirePluginManager(plugin);
        if (published && (plugin.getArtifactPath() == null || plugin.getArtifactPath().isBlank())) {
            throw new IllegalStateException("Upload a plugin artifact before publishing");
        }
        if (published) {
            validatePaidPluginFeature(plugin.getPrice());
        }
        plugin.setPublished(published);
        if (published) {
            plugin.setPublishedAt(OffsetDateTime.now());
        }
        plugin.setUpdatedAt(OffsetDateTime.now());
        return dataManager.save(plugin);
    }

    @Transactional
    public PluginStorePlugin uploadArtifact(UUID id, String filename, byte[] content) {
        ensureDeveloperPortalEnabled();
        PluginStorePlugin plugin = loadById(id);
        requirePluginManager(plugin);
        String path = requireFileStorage().saveArtifact(plugin.getId(), filename, content);
        plugin.setArtifactPath(path);
        plugin.setPublished(false);
        plugin.setUpdatedAt(OffsetDateTime.now());
        plugin = dataManager.save(plugin);
        PluginStoreVersion version = dataManager.load(PluginStoreVersion.class)
                .query("select v from plugin_StoreVersion v where v.pluginId = :pluginId and v.version = :version")
                .parameter("pluginId", plugin.getId()).parameter("version", plugin.getVersion())
                .optional().orElseGet(() -> dataManager.create(PluginStoreVersion.class));
        version.setPluginId(plugin.getId());
        version.setVersion(plugin.getVersion());
        version.setArtifactPath(path);
        version.setSupportedJmixVersions(plugin.getSupportedJmixVersions());
        version.setReleaseNotes(plugin.getReleaseNotes());
        version.setReleasedAt(OffsetDateTime.now());
        dataManager.save(version);
        return plugin;
    }

    @Transactional
    public PluginStorePlugin uploadLogo(UUID id, String contentType, byte[] content) {
        ensureDeveloperPortalEnabled();
        PluginStorePlugin plugin = loadById(id);
        requirePluginManager(plugin);
        plugin.setLogoPath(requireFileStorage().saveImage(plugin.getId(), contentType, content));
        plugin.setUpdatedAt(OffsetDateTime.now());
        return dataManager.save(plugin);
    }

    @Transactional
    public PluginStoreImage uploadScreenshot(UUID id, String contentType, String altText, byte[] content) {
        ensureDeveloperPortalEnabled();
        PluginStorePlugin plugin = loadById(id);
        requirePluginManager(plugin);
        if (altText != null && altText.trim().length() > 300) {
            throw new IllegalArgumentException("Image alt text must be at most 300 characters");
        }
        String path = requireFileStorage().saveImage(plugin.getId(), contentType, content);
        Integer displayOrder = dataManager.loadValue(
                        "select coalesce(max(i.displayOrder), -1) + 1 from plugin_StoreImage i where i.pluginId = :pluginId",
                        Integer.class)
                .parameter("pluginId", plugin.getId()).one();
        PluginStoreImage image = dataManager.create(PluginStoreImage.class);
        image.setPluginId(plugin.getId());
        image.setStoragePath(path);
        image.setAltText(altText == null ? null : altText.trim());
        image.setDisplayOrder(displayOrder);
        image.setUploadedAt(OffsetDateTime.now());
        return dataManager.save(image);
    }

    @Transactional
    public void removeLogo(UUID id) {
        ensureDeveloperPortalEnabled();
        PluginStorePlugin plugin = loadById(id);
        requirePluginManager(plugin);
        if (plugin.getLogoPath() != null) {
            requireFileStorage().delete(plugin.getLogoPath());
            plugin.setLogoPath(null);
            plugin.setUpdatedAt(OffsetDateTime.now());
            dataManager.save(plugin);
        }
    }

    @Transactional
    public void removeScreenshot(UUID pluginId, UUID imageId) {
        ensureDeveloperPortalEnabled();
        PluginStorePlugin plugin = loadById(pluginId);
        requirePluginManager(plugin);
        PluginStoreImage image = dataManager.load(PluginStoreImage.class).id(imageId).optional()
                .orElseThrow(() -> new IllegalArgumentException("Plugin image not found"));
        if (!plugin.getId().equals(image.getPluginId())) {
            throw new IllegalArgumentException("Plugin image not found");
        }
        requireFileStorage().delete(image.getStoragePath());
        dataManager.remove(image);
    }

    private PluginStorePlugin loadById(UUID id) {
        return dataManager.load(PluginStorePlugin.class).id(id).optional()
                .orElseThrow(() -> new IllegalArgumentException("Plugin not found"));
    }

    private void ensureDeveloperPortalEnabled() {
        if (!properties.getDeveloperPortal().isEnabled()) {
            throw new IllegalStateException("The developer portal is disabled");
        }
    }

    private void requirePluginManager(PluginStorePlugin plugin) {
        PluginStoreAuthProvider auth = requireAuthProvider();
        String userId = requireCurrentUser(auth);
        if (!userId.equals(plugin.getPublisherId()) && !auth.hasPermission(ADMIN_PERMISSION)) {
            throw new SecurityException("The current user cannot manage this plugin");
        }
    }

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

    private PluginStoreFileStorage requireFileStorage() {
        PluginStoreFileStorage storage = fileStorage.getIfAvailable();
        if (storage == null) {
            throw new IllegalStateException("Plugin Store uploads are disabled");
        }
        return storage;
    }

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

    private void validateMetadata(PluginStorePlugin draft) {
        if (draft == null) {
            throw new IllegalArgumentException("Plugin metadata is required");
        }
        String slug = requiredText(draft.getSlug(), "Slug", 120);
        if (!slug.matches("[a-z0-9]+(?:-[a-z0-9]+)*")) {
            throw new IllegalArgumentException("Slug must contain lowercase letters, digits, and single hyphens");
        }
        String version = requiredText(draft.getVersion(), "Version", 80);
        if (!version.matches("[A-Za-z0-9][A-Za-z0-9.+_-]{0,79}")) {
            throw new IllegalArgumentException("Version must use only letters, digits, dots, plus, underscores, and hyphens");
        }
        requiredText(draft.getName(), "Name", 200);
        requiredText(draft.getSummary(), "Summary", 500);
        requiredText(draft.getPublisherName(), "Publisher name", 200);
        if (draft.getDescription() != null && draft.getDescription().length() > 100_000) {
            throw new IllegalArgumentException("Description must be at most 100000 characters");
        }
        if (draft.getReleaseNotes() != null && draft.getReleaseNotes().length() > 100_000) {
            throw new IllegalArgumentException("Release notes must be at most 100000 characters");
        }
        if (draft.getSupportedJmixVersions() != null && draft.getSupportedJmixVersions().length() > 500) {
            throw new IllegalArgumentException("Supported Jmix versions must be at most 500 characters");
        }
        normalizePrice(draft.getPrice());
        normalizeCurrency(draft.getCurrency());
        if (draft.getExternalLinks() != null && !draft.getExternalLinks().isBlank()) {
            if (draft.getExternalLinks().length() > 20_000) {
                throw new IllegalArgumentException("External links must be at most 20000 characters");
            }
            validateExternalLinks(draft.getExternalLinks());
        }
    }

    private void validatePaidPluginFeature(BigDecimal price) {
        if (price != null && price.signum() > 0 && !properties.getPaidPlugins().isEnabled()) {
            throw new IllegalStateException("Paid plugins are disabled");
        }
    }

    private void validateExternalLinks(String links) {
        try {
            JsonNode root = objectMapper.readTree(links);
            if (root == null || !root.isArray()) {
                throw new IllegalArgumentException("External links must be a JSON array");
            }
            if (root.size() > 25) {
                throw new IllegalArgumentException("At most 25 external links are allowed");
            }
            for (JsonNode link : root) {
                JsonNode urlNode = link.get("url");
                if (!link.isObject() || urlNode == null || !urlNode.isTextual()) {
                    throw new IllegalArgumentException("Each external link must include a URL");
                }
                if (link.path("title").asText().length() > 120 || link.path("icon").asText().length() > 100) {
                    throw new IllegalArgumentException("External link title or icon exceeds the allowed length");
                }
                URI uri = URI.create(urlNode.asText());
                if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null) {
                    throw new IllegalArgumentException("External links must use a valid HTTPS URL");
                }
            }
        } catch (IOException | IllegalArgumentException e) {
            if (e instanceof IllegalArgumentException illegalArgumentException) {
                throw illegalArgumentException;
            }
            throw new IllegalArgumentException("External links contain invalid JSON", e);
        }
    }

    private void copyEditableMetadata(PluginStorePlugin source, PluginStorePlugin target) {
        target.setSlug(requiredText(source.getSlug(), "Slug", 120));
        target.setName(requiredText(source.getName(), "Name", 200));
        target.setSummary(requiredText(source.getSummary(), "Summary", 500));
        target.setDescription(source.getDescription());
        target.setReleaseNotes(source.getReleaseNotes());
        target.setVersion(requiredText(source.getVersion(), "Version", 80));
        target.setSupportedJmixVersions(source.getSupportedJmixVersions());
        target.setExternalLinks(source.getExternalLinks());
    }

    private String normalizeCurrency(String currency) {
        String defaultCurrency = properties.getCurrency() == null ? "EUR" : properties.getCurrency();
        String normalized = currency == null || currency.isBlank()
                ? defaultCurrency.trim().toUpperCase(Locale.ROOT) : currency.trim().toUpperCase(Locale.ROOT);
        if (!normalized.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException("Currency must be a three-letter ISO currency code");
        }
        return normalized;
    }

    private static BigDecimal normalizePrice(BigDecimal price) {
        BigDecimal normalized = price == null ? BigDecimal.ZERO : price;
        if (normalized.signum() < 0 || normalized.scale() > 4 || normalized.precision() > 19) {
            throw new IllegalArgumentException("Price must be non-negative with at most four decimal places");
        }
        return normalized.stripTrailingZeros();
    }

    private static String normalizeTokens(String value) {
        if (value == null || value.isBlank()) {
            return "||";
        }
        List<String> tokens = java.util.Arrays.stream(value.split("[,|]"))
                .map(PluginStoreManagementService::normalizeToken)
                .filter(token -> !token.isBlank())
                .distinct()
                .toList();
        String normalized = "|" + String.join("|", tokens) + "|";
        if (normalized.length() > 2000) {
            throw new IllegalArgumentException("Categories and tags must be at most 2000 characters");
        }
        return normalized;
    }

    private static String normalizeToken(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT).replace("|", "");
    }

    private static String requiredText(String value, String field, int maximumLength) {
        if (value == null || value.isBlank() || value.trim().length() > maximumLength) {
            throw new IllegalArgumentException(field + " is required and must be at most " + maximumLength + " characters");
        }
        return value.trim();
    }
}