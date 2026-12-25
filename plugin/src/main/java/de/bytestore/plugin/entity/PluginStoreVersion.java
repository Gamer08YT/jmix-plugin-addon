package de.bytestore.plugin.entity;

import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.metamodel.annotation.JmixEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Persisted release metadata and artifact path for a particular plugin version. */
@JmixEntity
@Entity(name = "plugin_StoreVersion")
@Table(name = "PLUGIN_STORE_VERSION", indexes = @Index(name = "IDX_PLUGIN_STORE_VERSION_PLUGIN", columnList = "PLUGIN_ID, RELEASED_AT"),
        uniqueConstraints = @UniqueConstraint(name = "UK_PLUGIN_STORE_VERSION", columnNames = {"PLUGIN_ID", "VERSION"}))
public class PluginStoreVersion {
    @Id
    @JmixGeneratedValue
    @Column(name = "ID", nullable = false)
    private UUID id;

    @Column(name = "PLUGIN_ID", nullable = false)
    private UUID pluginId;

    @Column(name = "VERSION", nullable = false, length = 80)
    private String version;

    @Column(name = "ARTIFACT_PATH", nullable = false, length = 500)
    private String artifactPath;

    @Lob
    @Column(name = "RELEASE_NOTES")
    private String releaseNotes;

    @Column(name = "SUPPORTED_JMIX_VERSIONS", length = 500)
    private String supportedJmixVersions;

    @Column(name = "RELEASED_AT", nullable = false)
    private OffsetDateTime releasedAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getPluginId() { return pluginId; }
    public void setPluginId(UUID pluginId) { this.pluginId = pluginId; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public String getArtifactPath() { return artifactPath; }
    public void setArtifactPath(String artifactPath) { this.artifactPath = artifactPath; }
    public String getReleaseNotes() { return releaseNotes; }
    public void setReleaseNotes(String releaseNotes) { this.releaseNotes = releaseNotes; }
    public String getSupportedJmixVersions() { return supportedJmixVersions; }
    public void setSupportedJmixVersions(String supportedJmixVersions) { this.supportedJmixVersions = supportedJmixVersions; }
    public OffsetDateTime getReleasedAt() { return releasedAt; }
    public void setReleasedAt(OffsetDateTime releasedAt) { this.releasedAt = releasedAt; }
}