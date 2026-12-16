package de.lardtom.propwash.drone.client.render;

import de.lardtom.propwash.bp.client.ClientEvents;
import de.lardtom.propwash.bp.render.submit.ItemModelResolver;
import de.lardtom.propwash.drone.client.dust.DustClient;
import de.lardtom.propwash.drone.client.trail.TrailClient;
import de.lardtom.propwash.ui.client.config.ConfigTabs;

public final class DroneRenderClient {
    private static boolean initialized;

    private DroneRenderClient() {
    }

    public static synchronized void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        DroneRenderConfig.CONFIG.load();
        ItemModelResolver.registerSpecial(PartItemRenderer.TYPE, PartItemRenderer.Unbaked.MAP_CODEC);
        ItemModelResolver.registerSpecial(DroneItemRenderer.TYPE, DroneItemRenderer.Unbaked.MAP_CODEC);
        ItemModelResolver.registerSpecial(RemoteGimbalRenderer.TYPE, RemoteGimbalRenderer.Unbaked.MAP_CODEC);
        PropDamageProperty.register();
        ConfigTabs.register(DroneRenderConfigTab::new);
        ClientEvents.TICK_END.register(DroneSizeNotice::onClientTick);
        TrailClient.init();
        DustClient.init();
    }
}
