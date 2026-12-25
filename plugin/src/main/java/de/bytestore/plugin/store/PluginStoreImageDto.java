package de.bytestore.plugin.store;

import java.util.UUID;

/** Public screenshot metadata without exposing its storage path. */
public record PluginStoreImageDto(UUID id, String altText, Integer displayOrder) {
}