package de.bytestore.plugin.store;

import de.bytestore.plugin.entity.PluginStoreVersion;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Public release metadata that does not expose the stored artifact path. */
public record PluginStoreVersionDto(UUID id, String version, String releaseNotes, String supportedJmixVersions,
                                    OffsetDateTime releasedAt) {
    /** Converts a persisted release entity to its public API representation. */
    public static PluginStoreVersionDto from(PluginStoreVersion version) {
        return new PluginStoreVersionDto(version.getId(), version.getVersion(), version.getReleaseNotes(),
                version.getSupportedJmixVersions(), version.getReleasedAt());
    }
}