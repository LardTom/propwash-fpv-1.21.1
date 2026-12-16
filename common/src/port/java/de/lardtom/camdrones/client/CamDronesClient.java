package de.lardtom.camdrones.client;

import de.lardtom.camdrones.CamDrones;
import de.lardtom.camdrones.client.gimbal.GimbalClient;
import de.lardtom.camdrones.client.hud.CamHud;
import de.lardtom.camdrones.client.input.CamKeys;
import de.lardtom.camdrones.client.planner.PlannerClient;
import de.lardtom.camdrones.client.school.CamSchool;
import de.lardtom.camdrones.integration.autonomy.client.AutonomyClient;
import de.lardtom.camdrones.integration.client.PilotNavContext;
import de.lardtom.camdrones.net.CamNetwork;
import de.lardtom.propwash.apiimpl.Api17Registries;
import de.lardtom.propwash.core.client.ClientBus;
import de.lardtom.propwash.drone.operator.client.OperatorView;
import de.lardtom.propwash.network.client.ClientNet;
import de.lardtom.propwash.registry.client.ClientRegistrar;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.function.Consumer;

public final class CamDronesClient {
    public static final String KEY_CATEGORY = "key.category." + CamDrones.MOD_ID + "." + CamKeys.CATEGORY.getPath();
    private static boolean initialized;
    private static volatile Consumer<Minecraft> devTick = minecraft -> {
    };

    private CamDronesClient() {
    }

    public static synchronized void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        CamDrones.LOG.info("{} Client bereit", CamDrones.MOD_NAME);
        PilotNavContext.install();
        Api17Registries.Client.spectator(OperatorView::spectate);
        CamHud.init();
        PlannerClient.init();
        AutonomyClient.init();
        GimbalClient.init();
        CamSchool.init();
        for (KeyMapping mapping : CamKeys.create(KEY_CATEGORY)) {
            ClientRegistrar.registerKeyMapping(mapping);
        }
        for (CamNetwork.ClientBound<?> bound : CamNetwork.clientBound()) {
            receive(bound.type());
        }
        CamNetwork.bindClient(new CamNetwork.ClientSender() {
            @Override
            public boolean canSend(CustomPacketPayload.Type<?> type) {
                return ClientNet.canSend(type);
            }

            @Override
            public void send(CustomPacketPayload payload) {
                ClientNet.sendToServer(payload);
            }
        });
        ClientBus.TICK_END.register(CamHud::tick);
        ClientBus.TICK_END.register(PlannerClient::tick);
        ClientBus.TICK_END.register(GimbalClient::tick);
        ClientBus.TICK_END.register(CamDronesClient::tick);
    }

    public static void devTick(Consumer<Minecraft> listener) {
        devTick = devTick.andThen(listener);
    }

    public static void tick(Minecraft minecraft) {
        devTick.accept(minecraft);
    }

    private static <T extends CustomPacketPayload> void receive(CustomPacketPayload.Type<T> type) {
        ClientNet.handle(type, (payload, context) -> CamNetwork.dispatchClient(payload));
    }
}
