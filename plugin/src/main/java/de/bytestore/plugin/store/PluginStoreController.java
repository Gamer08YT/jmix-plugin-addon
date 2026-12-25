package de.bytestore.plugin.store;

import de.bytestore.plugin.entity.PluginStorePlugin;
import de.bytestore.plugin.store.configuration.PluginStoreProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** REST API for browsing the plugin catalog and managing publisher, purchase, and download operations. */
@RestController
@RequestMapping("/api/store")
@ConditionalOnProperty(prefix = "jmix.store", name = "enabled", havingValue = "true", matchIfMissing = true)
public class PluginStoreController {
    private final PluginStoreService storeService;
    private final PluginStoreProperties properties;

    /** Creates the controller with the store facade and upload limits. */
    public PluginStoreController(PluginStoreService storeService, PluginStoreProperties properties) {
        this.storeService = storeService;
        this.properties = properties;
    }

    /** Searches published plugins using the supplied filters and zero-based page index. */
    @GetMapping("/plugins")
    public PluginStoreSearchResponse search(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) PluginStoreSearch.PriceType priceType,
            @RequestParam(required = false) BigDecimal minimumPrice,
            @RequestParam(required = false) BigDecimal maximumPrice,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) PluginStoreSearch.Sort sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(required = false) Integer pageSize) {
        PluginStorePage result = storeService.search(new PluginStoreSearch(query, priceType, minimumPrice,
                maximumPrice, category, sort, page, pageSize));
        return new PluginStoreSearchResponse(result.plugins().stream().map(PluginStorePluginDto::from).toList(),
                result.page(), result.pageSize(), result.hasNext());
    }

    /** Returns the public details for a published plugin identified by its slug. */
    @GetMapping("/plugins/{slug}")
    public PluginStorePluginDto getPlugin(@PathVariable String slug) {
        return PluginStorePluginDto.from(storeService.getPublishedPlugin(slug));
    }

    /** Lists the screenshots belonging to a published plugin. */
    @GetMapping("/plugins/{slug}/screenshots")
    public List<PluginStoreImageDto> getScreenshots(@PathVariable String slug) {
        return storeService.getScreenshots(slug);
    }

    /** Lists the release history for a published plugin, newest release first. */
    @GetMapping("/plugins/{slug}/versions")
    public List<PluginStoreVersionDto> getVersions(@PathVariable String slug) {
        return storeService.getVersions(slug);
    }

    /** Streams the logo of a published plugin without allowing it to be cached. */
    @GetMapping("/plugins/{slug}/logo")
    public ResponseEntity<Resource> getLogo(@PathVariable String slug) {
        return imageResponse(storeService.getLogoPath(slug));
    }

    /** Streams a screenshot after confirming that it belongs to the requested plugin. */
    @GetMapping("/plugins/{slug}/screenshots/{imageId}")
    public ResponseEntity<Resource> getScreenshot(@PathVariable String slug, @PathVariable UUID imageId) {
        return imageResponse(storeService.getScreenshotPath(slug, imageId));
    }

    /** Downloads the current artifact after applying the plugin's access rules. */
    @GetMapping("/plugins/{slug}/download")
    public ResponseEntity<Resource> download(@PathVariable String slug) {
        Path path = storeService.getDownloadPath(slug);
        return artifactResponse(path, slug + ".jar");
    }

    /** Downloads a specific release after applying the plugin's access rules. */
    @GetMapping("/plugins/{slug}/versions/{version}/download")
    public ResponseEntity<Resource> downloadVersion(@PathVariable String slug, @PathVariable String version) {
        Path path = storeService.getVersionDownloadPath(slug, version);
        return artifactResponse(path, slug + "-" + version + ".jar");
    }

    /** Creates an unpublished plugin draft for the authenticated publisher. */
    @PostMapping("/plugins")
    public ResponseEntity<PluginStorePluginDto> createPlugin(@RequestBody PluginStorePlugin draft) {
        PluginStorePlugin created = storeService.createPlugin(draft);
        return ResponseEntity.status(201).body(PluginStorePluginDto.from(created));
    }

    /** Replaces the editable metadata of a plugin managed by the current publisher. */
    @PutMapping("/plugins/{id}")
    public PluginStorePluginDto updatePlugin(@PathVariable UUID id, @RequestBody PluginStorePlugin draft) {
        return PluginStorePluginDto.from(storeService.updatePlugin(id, draft));
    }

    /** Publishes or unpublishes a plugin managed by the current publisher. */
    @PatchMapping("/plugins/{id}/publication")
    public PluginStorePluginDto setPublished(@PathVariable UUID id, @RequestParam boolean published) {
        return PluginStorePluginDto.from(storeService.setPublished(id, published));
    }

    /** Uploads a JAR artifact and records it as a new release. */
    @PostMapping(value = "/plugins/{id}/artifact", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public PluginStorePluginDto uploadArtifact(@PathVariable UUID id, @RequestParam("file") MultipartFile file) {
        try {
            return PluginStorePluginDto.from(storeService.uploadArtifact(id, file.getOriginalFilename(), readUpload(file)));
        } catch (IOException e) {
            throw new IllegalArgumentException("Unable to read uploaded artifact", e);
        }
    }

    /** Uploads or replaces a plugin's catalog logo. */
    @PostMapping(value = "/plugins/{id}/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public PluginStorePluginDto uploadLogo(@PathVariable UUID id, @RequestParam("file") MultipartFile file) {
        try {
            return PluginStorePluginDto.from(storeService.uploadLogo(id, file.getContentType(), readUpload(file)));
        } catch (IOException e) {
            throw new IllegalArgumentException("Unable to read uploaded image", e);
        }
    }

    /** Removes the logo from a plugin managed by the current publisher. */
    @DeleteMapping("/plugins/{id}/logo")
    public void removeLogo(@PathVariable UUID id) {
        storeService.removeLogo(id);
    }

    /** Adds a screenshot to a plugin, retaining optional alternative text for accessibility. */
    @PostMapping(value = "/plugins/{id}/screenshots", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public PluginStoreImageDto uploadScreenshot(@PathVariable UUID id, @RequestParam("file") MultipartFile file,
                                                @RequestParam(required = false) String altText) {
        try {
            var image = storeService.uploadScreenshot(id, file.getContentType(), altText, readUpload(file));
            return new PluginStoreImageDto(image.getId(), image.getAltText(), image.getDisplayOrder());
        } catch (IOException e) {
            throw new IllegalArgumentException("Unable to read uploaded image", e);
        }
    }

    /** Removes a screenshot after verifying that it belongs to the managed plugin. */
    @DeleteMapping("/plugins/{id}/screenshots/{imageId}")
    public void removeScreenshot(@PathVariable UUID id, @PathVariable UUID imageId) {
        storeService.removeScreenshot(id, imageId);
    }

    /** Starts a checkout session for a paid plugin through the configured payment provider. */
    @PostMapping("/plugins/{id}/checkout")
    public PluginStorePaymentProvider.CheckoutSession checkout(@PathVariable UUID id) {
        return storeService.createCheckout(id);
    }

    /** Verifies a payment confirmation and creates the corresponding purchase and license. */
    @PostMapping("/purchases/complete")
    public PluginStorePurchaseResult completePurchase(
            @RequestBody PluginStorePaymentProvider.PaymentConfirmation confirmation) {
        return storeService.completePurchase(confirmation);
    }

    /** Builds a non-cacheable image response using the stored file's supported image extension. */
    private static ResponseEntity<Resource> imageResponse(Path path) {
        MediaType mediaType = path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png")
                ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
        return ResponseEntity.ok().contentType(mediaType).cacheControl(CacheControl.noCache())
                .body(new FileSystemResource(path));
    }

    /** Reads a non-empty upload after enforcing the configured request-size limit. */
    private byte[] readUpload(MultipartFile file) throws IOException {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("Uploaded file is empty");
        }
        if (file.getSize() > properties.getUploads().getMaxFileSize().toBytes()) {
            throw new IllegalArgumentException("Uploaded file exceeds the configured size limit");
        }
        return file.getBytes();
    }

    /** Builds a JAR attachment response with the requested download filename. */
    private static ResponseEntity<Resource> artifactResponse(Path path, String filename) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("application/java-archive"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                .body(new FileSystemResource(path));
    }
}