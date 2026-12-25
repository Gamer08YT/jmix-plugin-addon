package de.bytestore.plugin.store;

import de.bytestore.plugin.entity.PluginStorePlugin;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record PluginStorePluginDto(UUID id, String slug, String name, String summary, String description,
                                   String releaseNotes,
                                   String publisherName, String version, BigDecimal price, String currency,
                                   String categories, String tags, String supportedJmixVersions,
                                   String externalLinks, boolean published, long downloadCount,
                                   OffsetDateTime createdAt, OffsetDateTime updatedAt, OffsetDateTime publishedAt,
                                   boolean hasLogo) {
    public static PluginStorePluginDto from(PluginStorePlugin plugin) {
        return new PluginStorePluginDto(plugin.getId(), plugin.getSlug(), plugin.getName(), plugin.getSummary(),
                plugin.getDescription(), plugin.getReleaseNotes(), plugin.getPublisherName(), plugin.getVersion(), plugin.getPrice(),
                plugin.getCurrency(), plugin.getCategories(), plugin.getTags(), plugin.getSupportedJmixVersions(),
                plugin.getExternalLinks(), plugin.getPublished(), plugin.getDownloadCount(), plugin.getCreatedAt(),
                plugin.getUpdatedAt(), plugin.getPublishedAt(), plugin.getLogoPath() != null);
    }
}