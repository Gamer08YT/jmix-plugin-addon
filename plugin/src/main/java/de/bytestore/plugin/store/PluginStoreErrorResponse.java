package de.bytestore.plugin.store;

/** JSON response body containing a store API error message. */
public record PluginStoreErrorResponse(String error) {
}