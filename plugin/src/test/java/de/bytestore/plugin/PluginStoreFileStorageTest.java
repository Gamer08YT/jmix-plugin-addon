package de.bytestore.plugin;

import de.bytestore.plugin.store.PluginStoreFileStorage;
import de.bytestore.plugin.store.configuration.PluginStoreProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PluginStoreFileStorageTest {
    @TempDir
    Path tempDir;

    private PluginStoreFileStorage storage;

    @BeforeEach
    void setUp() {
        PluginStoreProperties properties = new PluginStoreProperties();
        properties.getUploads().setDirectory(tempDir);
        storage = new PluginStoreFileStorage(properties);
    }

    @Test
    void storesValidImagesAndRejectsTraversalPaths() throws Exception {
        String relativePath = storage.saveImage(UUID.randomUUID(), "image/png", createPng());

        assertTrue(Files.isRegularFile(storage.resolve(relativePath)));
        assertThrows(SecurityException.class, () -> storage.resolve("../outside.png"));
    }

    @Test
    void artifactsAreStoredUnderGeneratedNamesAndInvalidArchivesAreRejected() throws Exception {
        String relativePath = storage.saveArtifact(UUID.randomUUID(), "../../plugin.jar", createJar());

        assertTrue(relativePath.endsWith(".jar"));
        assertTrue(Files.isRegularFile(storage.resolve(relativePath)));
        assertThrows(IllegalArgumentException.class,
                () -> storage.saveArtifact(UUID.randomUUID(), "bad.jar", new byte[]{1, 2, 3}));
        assertThrows(IllegalArgumentException.class,
                () -> storage.saveImage(UUID.randomUUID(), "image/svg+xml", new byte[]{'<', 's', 'v', 'g', '>'}));
    }

    private static byte[] createPng() throws Exception {
        BufferedImage image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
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