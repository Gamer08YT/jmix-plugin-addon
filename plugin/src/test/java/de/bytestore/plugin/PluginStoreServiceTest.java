package de.bytestore.plugin;

import de.bytestore.plugin.entity.PluginStorePlugin;
import de.bytestore.plugin.entity.PluginStoreVersion;
import de.bytestore.plugin.store.PluginStorePage;
import de.bytestore.plugin.store.PluginStoreFileStorage;
import de.bytestore.plugin.store.PluginStoreSearch;
import de.bytestore.plugin.store.PluginStoreService;
import de.bytestore.plugin.store.configuration.PluginStoreProperties;
import io.jmix.core.UnconstrainedDataManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.io.ByteArrayOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

@SpringBootTest
class PluginStoreServiceTest {
    @Autowired
    private UnconstrainedDataManager dataManager;

    @Autowired
    private PluginStoreService storeService;

    @Autowired
    private PluginStoreFileStorage fileStorage;

    @Autowired
    private PluginStoreProperties properties;

    @Test
    void searchAppliesTextPriceCategoryAndPaginationFilters() {
        String token = UUID.randomUUID().toString();
        savePlugin("a-" + token, "Alpha " + token, BigDecimal.ZERO, "|development|", true);
        savePlugin("b-" + token, "Beta " + token, BigDecimal.ZERO, "|development|", true);
        savePlugin("c-" + token, "Paid " + token, new BigDecimal("12.50"), "|development|", true);
        savePlugin("hidden-" + token, "Hidden " + token, BigDecimal.ZERO, "|development|", false);

        PluginStorePage firstPage = storeService.search(new PluginStoreSearch(token,
                PluginStoreSearch.PriceType.FREE, BigDecimal.ZERO, BigDecimal.ZERO, "development",
                PluginStoreSearch.Sort.NAME, 0, 1));

        assertEquals(1, firstPage.plugins().size());
        assertEquals("Alpha " + token, firstPage.plugins().getFirst().getName());
        assertTrue(firstPage.hasNext());

        PluginStorePage secondPage = storeService.search(new PluginStoreSearch(token,
                PluginStoreSearch.PriceType.FREE, BigDecimal.ZERO, BigDecimal.ZERO, "development",
                PluginStoreSearch.Sort.NAME, 1, 1));

        assertEquals(1, secondPage.plugins().size());
        assertEquals("Beta " + token, secondPage.plugins().getFirst().getName());
        assertFalse(secondPage.hasNext());
    }

    @Test
    void paidFilterAndPriceRangeExcludeFreePlugins() {
        String token = UUID.randomUUID().toString();
        savePlugin("free-" + token, "Free " + token, BigDecimal.ZERO, "|tools|", true);
        savePlugin("paid-" + token, "Paid " + token, new BigDecimal("19.99"), "|tools|", true);

        PluginStorePage result = storeService.search(new PluginStoreSearch(token,
                PluginStoreSearch.PriceType.PAID, new BigDecimal("10"), new BigDecimal("20"), "tools",
                PluginStoreSearch.Sort.PRICE_DESC, 0, 20));

        assertEquals(1, result.plugins().size());
        assertEquals("Paid " + token, result.plugins().getFirst().getName());
    }

    @Test
    void searchSupportsNameNewestPopularityAndBothPriceSorts() {
        String token = UUID.randomUUID().toString();
        OffsetDateTime now = OffsetDateTime.now();
        PluginStorePlugin alpha = savePlugin("sort-alpha-" + token, "Alpha " + token,
                new BigDecimal("3"), "||", true);
        alpha.setCreatedAt(now.minusDays(2));
        alpha.setPublishedAt(now.minusDays(2));
        alpha.setDownloadCount(100L);
        dataManager.save(alpha);
        PluginStorePlugin beta = savePlugin("sort-beta-" + token, "Beta " + token,
                new BigDecimal("5"), "||", true);
        beta.setCreatedAt(now.minusDays(1));
        beta.setPublishedAt(now.minusDays(1));
        beta.setDownloadCount(50L);
        dataManager.save(beta);
        PluginStorePlugin zeta = savePlugin("sort-zeta-" + token, "Zeta " + token,
                new BigDecimal("10"), "||", true);
        zeta.setCreatedAt(now);
        zeta.setPublishedAt(now);
        zeta.setDownloadCount(5L);
        dataManager.save(zeta);

        assertEquals(java.util.List.of("Alpha " + token, "Beta " + token, "Zeta " + token),
                names(token, PluginStoreSearch.Sort.NAME));
        assertEquals(java.util.List.of("Zeta " + token, "Beta " + token, "Alpha " + token),
                names(token, PluginStoreSearch.Sort.NEWEST));
        assertEquals(java.util.List.of("Alpha " + token, "Beta " + token, "Zeta " + token),
                names(token, PluginStoreSearch.Sort.POPULAR));
        assertEquals(java.util.List.of("Alpha " + token, "Beta " + token, "Zeta " + token),
                names(token, PluginStoreSearch.Sort.PRICE_ASC));
        assertEquals(java.util.List.of("Zeta " + token, "Beta " + token, "Alpha " + token),
                names(token, PluginStoreSearch.Sort.PRICE_DESC));
    }

    @Test
    void publicBrowsingWorksWithoutAuthProviderButPublishingIsProtected() {
        String token = UUID.randomUUID().toString();
        savePlugin("public-" + token, "Public " + token, BigDecimal.ZERO, "||", true);

        assertEquals(1, storeService.search(new PluginStoreSearch(token, PluginStoreSearch.PriceType.ALL,
                null, null, null, PluginStoreSearch.Sort.NEWEST, 0, 20)).plugins().size());
        assertThrows(SecurityException.class, () -> storeService.createPlugin(new PluginStorePlugin()));
    }

    @Test
    void invalidPriceRangesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> storeService.search(new PluginStoreSearch(null,
                PluginStoreSearch.PriceType.ALL, new BigDecimal("20"), new BigDecimal("10"), null,
                PluginStoreSearch.Sort.NEWEST, 0, 20)));
    }

    @Test
    void disablingPaidPluginsHidesThemFromDetailAndSearch() {
        String token = UUID.randomUUID().toString();
        savePlugin("hidden-paid-" + token, "Paid " + token, new BigDecimal("5.00"), "||", true);
        savePlugin("visible-free-" + token, "Free " + token, BigDecimal.ZERO, "||", true);
        boolean paidPluginsEnabled = properties.getPaidPlugins().isEnabled();
        properties.getPaidPlugins().setEnabled(false);
        try {
            assertThrows(IllegalArgumentException.class,
                    () -> storeService.getPublishedPlugin("hidden-paid-" + token));
            assertEquals(1, storeService.search(new PluginStoreSearch(token, PluginStoreSearch.PriceType.ALL,
                    null, null, null, PluginStoreSearch.Sort.NAME, 0, 20)).plugins().size());
        } finally {
            properties.getPaidPlugins().setEnabled(paidPluginsEnabled);
        }
    }

    @Test
    void disablingDeveloperPortalRejectsAllPublisherMutations() {
        boolean developerPortalEnabled = properties.getDeveloperPortal().isEnabled();
        properties.getDeveloperPortal().setEnabled(false);
        try {
            UUID id = UUID.randomUUID();
            assertThrows(IllegalStateException.class, () -> storeService.createPlugin(new PluginStorePlugin()));
            assertThrows(IllegalStateException.class, () -> storeService.updatePlugin(id, new PluginStorePlugin()));
            assertThrows(IllegalStateException.class, () -> storeService.setPublished(id, true));
            assertThrows(IllegalStateException.class, () -> storeService.uploadArtifact(id, "plugin.jar", new byte[0]));
            assertThrows(IllegalStateException.class, () -> storeService.uploadLogo(id, "image/png", new byte[0]));
            assertThrows(IllegalStateException.class,
                    () -> storeService.uploadScreenshot(id, "image/png", null, new byte[0]));
            assertThrows(IllegalStateException.class, () -> storeService.removeLogo(id));
            assertThrows(IllegalStateException.class, () -> storeService.removeScreenshot(id, id));
        } finally {
            properties.getDeveloperPortal().setEnabled(developerPortalEnabled);
        }
    }

    @Test
    void freeDownloadsRemainPublicAndPaidDownloadsRequireAnEntitlement(@org.junit.jupiter.api.io.TempDir Path tempDir)
            throws Exception {
        properties.getUploads().setDirectory(tempDir);
        String freeSlug = "public-download-" + UUID.randomUUID();
        PluginStorePlugin freePlugin = savePlugin(freeSlug, "Free download", BigDecimal.ZERO, "||", true);
        freePlugin.setArtifactPath(fileStorage.saveArtifact(freePlugin.getId(), "plugin.jar", createJar()));
        dataManager.save(freePlugin);

        assertDoesNotThrow(() -> assertTrue(Files.isRegularFile(storeService.getDownloadPath(freeSlug))));

        String paidSlug = "paid-download-" + UUID.randomUUID();
        savePlugin(paidSlug, "Paid download", new BigDecimal("10.00"), "||", true);
        assertThrows(SecurityException.class, () -> storeService.getDownloadPath(paidSlug));

        PluginStoreVersion version = dataManager.create(PluginStoreVersion.class);
        version.setPluginId(freePlugin.getId());
        version.setVersion("0.9.0");
        version.setArtifactPath(fileStorage.saveArtifact(freePlugin.getId(), "old.jar", createJar()));
        version.setReleaseNotes("Previous release");
        version.setReleasedAt(OffsetDateTime.now().minusDays(1));
        dataManager.save(version);
        assertTrue(Files.isRegularFile(storeService.getVersionDownloadPath(freeSlug, "0.9.0")));
    }

    private PluginStorePlugin savePlugin(String slug, String name, BigDecimal price, String categories, boolean published) {
        PluginStorePlugin plugin = dataManager.create(PluginStorePlugin.class);
        plugin.setSlug(slug);
        plugin.setName(name);
        plugin.setSummary("Marketplace test summary");
        plugin.setDescription("Test description");
        plugin.setPublisherId("test-publisher");
        plugin.setPublisherName("Test Publisher");
        plugin.setVersion("1.0.0");
        plugin.setPrice(price);
        plugin.setCurrency("EUR");
        plugin.setCategories(categories);
        plugin.setTags("|store-test|");
        plugin.setPublished(published);
        plugin.setActive(true);
        plugin.setDownloadCount(0L);
        OffsetDateTime now = OffsetDateTime.now();
        plugin.setCreatedAt(now);
        plugin.setUpdatedAt(now);
        if (published) {
            plugin.setPublishedAt(now);
        }
        return dataManager.save(plugin);
    }

    private java.util.List<String> names(String query, PluginStoreSearch.Sort sort) {
        return storeService.search(new PluginStoreSearch(query, PluginStoreSearch.PriceType.ALL, null, null,
                        null, sort, 0, 20)).plugins().stream()
                .map(PluginStorePlugin::getName).toList();
    }

    private static byte[] createJar() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (JarOutputStream jar = new JarOutputStream(output)) {
            jar.putNextEntry(new JarEntry("META-INF/test.txt"));
            jar.write("test".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            jar.closeEntry();
        }
        return output.toByteArray();
    }
}