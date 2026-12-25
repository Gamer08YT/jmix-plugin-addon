package de.bytestore.plugin.entity;

import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.metamodel.annotation.JmixEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Persisted screenshot metadata associated with a plugin listing. */
@JmixEntity
@Entity(name = "plugin_StoreImage")
@Table(name = "PLUGIN_STORE_IMAGE", indexes = @Index(name = "IDX_PLUGIN_STORE_IMAGE_PLUGIN", columnList = "PLUGIN_ID, DISPLAY_ORDER"))
public class PluginStoreImage {
    @Id
    @JmixGeneratedValue
    @Column(name = "ID", nullable = false)
    private UUID id;

    @Column(name = "PLUGIN_ID", nullable = false)
    private UUID pluginId;

    @Column(name = "STORAGE_PATH", nullable = false, length = 500)
    private String storagePath;

    @Column(name = "ALT_TEXT", length = 300)
    private String altText;

    @Column(name = "DISPLAY_ORDER", nullable = false)
    private Integer displayOrder = 0;

    @Column(name = "UPLOADED_AT", nullable = false)
    private OffsetDateTime uploadedAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getPluginId() { return pluginId; }
    public void setPluginId(UUID pluginId) { this.pluginId = pluginId; }
    public String getStoragePath() { return storagePath; }
    public void setStoragePath(String storagePath) { this.storagePath = storagePath; }
    public String getAltText() { return altText; }
    public void setAltText(String altText) { this.altText = altText; }
    public Integer getDisplayOrder() { return displayOrder; }
    public void setDisplayOrder(Integer displayOrder) { this.displayOrder = displayOrder; }
    public OffsetDateTime getUploadedAt() { return uploadedAt; }
    public void setUploadedAt(OffsetDateTime uploadedAt) { this.uploadedAt = uploadedAt; }
}