package de.bytestore.plugin.store;

import java.util.List;

public record PluginStoreSearchResponse(List<PluginStorePluginDto> plugins, int page, int pageSize, boolean hasNext) {
}