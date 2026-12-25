package de.bytestore.plugin.store.ui;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import com.vaadin.flow.spring.annotation.SpringComponent;
import de.bytestore.plugin.entity.PluginStorePlugin;
import de.bytestore.plugin.store.PluginStorePage;
import de.bytestore.plugin.store.PluginStoreSearch;
import de.bytestore.plugin.store.PluginStoreService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Scope;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/** Renders the searchable plugin catalog with filters, sorting, badges, and pagination. */
@CssImport("./styles/plugin-addon.css")
@AnonymousAllowed
@SpringComponent
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
@ConditionalOnProperty(prefix = "jmix.store", name = "enabled", havingValue = "true", matchIfMissing = true)
public class PluginStoreView extends VerticalLayout {
    private final PluginStoreService storeService;
    private final TextField searchField = new TextField();
    private final TextField categoryField = new TextField();
    private final TextField minimumPriceField = new TextField();
    private final TextField maximumPriceField = new TextField();
    private final ComboBox<PluginStoreSearch.PriceType> priceType = new ComboBox<>();
    private final ComboBox<PluginStoreSearch.Sort> sort = new ComboBox<>();
    private final Div cards = new Div();
    private final Span pageLabel = new Span();
    private final Button previous = new Button("Previous");
    private final Button next = new Button("Next");
    private int page;
    private int pageSize = 20;

    /** Builds the catalog layout and loads the first result page. */
    public PluginStoreView(PluginStoreService storeService) {
        this.storeService = storeService;
        setSizeFull();
        setPadding(false);
        setSpacing(false);
        addClassName("plugin-store");
        getStyle().set("max-width", "86rem");
        getStyle().set("margin", "0 auto");
        getStyle().set("gap", "1.25rem");
        getStyle().set("padding", "clamp(1rem, 3vw, 2rem)");

        H2 title = new H2("Plugin Store");
        title.getStyle().set("margin", "0");
        title.getStyle().set("font-size", "clamp(1.6rem, 3vw, 2.25rem)");
        Paragraph subtitle = new Paragraph("Discover, install and manage plugins for your Jmix application.");
        subtitle.getStyle().set("margin", "0.25rem 0 0");
        subtitle.getStyle().set("color", "var(--lumo-secondary-text-color)");
        VerticalLayout heading = new VerticalLayout(title, subtitle);
        heading.setPadding(false);
        heading.setSpacing(false);
        add(heading);

        searchField.setPlaceholder("Search plugins, publishers, tags…");
        searchField.setClearButtonVisible(true);
        searchField.setWidthFull();
        categoryField.setPlaceholder("Category");
        minimumPriceField.setPlaceholder("Min price");
        maximumPriceField.setPlaceholder("Max price");
        priceType.setItems(PluginStoreSearch.PriceType.values());
        priceType.setValue(PluginStoreSearch.PriceType.ALL);
        priceType.setItemLabelGenerator(value -> switch (value) {
            case ALL -> "All plugins";
            case FREE -> "Free";
            case PAID -> "Paid";
        });
        sort.setItems(PluginStoreSearch.Sort.values());
        sort.setValue(PluginStoreSearch.Sort.NEWEST);
        sort.setItemLabelGenerator(value -> switch (value) {
            case NEWEST -> "Newest";
            case POPULAR -> "Popular";
            case PRICE_ASC -> "Price: low to high";
            case PRICE_DESC -> "Price: high to low";
            case NAME -> "Name";
        });

        Button applyFilters = new Button("Apply filters", event -> {
            page = 0;
            loadPlugins();
        });
        Button searchButton = new Button("Search", event -> {
            page = 0;
            loadPlugins();
        });
        VerticalLayout sidebar = new VerticalLayout(new H3("Filters"), categoryField, priceType,
                minimumPriceField, maximumPriceField, sort, applyFilters);
        sidebar.setPadding(true);
        sidebar.setWidth("min(18rem, 100%)");
        sidebar.getStyle().set("border", "1px solid var(--lumo-contrast-10pct)");
        sidebar.getStyle().set("border-radius", "var(--lumo-border-radius-l)");
        sidebar.getStyle().set("background", "var(--lumo-base-color)");
        sidebar.getStyle().set("box-shadow", "var(--lumo-box-shadow-xs)");
        sidebar.getStyle().set("flex", "0 0 18rem");
        sidebar.addClassName("plugin-store-sidebar");
        categoryField.setWidthFull();
        priceType.setWidthFull();
        minimumPriceField.setWidthFull();
        maximumPriceField.setWidthFull();
        sort.setWidthFull();
        applyFilters.setWidthFull();

        cards.setWidthFull();
        cards.getStyle().set("display", "grid");
        cards.getStyle().set("grid-template-columns", "repeat(auto-fill, minmax(min(100%, 16.5rem), 1fr))");
        cards.getStyle().set("gap", "clamp(0.75rem, 2vw, 1.25rem)");
        HorizontalLayout searchRow = new HorizontalLayout(searchField, searchButton);
        searchRow.setWidthFull();
        searchRow.setAlignItems(Alignment.END);
        searchRow.getStyle().set("flex-wrap", "wrap");
        searchRow.getStyle().set("background", "var(--lumo-base-color)");
        searchRow.getStyle().set("border", "1px solid var(--lumo-contrast-10pct)");
        searchRow.getStyle().set("border-radius", "var(--lumo-border-radius-l)");
        searchRow.getStyle().set("padding", "0.75rem");
        searchField.setWidthFull();
        searchButton.addThemeNames("primary");

        previous.addClickListener(event -> {
            page = Math.max(0, page - 1);
            loadPlugins();
        });
        next.addClickListener(event -> {
            page++;
            loadPlugins();
        });
        HorizontalLayout paging = new HorizontalLayout(previous, pageLabel, next);
        paging.setAlignItems(Alignment.CENTER);
        paging.setWidthFull();
        paging.getStyle().set("justify-content", "center");
        paging.getStyle().set("padding", "0.5rem");
        VerticalLayout results = new VerticalLayout(searchRow, cards, paging);
        results.setWidthFull();
        results.setPadding(false);
        results.setFlexGrow(1, cards);
        HorizontalLayout content = new HorizontalLayout(sidebar, results);
        content.setWidthFull();
        content.setAlignItems(Alignment.START);
        content.getStyle().set("flex-wrap", "wrap");
        add(content);
        loadPlugins();
    }

    /** Fetches the current page and refreshes the cards and paging controls. */
    private void loadPlugins() {
        try {
            PluginStorePage result = storeService.search(new PluginStoreSearch(searchField.getValue(),
                    priceType.getValue(), parsePrice(minimumPriceField), parsePrice(maximumPriceField),
                    categoryField.getValue(), sort.getValue(), page, pageSize));
            page = result.page();
            pageSize = result.pageSize();
            cards.removeAll();
            if (result.plugins().isEmpty()) {
                Div empty = new Div();
                empty.getStyle().set("grid-column", "1 / -1");
                empty.getStyle().set("text-align", "center");
                empty.getStyle().set("padding", "3rem 1rem");
                empty.getStyle().set("border", "1px dashed var(--lumo-contrast-20pct)");
                empty.getStyle().set("border-radius", "var(--lumo-border-radius-l)");
                empty.add(new H3("No plugins found"), new Paragraph("Try a broader search or reset the filters."));
                cards.add(empty);
            } else {
                result.plugins().stream().map(this::pluginCard).forEach(cards::add);
            }
            pageLabel.setText("Page " + (page + 1));
            previous.setEnabled(page > 0);
            next.setEnabled(result.hasNext());
        } catch (IllegalArgumentException e) {
            Notification.show(e.getMessage());
        }
    }

    /** Builds a catalog card with plugin metadata, status badges, price, and detail navigation. */
    private Component pluginCard(PluginStorePlugin plugin) {
        VerticalLayout card = new VerticalLayout();
        card.setPadding(false);
        card.setSpacing(false);
        card.getStyle().set("border", "1px solid var(--lumo-contrast-10pct)");
        card.getStyle().set("border-radius", "var(--lumo-border-radius-l)");
        card.getStyle().set("box-shadow", "0 1px 3px var(--lumo-contrast-10pct)");
        card.getStyle().set("transition", "transform 120ms ease, box-shadow 120ms ease");
        card.getStyle().set("overflow", "hidden");
        card.getStyle().set("background", "var(--lumo-base-color)");
        card.getStyle().set("min-height", "19rem");
        card.getStyle().set("padding", "1.25rem");
        card.getStyle().set("cursor", "default");
        card.getElement().addEventListener("mouseenter", ignored -> {
            card.getStyle().set("transform", "translateY(-3px)");
            card.getStyle().set("box-shadow", "var(--lumo-box-shadow-m)");
        });
        card.getElement().addEventListener("mouseleave", ignored -> {
            card.getStyle().remove("transform");
            card.getStyle().set("box-shadow", "0 1px 3px var(--lumo-contrast-10pct)");
        });
        if (plugin.getLogoPath() != null) {
            Image logo = new Image("/api/store/plugins/" + plugin.getSlug() + "/logo", plugin.getName());
            logo.setWidth("4rem");
            logo.setHeight("4rem");
            logo.getStyle().set("object-fit", "contain");
            logo.getStyle().set("padding", "0.25rem");
            logo.getStyle().set("border-radius", "0.75rem");
            logo.getStyle().set("background", "var(--lumo-contrast-5pct)");
            card.add(logo);
        }
        H3 title = new H3(plugin.getName());
        title.getStyle().set("margin", "1rem 0 0.25rem");
        card.add(title, new Span(plugin.getSummary()), new Span("By " + plugin.getPublisherName()));
        card.setFlexGrow(1, title);
        if (plugin.getPublishedAt() != null && plugin.getPublishedAt().isAfter(OffsetDateTime.now().minusDays(30))) {
            card.add(statusBadge("New", "var(--lumo-primary-color-10pct)"));
        }
        if (plugin.getDownloadCount() >= 50) {
            card.add(statusBadge("Popular", "var(--lumo-success-color-10pct)"));
        }
        Span price = new Span(plugin.isPaid() ? plugin.getPrice().toPlainString() + " " + plugin.getCurrency() : "Free");
        price.getStyle().set("font-weight", "600");
        price.getStyle().set("margin-top", "0.5rem");
        price.getStyle().set("background", plugin.isPaid()
                ? "var(--lumo-contrast-10pct)" : "var(--lumo-success-color-10pct)");
        price.getStyle().set("border-radius", "var(--lumo-border-radius-m)");
        price.getStyle().set("padding", "0.25rem 0.5rem");
        Button details = new Button("View details", event -> UI.getCurrent().navigate("plugin-store/" + plugin.getSlug()));
        card.add(price, details);
        return card;
    }

    /** Creates a compact status badge using the supplied label and background color. */
    private static Span statusBadge(String label, String background) {
        Span badge = new Span(label);
        badge.getStyle().set("background", background);
        badge.getStyle().set("border-radius", "var(--lumo-border-radius-m)");
        badge.getStyle().set("font-size", "var(--lumo-font-size-s)");
        badge.getStyle().set("padding", "0.15rem 0.4rem");
        return badge;
    }

    /** Parses an optional price filter, returning {@code null} when the field is blank. */
    private static BigDecimal parsePrice(TextField field) {
        String value = field.getValue();
        return value == null || value.isBlank() ? null : new BigDecimal(value.trim());
    }
}