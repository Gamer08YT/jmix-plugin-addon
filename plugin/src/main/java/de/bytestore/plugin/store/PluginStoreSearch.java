package de.bytestore.plugin.store;

import java.math.BigDecimal;

public record PluginStoreSearch(String query, PriceType priceType, BigDecimal minimumPrice, BigDecimal maximumPrice,
                                String category, Sort sort, int page, Integer pageSize) {
    public enum PriceType {
        ALL, FREE, PAID
    }

    public enum Sort {
        NEWEST, POPULAR, PRICE_ASC, PRICE_DESC, NAME
    }
}