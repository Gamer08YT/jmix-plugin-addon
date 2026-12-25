package de.bytestore.plugin.store;

/** Result returned after a verified purchase has been recorded and a license issued. */
public record PluginStorePurchaseResult(String licenseKey) {
}