package de.bytestore.plugin.store;

import de.bytestore.plugin.entity.PluginStoreVersion;

import java.time.OffsetDateTime;
import java.util.UUID;

public record PluginStoreVersionDto(UUID id, String version, String releaseNotes, String supportedJmixVersions,
                                    OffsetDateTime releasedAt) {
    public static PluginStoreVersionDto from(PluginStoreVersion version) {
        return new PluginStoreVersionDto(version.getId(), version.getVersion(), version.getReleaseNotes(),
                version.getSupportedJmixVersions(), version.getReleasedAt());
    }
}