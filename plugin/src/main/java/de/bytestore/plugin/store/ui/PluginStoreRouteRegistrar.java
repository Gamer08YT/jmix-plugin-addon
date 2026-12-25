package de.bytestore.plugin.store.ui;

import com.vaadin.flow.router.RouteConfiguration;
import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.VaadinServiceInitListener;
import io.jmix.flowui.view.DefaultMainViewParent;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "jmix.store", name = "enabled", havingValue = "true", matchIfMissing = true)
public class PluginStoreRouteRegistrar implements VaadinServiceInitListener {
    @Override
    @SuppressWarnings("unchecked")
    public void serviceInit(ServiceInitEvent event) {
        RouteConfiguration routeConfiguration = RouteConfiguration.forRegistry(event.getSource().getRouter().getRegistry());
        routeConfiguration.setRoute("store", PluginStoreView.class, DefaultMainViewParent.class);
        routeConfiguration.setRoute("store/:slug", PluginStoreDetailView.class, DefaultMainViewParent.class);
    }
}