package de.bytestore.plugin.entity;

import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.metamodel.annotation.JmixEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Persisted license granting a user access to a purchased plugin. */
@JmixEntity
@Entity(name = "plugin_StoreLicense")
@Table(name = "PLUGIN_STORE_LICENSE", indexes = @Index(name = "IDX_PLUGIN_STORE_LICENSE_USER_PLUGIN", columnList = "USER_ID, PLUGIN_ID, ACTIVE"),
        uniqueConstraints = @UniqueConstraint(name = "UK_PLUGIN_STORE_LICENSE_KEY", columnNames = "LICENSE_KEY"))
public class PluginStoreLicense {
    @Id
    @JmixGeneratedValue
    @Column(name = "ID", nullable = false)
    private UUID id;

    @Column(name = "PLUGIN_ID", nullable = false)
    private UUID pluginId;

    @Column(name = "PURCHASE_ID", nullable = false)
    private UUID purchaseId;

    @Column(name = "USER_ID", nullable = false, length = 255)
    private String userId;

    @Column(name = "LICENSE_KEY", nullable = false, length = 64)
    private String licenseKey;

    @Column(name = "ACTIVE", nullable = false)
    private Boolean active = true;

    @Column(name = "CREATED_AT", nullable = false)
    private OffsetDateTime createdAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getPluginId() { return pluginId; }
    public void setPluginId(UUID pluginId) { this.pluginId = pluginId; }
    public UUID getPurchaseId() { return purchaseId; }
    public void setPurchaseId(UUID purchaseId) { this.purchaseId = purchaseId; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getLicenseKey() { return licenseKey; }
    public void setLicenseKey(String licenseKey) { this.licenseKey = licenseKey; }
    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
}