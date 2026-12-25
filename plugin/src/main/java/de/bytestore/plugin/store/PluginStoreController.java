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

@RestController
@RequestMapping("/api/store")
@ConditionalOnProperty(prefix = "jmix.store", name = "enabled", havingValue = "true", matchIfMissing = true)
public class PluginStoreController {
    private final PluginStoreService storeService;
    private final PluginStoreProperties properties;

    public PluginStoreController(PluginStoreService storeService, PluginStoreProperties properties) {
        this.storeService = storeService;
        this.properties = properties;
    }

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

    @GetMapping("/plugins/{slug}")
    public PluginStorePluginDto getPlugin(@PathVariable String slug) {
        return PluginStorePluginDto.from(storeService.getPublishedPlugin(slug));
    }

    @GetMapping("/plugins/{slug}/screenshots")
    public List<PluginStoreImageDto> getScreenshots(@PathVariable String slug) {
        return storeService.getScreenshots(slug);
    }

    @GetMapping("/plugins/{slug}/versions")
    public List<PluginStoreVersionDto> getVersions(@PathVariable String slug) {
        return storeService.getVersions(slug);
    }

    @GetMapping("/plugins/{slug}/logo")
    public ResponseEntity<Resource> getLogo(@PathVariable String slug) {
        return imageResponse(storeService.getLogoPath(slug));
    }

    @GetMapping("/plugins/{slug}/screenshots/{imageId}")
    public ResponseEntity<Resource> getScreenshot(@PathVariable String slug, @PathVariable UUID imageId) {
        return imageResponse(storeService.getScreenshotPath(slug, imageId));
    }

    @GetMapping("/plugins/{slug}/download")
    public ResponseEntity<Resource> download(@PathVariable String slug) {
        Path path = storeService.getDownloadPath(slug);
        return artifactResponse(path, slug + ".jar");
    }

    @GetMapping("/plugins/{slug}/versions/{version}/download")
    public ResponseEntity<Resource> downloadVersion(@PathVariable String slug, @PathVariable String version) {
        Path path = storeService.getVersionDownloadPath(slug, version);
        return artifactResponse(path, slug + "-" + version + ".jar");
    }

    @PostMapping("/plugins")
    public ResponseEntity<PluginStorePluginDto> createPlugin(@RequestBody PluginStorePlugin draft) {
        PluginStorePlugin created = storeService.createPlugin(draft);
        return ResponseEntity.status(201).body(PluginStorePluginDto.from(created));
    }

    @PutMapping("/plugins/{id}")
    public PluginStorePluginDto updatePlugin(@PathVariable UUID id, @RequestBody PluginStorePlugin draft) {
        return PluginStorePluginDto.from(storeService.updatePlugin(id, draft));
    }

    @PatchMapping("/plugins/{id}/publication")
    public PluginStorePluginDto setPublished(@PathVariable UUID id, @RequestParam boolean published) {
        return PluginStorePluginDto.from(storeService.setPublished(id, published));
    }

    @PostMapping(value = "/plugins/{id}/artifact", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public PluginStorePluginDto uploadArtifact(@PathVariable UUID id, @RequestParam("file") MultipartFile file) {
        try {
            return PluginStorePluginDto.from(storeService.uploadArtifact(id, file.getOriginalFilename(), readUpload(file)));
        } catch (IOException e) {
            throw new IllegalArgumentException("Unable to read uploaded artifact", e);
        }
    }

    @PostMapping(value = "/plugins/{id}/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public PluginStorePluginDto uploadLogo(@PathVariable UUID id, @RequestParam("file") MultipartFile file) {
        try {
            return PluginStorePluginDto.from(storeService.uploadLogo(id, file.getContentType(), readUpload(file)));
        } catch (IOException e) {
            throw new IllegalArgumentException("Unable to read uploaded image", e);
        }
    }

    @DeleteMapping("/plugins/{id}/logo")
    public void removeLogo(@PathVariable UUID id) {
        storeService.removeLogo(id);
    }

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

    @DeleteMapping("/plugins/{id}/screenshots/{imageId}")
    public void removeScreenshot(@PathVariable UUID id, @PathVariable UUID imageId) {
        storeService.removeScreenshot(id, imageId);
    }

    @PostMapping("/plugins/{id}/checkout")
    public PluginStorePaymentProvider.CheckoutSession checkout(@PathVariable UUID id) {
        return storeService.createCheckout(id);
    }

    @PostMapping("/purchases/complete")
    public PluginStorePurchaseResult completePurchase(
            @RequestBody PluginStorePaymentProvider.PaymentConfirmation confirmation) {
        return storeService.completePurchase(confirmation);
    }

    private static ResponseEntity<Resource> imageResponse(Path path) {
        MediaType mediaType = path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png")
                ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
        return ResponseEntity.ok().contentType(mediaType).cacheControl(CacheControl.noCache())
                .body(new FileSystemResource(path));
    }

    private byte[] readUpload(MultipartFile file) throws IOException {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("Uploaded file is empty");
        }
        if (file.getSize() > properties.getUploads().getMaxFileSize().toBytes()) {
            throw new IllegalArgumentException("Uploaded file exceeds the configured size limit");
        }
        return file.getBytes();
    }

    private static ResponseEntity<Resource> artifactResponse(Path path, String filename) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("application/java-archive"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                .body(new FileSystemResource(path));
    }
}