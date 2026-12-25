package de.bytestore.plugin.store.ui;

import com.vaadin.flow.router.RouteConfiguration;
import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.VaadinServiceInitListener;
import io.jmix.flowui.view.DefaultMainViewParent;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Registers the store catalog and plugin-detail routes when the store is enabled. */
@Component
@ConditionalOnProperty(prefix = "jmix.store", name = "enabled", havingValue = "true", matchIfMissing = true)
public class PluginStoreRouteRegistrar implements VaadinServiceInitListener {
    /** Adds the catalog and detail routes to the initialized Vaadin service. */
    @Override
    @SuppressWarnings("unchecked")
    public void serviceInit(ServiceInitEvent event) {
        RouteConfiguration routeConfiguration = RouteConfiguration.forRegistry(event.getSource().getRouter().getRegistry());
        routeConfiguration.setRoute("plugin-store", PluginStoreView.class, DefaultMainViewParent.class);
        routeConfiguration.setRoute("plugin-store/:slug", PluginStoreDetailView.class, DefaultMainViewParent.class);
    }
}