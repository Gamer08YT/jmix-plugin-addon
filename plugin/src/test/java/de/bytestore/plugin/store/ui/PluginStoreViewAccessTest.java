package de.bytestore.plugin.store.ui;

import com.vaadin.flow.server.auth.AnonymousAllowed;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class PluginStoreViewAccessTest {
    @Test
    void allowsAnonymousAccessToCatalogAndPluginDetails() {
        assertTrue(PluginStoreView.class.isAnnotationPresent(AnonymousAllowed.class));
        assertTrue(PluginStoreDetailView.class.isAnnotationPresent(AnonymousAllowed.class));
    }
}