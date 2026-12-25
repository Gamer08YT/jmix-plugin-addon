package de.bytestore.plugin.store;

import java.util.List;

/** API response containing a page of public plugin details and its pagination metadata. */
public record PluginStoreSearchResponse(List<PluginStorePluginDto> plugins, int page, int pageSize, boolean hasNext) {
}