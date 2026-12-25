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

@Service
@ConditionalOnProperty(prefix = "jmix.store", name = "enabled", havingValue = "true", matchIfMissing = true)
public class PluginStoreDownloadService {
    private final DataManager dataManager;
    private final PluginStoreProperties properties;
    private final ObjectProvider<PluginStoreAuthProvider> authProvider;
    private final ObjectProvider<PluginStoreFileStorage> fileStorage;

    public PluginStoreDownloadService(DataManager dataManager, PluginStoreProperties properties,
                                      ObjectProvider<PluginStoreAuthProvider> authProvider,
                                      ObjectProvider<PluginStoreFileStorage> fileStorage) {
        this.dataManager = dataManager;
        this.properties = properties;
        this.authProvider = authProvider;
        this.fileStorage = fileStorage;
    }

    public Path getDownloadPath(String slug) {
        PluginStorePlugin plugin = getPublishedPlugin(slug);
        return resolveAuthorizedDownload(plugin, plugin.getArtifactPath());
    }

    public Path getVersionDownloadPath(String slug, String version) {
        PluginStorePlugin plugin = getPublishedPlugin(slug);
        PluginStoreVersion pluginVersion = dataManager.load(PluginStoreVersion.class)
                .query("select v from plugin_StoreVersion v where v.pluginId = :pluginId and v.version = :version")
                .parameter("pluginId", plugin.getId()).parameter("version", version).optional()
                .orElseThrow(() -> new IllegalArgumentException("Plugin version not found"));
        return resolveAuthorizedDownload(plugin, pluginVersion.getArtifactPath());
    }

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

    private PluginStorePlugin getPublishedPlugin(String slug) {
        return dataManager.load(PluginStorePlugin.class)
                .query("select p from plugin_StorePlugin p where p.slug = :slug and p.published = true and p.active = true")
                .parameter("slug", slug).optional()
                .orElseThrow(() -> new IllegalArgumentException("Plugin not found"));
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