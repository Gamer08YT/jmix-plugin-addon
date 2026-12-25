package de.bytestore.plugin.store;

import java.util.UUID;

public record PluginStoreImageDto(UUID id, String altText, Integer displayOrder) {
}