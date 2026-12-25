package de.bytestore.plugin.store;

import de.bytestore.plugin.entity.PluginStoreLicense;
import de.bytestore.plugin.entity.PluginStorePlugin;
import de.bytestore.plugin.entity.PluginStoreVersion;
import de.bytestore.plugin.store.configuration.PluginStoreProperties;
import io.jmix.core.DataManager;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.util.UUID;

/** Resolves current and historical plugin artifacts after enforcing free or licensed access rules. */
@Service
@ConditionalOnProperty(prefix = "jmix.store", name = "enabled", havingValue = "true", matchIfMissing = true)
public class PluginStoreDownloadService {
    private final DataManager dataManager;
    private final PluginStoreProperties properties;
    private final ObjectProvider<PluginStoreAuthProvider> authProvider;
    private final ObjectProvider<PluginStoreFileStorage> fileStorage;

    /** Creates the download service with persistence, configuration, authentication, and file storage. */
    public PluginStoreDownloadService(DataManager dataManager, PluginStoreProperties properties,
                                      ObjectProvider<PluginStoreAuthProvider> authProvider,
                                      ObjectProvider<PluginStoreFileStorage> fileStorage) {
        this.dataManager = dataManager;
        this.properties = properties;
        this.authProvider = authProvider;
        this.fileStorage = fileStorage;
    }

    /** Resolves the current artifact for a published plugin and increments its download count. */
    public Path getDownloadPath(String slug) {
        PluginStorePlugin plugin = getPublishedPlugin(slug);
        return resolveAuthorizedDownload(plugin, plugin.getArtifactPath());
    }

    /** Resolves a historical release artifact for a published plugin and increments its download count. */
    public Path getVersionDownloadPath(String slug, String version) {
        PluginStorePlugin plugin = getPublishedPlugin(slug);
        PluginStoreVersion pluginVersion = dataManager.load(PluginStoreVersion.class)
                .query("select v from plugin_StoreVersion v where v.pluginId = :pluginId and v.version = :version")
                .parameter("pluginId", plugin.getId()).parameter("version", version).optional()
                .orElseThrow(() -> new IllegalArgumentException("Plugin version not found"));
        return resolveAuthorizedDownload(plugin, pluginVersion.getArtifactPath());
    }

    /** Enforces license checks for paid plugins, resolves the file, and records the download. */
    private Path resolveAuthorizedDownload(PluginStorePlugin plugin, String artifactPath) {
        if (plugin.isPaid()) {
            if (!properties.getPaidPlugins().isEnabled()) {
                throw new SecurityException("Paid plugin downloads are disabled");
            }
            PluginStoreAuthProvider auth = requireAuthProvider();
            String userId = requireCurrentUser(auth);
            boolean hasLicense = dataManager.load(PluginStoreLicense.class)
                    .query("select l from plugin_StoreLicense l where l.pluginId = :pluginId and l.userId = :userId and l.active = true")
                    .parameter("pluginId", plugin.getId()).parameter("userId", userId).optional().isPresent();
            if (!hasLicense || !auth.hasPurchased(userId, plugin.getId())) {
                throw new SecurityException("A valid license is required to download this plugin");
            }
        }
        if (artifactPath == null || artifactPath.isBlank()) {
            throw new IllegalStateException("Plugin artifact is unavailable");
        }
        PluginStoreFileStorage storage = fileStorage.getIfAvailable();
        if (storage == null) {
            throw new IllegalStateException("Plugin Store uploads are disabled");
        }
        Path path = storage.resolve(artifactPath);
        plugin.setDownloadCount(plugin.getDownloadCount() + 1L);
        dataManager.save(plugin);
        return path;
    }

    /** Loads an active published plugin or reports that it is unavailable. */
    private PluginStorePlugin getPublishedPlugin(String slug) {
        return dataManager.load(PluginStorePlugin.class)
                .query("select p from plugin_StorePlugin p where p.slug = :slug and p.published = true and p.active = true")
                .parameter("slug", slug).optional()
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