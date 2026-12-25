package de.bytestore.plugin.store;

import java.math.BigDecimal;

/** Search criteria for filtering, sorting, and paging through the published plugin catalog. */
public record PluginStoreSearch(String query, PriceType priceType, BigDecimal minimumPrice, BigDecimal maximumPrice,
                                String category, Sort sort, int page, Integer pageSize) {
    /** Selects whether the catalog includes all plugins, only free plugins, or only paid plugins. */
    public enum PriceType {
        ALL, FREE, PAID
    }

    /** Selects the ordering applied to matching catalog entries. */
    public enum Sort {
        NEWEST, POPULAR, PRICE_ASC, PRICE_DESC, NAME
    }
}