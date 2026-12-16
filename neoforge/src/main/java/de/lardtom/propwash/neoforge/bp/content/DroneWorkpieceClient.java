package de.lardtom.propwash.neoforge.bp.content;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.render.submit.ItemModelResolver;
import de.lardtom.propwash.drone.client.render.WorkpieceItemRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid = Constants.MOD_ID, value = Dist.CLIENT)
public final class DroneWorkpieceClient {
    private DroneWorkpieceClient() {
    }

    @SubscribeEvent
    static void setup(FMLClientSetupEvent event) {
        if (CreateBridge.createLoaded()) {
            ItemModelResolver.registerSpecial(WorkpieceItemRenderer.TYPE, WorkpieceItemRenderer.Unbaked.MAP_CODEC);
        }
    }
}
