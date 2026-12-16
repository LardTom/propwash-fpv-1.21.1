package de.lardtom.propwash.drone.client;

import de.lardtom.propwash.core.client.ClientBus;
import de.lardtom.propwash.drone.QuadcopterEntity;
import de.lardtom.propwash.drone.RadioLink;
import de.lardtom.propwash.drone.net.DroneResetS2C;
import de.lardtom.propwash.input.client.InputKeys;
import de.lardtom.propwash.network.client.ClientNet;
import de.lardtom.propwash.server.client.ClientServerRules;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

public final class DroneClient {
    private static boolean initialized;

    private DroneClient() {
    }

    public static synchronized void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        DroneClientConfig.CONFIG.load();
        InputKeys.bootstrap();
        QuadcopterEntity.setLocalPlayerCheck(PilotSession::isLocalPlayer);
        QuadcopterEntity.CLIENT_TICK.register(PilotSession.INSTANCE::onDroneClientTick);
        ClientBus.TICK_END.register(PilotSession.INSTANCE::onClientTick);
        ClientBus.FRAME_START.register(PilotSession.INSTANCE::onFrame);
        ClientBus.FRAME_START.register(LosView::onFrame);
        ClientBus.DISCONNECT.register(PilotSession.INSTANCE::onDisconnect);
        RadioLink.SERVER_LIMIT = () -> ClientServerRules.INSTANCE.maxPilotDistance();
        RadioLink.LOCAL_FREE_RANGE = () -> RadioLink.freeRange(Minecraft.getInstance().player);
        ClientNet.handle(DroneResetS2C.TYPE, (payload, context) -> onReset(payload, context));
    }

    private static void onReset(DroneResetS2C payload, ClientNet.ClientPayloadContext context) {
        if (context.minecraft().level == null) {
            return;
        }
        Entity entity = context.minecraft().level.getEntity(payload.entityId());
        if (!(entity instanceof QuadcopterEntity drone)) {
            return;
        }
        if (PilotSession.INSTANCE.drone() == drone) {
            PilotSession.INSTANCE.onReset(payload);
            return;
        }
        Quaternionf orientation = new Quaternionf(payload.qx(), payload.qy(), payload.qz(), payload.qw()).normalize();
        drone.snapClientPose(payload.keepPosition() ? drone.position() : new Vec3(payload.x(), payload.y(), payload.z()), orientation);
    }
}
