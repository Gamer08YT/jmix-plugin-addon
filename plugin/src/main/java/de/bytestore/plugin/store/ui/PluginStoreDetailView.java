package de.bytestore.plugin.store.ui;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.server.auth.AnonymousAllowed;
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
@CssImport("./styles/plugin-addon.css")
@AnonymousAllowed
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
        setMaxWidth("82rem");
        setMargin(false);
        setPadding(false);
        setSpacing(false);
        getStyle().set("margin", "0 auto");
        getStyle().set("padding", "clamp(1rem, 3vw, 2rem)");
        getStyle().set("gap", "1.25rem");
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
        Button back = new Button("← Back to store", event -> UI.getCurrent().navigate("plugin-store"));
        back.getStyle().set("margin-bottom", "0.25rem");
        add(back);

        Div hero = new Div();
        hero.addClassName("plugin-store-detail-hero");
        hero.getStyle().set("display", "grid");
        hero.getStyle().set("grid-template-columns", "minmax(0, 1fr) auto");
        hero.getStyle().set("gap", "1.5rem");
        hero.getStyle().set("align-items", "center");
        hero.getStyle().set("padding", "clamp(1.25rem, 3vw, 2rem)");
        hero.getStyle().set("border", "1px solid var(--lumo-contrast-10pct)");
        hero.getStyle().set("border-radius", "var(--lumo-border-radius-l)");
        hero.getStyle().set("background",
                "linear-gradient(135deg, var(--lumo-primary-color-10pct), var(--lumo-base-color))");

        HorizontalLayout identity = new HorizontalLayout();
        identity.setPadding(false);
        identity.setSpacing(true);
        identity.setAlignItems(Alignment.CENTER);
        if (plugin.getLogoPath() != null) {
            Image logo = new Image("/api/store/plugins/" + plugin.getSlug() + "/logo", plugin.getName());
            logo.setWidth("5.5rem");
            logo.setHeight("5.5rem");
            logo.getStyle().set("object-fit", "contain");
            logo.getStyle().set("padding", "0.5rem");
            logo.getStyle().set("border-radius", "1rem");
            logo.getStyle().set("background", "var(--lumo-base-color)");
            logo.getStyle().set("box-shadow", "var(--lumo-box-shadow-xs)");
            identity.add(logo);
        }
        VerticalLayout identityText = new VerticalLayout();
        identityText.setPadding(false);
        identityText.setSpacing(false);
        H2 name = new H2(plugin.getName());
        name.getStyle().set("margin", "0");
        Span publisher = new Span("By " + plugin.getPublisherName());
        publisher.getStyle().set("color", "var(--lumo-secondary-text-color)");
        Span version = new Span("Version " + plugin.getVersion());
        version.getStyle().set("margin-top", "0.35rem");
        version.getStyle().set("font-weight", "600");
        identityText.add(name, publisher, version);
        identity.add(identityText);

        VerticalLayout actionColumn = new VerticalLayout();
        actionColumn.setPadding(false);
        actionColumn.setSpacing(true);
        actionColumn.setAlignItems(Alignment.END);
        Span price = new Span(plugin.isPaid() ? plugin.getPrice().toPlainString() + " " + plugin.getCurrency() : "Free");
        price.getStyle().set("font-size", "var(--lumo-font-size-xl)");
        price.getStyle().set("font-weight", "700");
        if (plugin.getSummary() != null) {
            Paragraph summary = new Paragraph(plugin.getSummary());
            summary.getStyle().set("max-width", "24rem");
            summary.getStyle().set("margin", "0");
            actionColumn.add(summary);
        }
        actionColumn.add(price);
        if (plugin.isPaid()) {
            Button purchase = new Button("Purchase", event -> startCheckout(plugin));
            purchase.addThemeNames("primary");
            actionColumn.add(purchase);
        } else {
            Anchor download = new Anchor("/api/store/plugins/" + plugin.getSlug() + "/download", "Download");
            download.getElement().setAttribute("download", true);
            download.addClassName("button");
            download.getElement().getThemeList().add("primary");
            actionColumn.add(download);
        }
        hero.add(identity, actionColumn);
        add(hero);

        Div contentGrid = new Div();
        contentGrid.addClassName("plugin-store-detail-grid");
        contentGrid.getStyle().set("display", "grid");
        contentGrid.getStyle().set("grid-template-columns", "minmax(0, 2fr) minmax(16rem, 1fr)");
        contentGrid.getStyle().set("gap", "1.25rem");
        VerticalLayout main = new VerticalLayout();
        main.setPadding(true);
        main.setSpacing(false);
        main.getStyle().set("border", "1px solid var(--lumo-contrast-10pct)");
        main.getStyle().set("border-radius", "var(--lumo-border-radius-l)");
        main.getStyle().set("background", "var(--lumo-base-color)");
        VerticalLayout meta = new VerticalLayout();
        meta.setPadding(true);
        meta.setSpacing(true);
        meta.getStyle().set("border", "1px solid var(--lumo-contrast-10pct)");
        meta.getStyle().set("border-radius", "var(--lumo-border-radius-l)");
        meta.getStyle().set("background", "var(--lumo-base-color)");

        if (plugin.getDescription() != null && !plugin.getDescription().isBlank()) {
            main.add(new H3("About"), new Paragraph(plugin.getDescription()));
        } else if (plugin.getSummary() != null) {
            main.add(new H3("About"), new Paragraph(plugin.getSummary()));
        }
        if (plugin.getCategories() != null) {
            meta.add(detailMeta("Categories", plugin.getCategories().replace('|', ' ').trim()));
        }
        if (plugin.getTags() != null) {
            meta.add(detailMeta("Tags", plugin.getTags().replace('|', ' ').trim()));
        }
        if (plugin.getSupportedJmixVersions() != null) {
            meta.add(detailMeta("Supported Jmix versions", plugin.getSupportedJmixVersions()));
        }
        meta.add(detailMeta("Published", plugin.getPublishedAt() == null
                ? plugin.getCreatedAt().toLocalDate().toString()
                : plugin.getPublishedAt().toLocalDate().toString()));
        meta.add(detailMeta("Updated", plugin.getUpdatedAt().toLocalDate().toString()));
        contentGrid.add(main, meta);
        add(contentGrid);
        addExternalLinks(plugin.getExternalLinks());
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

    /** Creates a label and value pair for plugin metadata. */
    private static VerticalLayout detailMeta(String label, String value) {
        VerticalLayout item = new VerticalLayout();
        item.setPadding(false);
        item.setSpacing(false);
        Span labelSpan = new Span(label);
        labelSpan.getStyle().set("color", "var(--lumo-secondary-text-color)");
        labelSpan.getStyle().set("font-size", "var(--lumo-font-size-s)");
        Span valueSpan = new Span(value);
        valueSpan.getStyle().set("font-weight", "600");
        item.add(labelSpan, valueSpan);
        return item;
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