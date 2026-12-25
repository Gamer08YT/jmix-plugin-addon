package de.bytestore.plugin.store.ui;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.spring.annotation.SpringComponent;
import de.bytestore.plugin.entity.PluginStorePlugin;
import de.bytestore.plugin.store.PluginStorePaymentProvider;
import de.bytestore.plugin.store.PluginStoreService;
import de.bytestore.plugin.store.PluginStoreVersionDto;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Scope;

import java.io.IOException;

/** Renders published plugin details, release history, screenshots, and purchase or download actions. */
@SpringComponent
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
@ConditionalOnProperty(prefix = "jmix.store", name = "enabled", havingValue = "true", matchIfMissing = true)
public class PluginStoreDetailView extends VerticalLayout implements BeforeEnterObserver {
    private final PluginStoreService storeService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /** Creates the detail view with the store facade used to load plugin information. */
    public PluginStoreDetailView(PluginStoreService storeService) {
        this.storeService = storeService;
        setWidthFull();
        setMaxWidth("72rem");
        setMargin(true);
        setSpacing(true);
    }

    /** Loads the requested plugin from the route or returns to the catalog when it is unavailable. */
    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        String slug = event.getRouteParameters().get("slug").orElse(null);
        if (slug == null) {
            event.rerouteTo("plugin-store");
            return;
        }
        try {
            renderPlugin(storeService.getPublishedPlugin(slug));
        } catch (IllegalArgumentException e) {
            event.rerouteTo("plugin-store");
        }
    }

    /** Renders the plugin metadata and the actions available for its price type. */
    private void renderPlugin(PluginStorePlugin plugin) {
        removeAll();
        add(new Button("← Back to store", event -> UI.getCurrent().navigate("plugin-store")));
        if (plugin.getLogoPath() != null) {
            Image logo = new Image("/api/store/plugins/" + plugin.getSlug() + "/logo", plugin.getName());
            logo.setWidth("5rem");
            logo.setHeight("5rem");
            logo.getStyle().set("object-fit", "contain");
            add(logo);
        }
        add(new H2(plugin.getName()), new Span("By " + plugin.getPublisherName()),
                new Span("Version " + plugin.getVersion()),
                new Span(plugin.isPaid() ? plugin.getPrice().toPlainString() + " " + plugin.getCurrency() : "Free"));
        add(new Span("Published " + (plugin.getPublishedAt() == null
                ? plugin.getCreatedAt().toLocalDate() : plugin.getPublishedAt().toLocalDate())),
                new Span("Updated " + plugin.getUpdatedAt().toLocalDate()));
        if (plugin.getSummary() != null) {
            add(new Paragraph(plugin.getSummary()));
        }
        if (plugin.getDescription() != null && !plugin.getDescription().isBlank()) {
            add(new Paragraph(plugin.getDescription()));
        }
        if (plugin.getCategories() != null) {
            add(new Span("Categories: " + plugin.getCategories().replace('|', ' ').trim()));
        }
        if (plugin.getTags() != null) {
            add(new Span("Tags: " + plugin.getTags().replace('|', ' ').trim()));
        }
        if (plugin.getSupportedJmixVersions() != null) {
            add(new Span("Supported Jmix versions: " + plugin.getSupportedJmixVersions()));
        }
        addExternalLinks(plugin.getExternalLinks());
        if (plugin.isPaid()) {
            add(new Button("Purchase", event -> startCheckout(plugin)));
        } else {
            Anchor download = new Anchor("/api/store/plugins/" + plugin.getSlug() + "/download", "Download free plugin");
            download.getElement().setAttribute("download", true);
            add(download);
        }
        addScreenshots(plugin.getSlug());
        addVersions(plugin.getSlug());
    }

    /** Adds the published screenshots for a plugin when any are available. */
    private void addScreenshots(String slug) {
        var screenshots = storeService.getScreenshots(slug);
        if (screenshots.isEmpty()) {
            return;
        }
        add(new H3("Screenshots"));
        for (var screenshot : screenshots) {
            Image image = new Image("/api/store/plugins/" + slug + "/screenshots/" + screenshot.id(),
                    screenshot.altText() == null ? "Plugin screenshot" : screenshot.altText());
            image.setMaxWidth("100%");
            image.setMaxHeight("28rem");
            image.getStyle().set("object-fit", "contain");
            add(image);
        }
    }

    /** Adds release notes and download links for the plugin's version history. */
    private void addVersions(String slug) {
        var versions = storeService.getVersions(slug);
        if (versions.isEmpty()) {
            return;
        }
        add(new H3("Version history"));
        for (PluginStoreVersionDto version : versions) {
            VerticalLayout item = new VerticalLayout();
            item.setPadding(false);
            item.setSpacing(false);
            item.add(new Span(version.version() + " · " + version.releasedAt()));
            if (version.releaseNotes() != null && !version.releaseNotes().isBlank()) {
                item.add(new Paragraph(version.releaseNotes()));
            }
            item.add(new Anchor("/api/store/plugins/" + slug + "/versions/" + version.version() + "/download",
                    "Download " + version.version()));
            add(item);
        }
    }

    /** Renders validated external links and reports malformed stored JSON to the user. */
    private void addExternalLinks(String rawLinks) {
        if (rawLinks == null || rawLinks.isBlank()) {
            return;
        }
        try {
            JsonNode links = objectMapper.readTree(rawLinks);
            for (JsonNode link : links) {
                String url = link.path("url").asText();
                String title = link.path("title").asText(url);
                if (!url.isBlank()) {
                    Anchor anchor = new Anchor(url, title);
                    anchor.setTarget("_blank");
                    anchor.getElement().setAttribute("rel", "noopener noreferrer");
                    add(anchor);
                }
            }
        } catch (IOException e) {
            Notification.show("Plugin links could not be displayed");
        }
    }

    /** Starts checkout for the selected plugin and opens the payment provider's checkout URI. */
    private void startCheckout(PluginStorePlugin plugin) {
        try {
            PluginStorePaymentProvider.CheckoutSession checkout = storeService.createCheckout(plugin.getId());
            UI.getCurrent().getPage().open(checkout.checkoutUri().toString(), "_blank");
        } catch (RuntimeException e) {
            Notification.show(e.getMessage());
        }
    }
}