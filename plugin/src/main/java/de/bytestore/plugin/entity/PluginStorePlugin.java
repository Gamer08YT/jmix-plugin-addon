package de.bytestore.plugin.entity;

import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.metamodel.annotation.InstanceName;
import io.jmix.core.metamodel.annotation.JmixEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Persisted catalog listing containing publisher metadata, pricing, publication state, and artifact paths. */
@JmixEntity
@Entity(name = "plugin_StorePlugin")
@Table(name = "PLUGIN_STORE_PLUGIN", indexes = {
        @Index(name = "IDX_PLUGIN_STORE_PUBLISHED", columnList = "PUBLISHED, ACTIVE"),
        @Index(name = "IDX_PLUGIN_STORE_PUBLISHER", columnList = "PUBLISHER_ID"),
        @Index(name = "IDX_PLUGIN_STORE_PUBLISHED_AT", columnList = "PUBLISHED, ACTIVE, PUBLISHED_AT"),
        @Index(name = "IDX_PLUGIN_STORE_PRICE", columnList = "PUBLISHED, ACTIVE, PRICE"),
        @Index(name = "IDX_PLUGIN_STORE_DOWNLOADS", columnList = "PUBLISHED, ACTIVE, DOWNLOAD_COUNT")
}, uniqueConstraints = @jakarta.persistence.UniqueConstraint(name = "UK_PLUGIN_STORE_SLUG", columnNames = "SLUG"))
public class PluginStorePlugin {
    @Id
    @JmixGeneratedValue
    @Column(name = "ID", nullable = false)
    private UUID id;

    @InstanceName
    @Column(name = "SLUG", nullable = false, length = 120)
    private String slug;

    @Column(name = "NAME", nullable = false, length = 200)
    private String name;

    @Column(name = "SUMMARY", nullable = false, length = 500)
    private String summary;

    @Lob
    @Column(name = "DESCRIPTION")
    private String description;

    @Lob
    @Column(name = "RELEASE_NOTES")
    private String releaseNotes;

    @Column(name = "PUBLISHER_ID", nullable = false, length = 255)
    private String publisherId;

    @Column(name = "PUBLISHER_NAME", nullable = false, length = 200)
    private String publisherName;

    @Column(name = "VERSION", nullable = false, length = 80)
    private String version;

    @Column(name = "PRICE", nullable = false, precision = 19, scale = 4)
    private BigDecimal price = BigDecimal.ZERO;

    @Column(name = "CURRENCY", nullable = false, length = 3)
    private String currency = "EUR";

    @Column(name = "CATEGORIES", length = 2000)
    private String categories;

    @Column(name = "TAGS", length = 2000)
    private String tags;

    @Column(name = "SUPPORTED_JMIX_VERSIONS", length = 500)
    private String supportedJmixVersions;

    @Lob
    @Column(name = "EXTERNAL_LINKS")
    private String externalLinks;

    @Column(name = "LOGO_PATH", length = 500)
    private String logoPath;

    @Column(name = "ARTIFACT_PATH", length = 500)
    private String artifactPath;

    @Column(name = "PUBLISHED", nullable = false)
    private Boolean published = false;

    @Column(name = "ACTIVE", nullable = false)
    private Boolean active = true;

    @Column(name = "DOWNLOAD_COUNT", nullable = false)
    private Long downloadCount = 0L;

    @Column(name = "CREATED_AT", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "UPDATED_AT", nullable = false)
    private OffsetDateTime updatedAt;

    @Column(name = "PUBLISHED_AT")
    private OffsetDateTime publishedAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getSlug() { return slug; }
    public void setSlug(String slug) { this.slug = slug; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getReleaseNotes() { return releaseNotes; }
    public void setReleaseNotes(String releaseNotes) { this.releaseNotes = releaseNotes; }
    public String getPublisherId() { return publisherId; }
    public void setPublisherId(String publisherId) { this.publisherId = publisherId; }
    public String getPublisherName() { return publisherName; }
    public void setPublisherName(String publisherName) { this.publisherName = publisherName; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public String getCategories() { return categories; }
    public void setCategories(String categories) { this.categories = categories; }
    public String getTags() { return tags; }
    public void setTags(String tags) { this.tags = tags; }
    public String getSupportedJmixVersions() { return supportedJmixVersions; }
    public void setSupportedJmixVersions(String supportedJmixVersions) { this.supportedJmixVersions = supportedJmixVersions; }
    public String getExternalLinks() { return externalLinks; }
    public void setExternalLinks(String externalLinks) { this.externalLinks = externalLinks; }
    public String getLogoPath() { return logoPath; }
    public void setLogoPath(String logoPath) { this.logoPath = logoPath; }
    public String getArtifactPath() { return artifactPath; }
    public void setArtifactPath(String artifactPath) { this.artifactPath = artifactPath; }
    public Boolean getPublished() { return published; }
    public void setPublished(Boolean published) { this.published = published; }
    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
    public Long getDownloadCount() { return downloadCount; }
    public void setDownloadCount(Long downloadCount) { this.downloadCount = downloadCount; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
    public OffsetDateTime getPublishedAt() { return publishedAt; }
    public void setPublishedAt(OffsetDateTime publishedAt) { this.publishedAt = publishedAt; }

    /** Returns whether the listing has a positive price. */
    public boolean isPaid() {
        return price != null && price.signum() > 0;
    }
}