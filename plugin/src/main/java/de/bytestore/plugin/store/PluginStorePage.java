package de.bytestore.plugin.store;

import de.bytestore.plugin.entity.PluginStorePlugin;

import java.util.List;

/** A page of matching plugins and the pagination metadata needed to request the next page. */
public record PluginStorePage(List<PluginStorePlugin> plugins, int page, int pageSize, boolean hasNext) {
}