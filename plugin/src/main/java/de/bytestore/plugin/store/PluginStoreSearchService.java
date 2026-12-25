package de.bytestore.plugin.store;

import de.bytestore.plugin.entity.PluginStorePlugin;
import de.bytestore.plugin.store.configuration.PluginStoreProperties;
import io.jmix.core.DataManager;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Builds and executes filtered, paginated queries over the published plugin catalog. */
@Service
@ConditionalOnProperty(prefix = "jmix.store", name = "enabled", havingValue = "true", matchIfMissing = true)
public class PluginStoreSearchService {
    private final DataManager dataManager;
    private final PluginStoreProperties properties;

    /** Creates the search service with persistence access and catalog pagination settings. */
    public PluginStoreSearchService(DataManager dataManager, PluginStoreProperties properties) {
        this.dataManager = dataManager;
        this.properties = properties;
    }

    /** Validates search constraints, applies filters and sorting, and fetches one extra row to detect more pages. */
    public PluginStorePage search(PluginStoreSearch search) {
        PluginStoreSearch request = search == null
                ? new PluginStoreSearch(null, PluginStoreSearch.PriceType.ALL, null, null, null,
                PluginStoreSearch.Sort.NEWEST, 0, null)
                : search;
        int page = Math.max(0, request.page());
        int pageSize = request.pageSize() == null ? properties.getPagination().getDefaultPageSize()
                : request.pageSize();
        int maxPageSize = Math.max(1, Math.min(properties.getPagination().getMaxPageSize(), Integer.MAX_VALUE - 1));
        pageSize = Math.max(1, Math.min(pageSize, maxPageSize));
        page = Math.min(page, Integer.MAX_VALUE / pageSize);
        if (request.minimumPrice() != null && request.minimumPrice().signum() < 0
                || request.maximumPrice() != null && request.maximumPrice().signum() < 0) {
            throw new IllegalArgumentException("Price limits must not be negative");
        }
        if (request.minimumPrice() != null && request.maximumPrice() != null
                && request.minimumPrice().compareTo(request.maximumPrice()) > 0) {
            throw new IllegalArgumentException("Minimum price cannot exceed maximum price");
        }

        StringBuilder query = new StringBuilder("select p from plugin_StorePlugin p where p.published = true and p.active = true");
        List<QueryParameter> parameters = new ArrayList<>();
        if (request.query() != null && !request.query().isBlank()) {
            query.append(" and (lower(p.name) like :text or lower(p.summary) like :text or lower(p.description) like :text")
                    .append(" or lower(p.publisherName) like :text or lower(p.tags) like :text or lower(p.categories) like :text)");
            parameters.add(new QueryParameter("text", "%" + request.query().trim().toLowerCase(Locale.ROOT) + "%"));
        }
        PluginStoreSearch.PriceType priceType = request.priceType() == null
                ? PluginStoreSearch.PriceType.ALL : request.priceType();
        if (!properties.getPaidPlugins().isEnabled()) {
            query.append(" and p.price = 0");
        }
        if (priceType == PluginStoreSearch.PriceType.FREE) {
            query.append(" and p.price = 0");
        } else if (priceType == PluginStoreSearch.PriceType.PAID) {
            query.append(" and p.price > 0");
        }
        if (request.minimumPrice() != null) {
            query.append(" and p.price >= :minimumPrice");
            parameters.add(new QueryParameter("minimumPrice", request.minimumPrice()));
        }
        if (request.maximumPrice() != null) {
            query.append(" and p.price <= :maximumPrice");
            parameters.add(new QueryParameter("maximumPrice", request.maximumPrice()));
        }
        if (request.category() != null && !request.category().isBlank()) {
            query.append(" and lower(p.categories) like :category");
            parameters.add(new QueryParameter("category", "%|" + normalizeToken(request.category()) + "|%"));
        }
        query.append(" order by ").append(sortClause(request.sort()));
        var loader = dataManager.load(PluginStorePlugin.class).query(query.toString())
                .firstResult(page * pageSize).maxResults(pageSize + 1);
        for (QueryParameter parameter : parameters) {
            loader.parameter(parameter.name(), parameter.value());
        }
        List<PluginStorePlugin> plugins = loader.list();
        boolean hasNext = plugins.size() > pageSize;
        if (hasNext) {
            plugins = new ArrayList<>(plugins.subList(0, pageSize));
        }
        return new PluginStorePage(List.copyOf(plugins), page, pageSize, hasNext);
    }

    /** Normalizes a category token to the delimiter-safe form used in persisted category lists. */
    private static String normalizeToken(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT).replace("|", "");
    }

    /** Maps the requested sort option to a fixed query clause rather than accepting arbitrary query text. */
    private static String sortClause(PluginStoreSearch.Sort sort) {
        if (sort == null) {
            return "p.createdAt desc";
        }
        return switch (sort) {
            case POPULAR -> "p.downloadCount desc, p.createdAt desc, p.id asc";
            case PRICE_ASC -> "p.price asc, p.name asc, p.id asc";
            case PRICE_DESC -> "p.price desc, p.name asc, p.id asc";
            case NAME -> "p.name asc, p.id asc";
            case NEWEST -> "p.publishedAt desc, p.id asc";
        };
    }

    /** Holds a named value that will be bound to the catalog query. */
    private record QueryParameter(String name, Object value) {
    }
}