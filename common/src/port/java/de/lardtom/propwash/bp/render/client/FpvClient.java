package de.lardtom.propwash.bp.render.client;

import de.lardtom.propwash.bp.drone.client.PilotHooks;
import de.lardtom.propwash.bp.gui.HudLayers;
import de.lardtom.propwash.core.client.ClientBus;
import de.lardtom.propwash.drone.QuadcopterEntity;
import de.lardtom.propwash.drone.client.FpvView;
import de.lardtom.propwash.drone.client.PilotBodyHud;
import de.lardtom.propwash.drone.client.PilotHeads;
import de.lardtom.propwash.drone.operator.client.OperatorClient;
import de.lardtom.propwash.registry.client.HudVisibility;
import de.lardtom.propwash.registry.client.VanillaHudLayer;
import de.lardtom.propwash.video.client.VideoClient;
import de.lardtom.propwash.gpucompat.client.GpuCompatHooks;
import de.lardtom.propwash.bp.render.compat.SodiumCompat;

public final class FpvClient {
    private static boolean initialized;

    private FpvClient() {
    }

    public static synchronized void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        VideoClient.init();
        OperatorClient.init();
        HudLayers.hide(VanillaHudLayer.CAMERA_OVERLAYS, FpvView::active);
        ClientBus.FRAME_START.register(PilotBodyHud::onFrame);
        ClientBus.FRAME_START.register((minecraft, delta) -> GpuCompatHooks.decision());
        ClientBus.FRAME_START.register((minecraft, delta) -> {
            if (SodiumCompat.present() && FpvView.active()) {
                SodiumCompat.scheduleTerrainUpdate();
            }
        });
        HudLayers.register(PilotBodyHud.ID, PilotBodyHud::extract, HudVisibility.ALWAYS);
        QuadcopterEntity.CLIENT_TICK.register(PilotHeads::onDroneTick);
        ClientBus.TICK_END.register(PilotHeads::onClientTick);
        ClientBus.FRAME_START.register(PilotHeads::onFrame);
        ClientBus.DISCONNECT.register(minecraft -> PilotHeads.reset());
    }

    public static boolean hooksInstalled() {
        return PilotHooks.get().getClass() == PilotHooks.class;
    }
}
