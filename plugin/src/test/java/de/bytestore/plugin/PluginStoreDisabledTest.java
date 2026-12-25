package de.bytestore.plugin;

import de.bytestore.plugin.store.PluginStoreController;
import de.bytestore.plugin.store.PluginStoreDownloadService;
import de.bytestore.plugin.store.PluginStoreFileStorage;
import de.bytestore.plugin.store.PluginStoreManagementService;
import de.bytestore.plugin.store.PluginStorePaymentService;
import de.bytestore.plugin.store.PluginStoreSearchService;
import de.bytestore.plugin.store.PluginStoreService;
import de.bytestore.plugin.store.configuration.PluginStoreProperties;
import de.bytestore.plugin.store.ui.PluginStoreDetailView;
import de.bytestore.plugin.store.ui.PluginStoreRouteRegistrar;
import de.bytestore.plugin.store.ui.PluginStoreView;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import static org.junit.jupiter.api.Assertions.assertFalse;

@SpringBootTest(properties = {
        "jmix.store.enabled=false",
        "jmix.store.paid-plugins.enabled=false",
        "jmix.store.developer-portal.enabled=false"
})
class PluginStoreDisabledTest {
    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private PluginStoreProperties properties;

    @Test
    void disabledStoreDoesNotCreateServicesOrApiController() {
        assertFalse(properties.isEnabled());
        assertFalse(properties.getPaidPlugins().isEnabled());
        assertFalse(properties.getDeveloperPortal().isEnabled());
        assertFalse(applicationContext.getBeansOfType(PluginStoreService.class).size() > 0);
        assertFalse(applicationContext.getBeansOfType(PluginStoreController.class).size() > 0);
        assertFalse(applicationContext.getBeansOfType(PluginStoreSearchService.class).size() > 0);
        assertFalse(applicationContext.getBeansOfType(PluginStoreManagementService.class).size() > 0);
        assertFalse(applicationContext.getBeansOfType(PluginStorePaymentService.class).size() > 0);
        assertFalse(applicationContext.getBeansOfType(PluginStoreDownloadService.class).size() > 0);
        assertFalse(applicationContext.getBeansOfType(PluginStoreFileStorage.class).size() > 0);
        assertFalse(applicationContext.getBeansOfType(PluginStoreRouteRegistrar.class).size() > 0);
        assertFalse(applicationContext.getBeansOfType(PluginStoreView.class).size() > 0);
        assertFalse(applicationContext.getBeansOfType(PluginStoreDetailView.class).size() > 0);
    }
}