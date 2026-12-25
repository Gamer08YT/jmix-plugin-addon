package de.bytestore.plugin.store;

import java.util.Optional;
import java.util.UUID;

/** Authentication and authorization extension point that host applications implement for the store. */
public interface PluginStoreAuthProvider {
    /** Returns whether the current request has an authenticated user. */
    boolean isAuthenticated();

    /** Returns the stable identifier of the current user, if available. */
    Optional<String> getCurrentUserId();

    /** Checks whether the current user has the supplied store permission. */
    boolean hasPermission(String permission);

    /** Checks whether the specified user has purchased the given plugin. */
    boolean hasPurchased(String userId, UUID pluginId);
}