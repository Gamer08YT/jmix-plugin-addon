package de.bytestore.plugin.entity;

import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.metamodel.annotation.JmixEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Persisted record of a payment verified by the configured payment provider. */
@JmixEntity
@Entity(name = "plugin_StorePurchase")
@Table(name = "PLUGIN_STORE_PURCHASE", indexes = @Index(name = "IDX_PLUGIN_STORE_PURCHASE_USER_PLUGIN", columnList = "USER_ID, PLUGIN_ID"),
        uniqueConstraints = @UniqueConstraint(name = "UK_PLUGIN_STORE_TRANSACTION", columnNames = "TRANSACTION_ID"))
public class PluginStorePurchase {
    @Id
    @JmixGeneratedValue
    @Column(name = "ID", nullable = false)
    private UUID id;

    @Column(name = "PLUGIN_ID", nullable = false)
    private UUID pluginId;

    @Column(name = "USER_ID", nullable = false, length = 255)
    private String userId;

    @Column(name = "TRANSACTION_ID", nullable = false, length = 255)
    private String transactionId;

    @Column(name = "PRICE", nullable = false, precision = 19, scale = 4)
    private BigDecimal price;

    @Column(name = "CURRENCY", nullable = false, length = 3)
    private String currency;

    @Column(name = "PURCHASED_AT", nullable = false)
    private OffsetDateTime purchasedAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getPluginId() { return pluginId; }
    public void setPluginId(UUID pluginId) { this.pluginId = pluginId; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getTransactionId() { return transactionId; }
    public void setTransactionId(String transactionId) { this.transactionId = transactionId; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public OffsetDateTime getPurchasedAt() { return purchasedAt; }
    public void setPurchasedAt(OffsetDateTime purchasedAt) { this.purchasedAt = purchasedAt; }
}