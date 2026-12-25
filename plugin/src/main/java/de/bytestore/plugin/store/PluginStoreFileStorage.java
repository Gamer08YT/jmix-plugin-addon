package de.bytestore.plugin.store;

import de.bytestore.plugin.store.configuration.PluginStoreProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Iterator;
import java.util.UUID;
import java.util.zip.ZipInputStream;

@Service
@ConditionalOnProperty(prefix = "jmix.store", name = "enabled", havingValue = "true", matchIfMissing = true)
public class PluginStoreFileStorage {
    private final PluginStoreProperties properties;

    public PluginStoreFileStorage(PluginStoreProperties properties) {
        this.properties = properties;
    }

    public String saveArtifact(UUID pluginId, String originalFilename, byte[] content) {
        ensureUploadsEnabled();
        if (originalFilename == null || !originalFilename.toLowerCase(java.util.Locale.ROOT).endsWith(".jar")) {
            throw new IllegalArgumentException("Plugin artifacts must be JAR files");
        }
        validateSize(content);
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(content))) {
            boolean hasEntries = false;
            long expandedSize = 0;
            byte[] buffer = new byte[8192];
            while (zip.getNextEntry() != null) {
                hasEntries = true;
                int bytesRead;
                while ((bytesRead = zip.read(buffer)) != -1) {
                    expandedSize += bytesRead;
                    if (expandedSize > properties.getUploads().getMaxExpandedArchiveSize().toBytes()) {
                        throw new IllegalArgumentException("Expanded JAR exceeds the configured size limit");
                    }
                }
                zip.closeEntry();
            }
            if (!hasEntries) {
                throw new IllegalArgumentException("The uploaded JAR is not a valid archive");
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("The uploaded JAR is not a valid archive", e);
        }
        return save(pluginId, UUID.randomUUID() + ".jar", content);
    }

    public String saveImage(UUID pluginId, String contentType, byte[] content) {
        ensureUploadsEnabled();
        validateSize(content);
        String extension;
        if ("image/png".equalsIgnoreCase(contentType) && isPng(content)) {
            extension = ".png";
        } else if ("image/jpeg".equalsIgnoreCase(contentType) && isJpeg(content)) {
            extension = ".jpg";
        } else {
            throw new IllegalArgumentException("Only valid PNG and JPEG images are supported");
        }
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(content))) {
            if (input == null) {
                throw new IllegalArgumentException("The uploaded image could not be decoded");
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new IllegalArgumentException("The uploaded image could not be decoded");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width < 1 || height < 1 || width > 10_000 || height > 10_000
                        || (long) width * height > 25_000_000L || reader.read(0) == null) {
                    throw new IllegalArgumentException("Image dimensions are invalid or exceed the allowed limit");
                }
            } finally {
                reader.dispose();
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("The uploaded image could not be decoded", e);
        }
        return save(pluginId, UUID.randomUUID() + extension, content);
    }

    public Path resolve(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            throw new IllegalArgumentException("Stored file path is missing");
        }
        try {
            Path root = properties.getUploads().getDirectory().toAbsolutePath().normalize();
            Path candidate = root.resolve(relativePath).normalize();
            if (!candidate.startsWith(root) || Path.of(relativePath).isAbsolute()) {
                throw new SecurityException("Stored file path is invalid");
            }
            Path realRoot = root.toRealPath();
            Path realFile = candidate.toRealPath();
            if (!realFile.startsWith(realRoot) || !Files.isRegularFile(realFile)) {
                throw new SecurityException("Stored file is outside the configured upload directory");
            }
            return realFile;
        } catch (IOException e) {
            throw new IllegalStateException("Stored file is unavailable", e);
        }
    }

    public void delete(String relativePath) {
        try {
            Files.delete(resolve(relativePath));
        } catch (IOException e) {
            throw new IllegalStateException("Unable to remove stored file", e);
        }
    }

    private String save(UUID pluginId, String filename, byte[] content) {
        if (content == null || content.length == 0) {
            throw new IllegalArgumentException("Uploaded file is empty");
        }
        try {
            Path root = properties.getUploads().getDirectory().toAbsolutePath().normalize();
            Files.createDirectories(root);
            Path realRoot = root.toRealPath();
            Path pluginDirectory = realRoot.resolve(pluginId.toString()).normalize();
            if (!pluginDirectory.startsWith(realRoot)) {
                throw new SecurityException("Invalid plugin storage directory");
            }
            Files.createDirectories(pluginDirectory);
            pluginDirectory = pluginDirectory.toRealPath();
            if (!pluginDirectory.startsWith(realRoot)) {
                throw new SecurityException("Plugin storage directory resolves outside the upload directory");
            }
            Path destination = pluginDirectory.resolve(filename).normalize();
            if (!destination.startsWith(pluginDirectory)) {
                throw new SecurityException("Invalid upload path");
            }
            Files.write(destination, content, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            return realRoot.relativize(destination).toString();
        } catch (IOException e) {
            throw new IllegalStateException("Unable to store uploaded file", e);
        }
    }

    private void validateSize(byte[] content) {
        if (content == null || content.length == 0) {
            throw new IllegalArgumentException("Uploaded file is empty");
        }
        if (content.length > properties.getUploads().getMaxFileSize().toBytes()) {
            throw new IllegalArgumentException("Uploaded file exceeds the configured size limit");
        }
    }

    private void ensureUploadsEnabled() {
        if (!properties.getUploads().isEnabled()) {
            throw new IllegalStateException("Plugin Store uploads are disabled");
        }
    }

    private static boolean isPng(byte[] bytes) {
        byte[] signature = {(byte) 0x89, 'P', 'N', 'G', 0x0d, 0x0a, 0x1a, 0x0a};
        if (bytes.length < signature.length) {
            return false;
        }
        for (int i = 0; i < signature.length; i++) {
            if (bytes[i] != signature[i]) {
                return false;
            }
        }
        return true;
    }

    private static boolean isJpeg(byte[] bytes) {
        return bytes.length >= 3 && (bytes[0] & 0xff) == 0xff && (bytes[1] & 0xff) == 0xd8
                && (bytes[2] & 0xff) == 0xff;
    }
}