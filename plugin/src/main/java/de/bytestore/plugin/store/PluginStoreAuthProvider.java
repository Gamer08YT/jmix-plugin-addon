package de.bytestore.plugin.store;

import java.util.Optional;
import java.util.UUID;

/** Authentication and authorization extension point for a host application. */
public interface PluginStoreAuthProvider {
    boolean isAuthenticated();

    Optional<String> getCurrentUserId();

    boolean hasPermission(String permission);

    boolean hasPurchased(String userId, UUID pluginId);
}