package de.bytestore.plugin.store;

import de.bytestore.plugin.entity.PluginStorePlugin;

import java.util.List;

public record PluginStorePage(List<PluginStorePlugin> plugins, int page, int pageSize, boolean hasNext) {
}