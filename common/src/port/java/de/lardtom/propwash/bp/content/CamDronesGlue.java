package de.lardtom.propwash.bp.content;

import de.lardtom.camdrones.CamDrones;
import de.lardtom.camdrones.command.CamCommands;
import de.lardtom.camdrones.crew.CrewService;
import de.lardtom.camdrones.integration.autonomy.WaypointTaskServer;
import de.lardtom.camdrones.net.CamNetwork;
import de.lardtom.camdrones.planner.PlannerInteractions;
import de.lardtom.camdrones.planner.PlannerItems;
import de.lardtom.propwash.api.PropwashApi;
import de.lardtom.propwash.core.event.ServerBus;
import de.lardtom.propwash.network.PropwashNet;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

import java.util.function.BiConsumer;

public final class CamDronesGlue {
    private CamDronesGlue() {
    }

    static void init() {
        CamDrones.init();
        PropwashApi.creativeTab().add(PlannerItems::creativeStacks);
        for (CamNetwork.ServerBound<?> bound : CamNetwork.serverBound()) {
            registerC2S(bound);
        }
        for (CamNetwork.ClientBound<?> bound : CamNetwork.clientBound()) {
            registerS2C(bound);
        }
        CamNetwork.bindServer(new CamNetwork.ServerSender() {
            @Override
            public boolean canSend(ServerPlayer player, CustomPacketPayload.Type<?> type) {
                return PropwashNet.canSend(player, type);
            }

            @Override
            public void send(ServerPlayer player, CustomPacketPayload payload) {
                PropwashNet.sendToPlayer(player, payload);
            }
        });
        ServerBus.REGISTER_COMMANDS.register((dispatcher, context, selection) -> CamCommands.register(dispatcher));
        ServerBus.TICK_END.register(CrewService::tick);
        ServerBus.TICK_END.register(CamDrones::serverTick);
        ServerBus.TICK_END.register(WaypointTaskServer::tick);
    }

    public static void registerComponents(BiConsumer<ResourceKey<DataComponentType<?>>, DataComponentType<?>> sink) {
        PlannerItems.registerComponents(sink);
    }

    public static void registerItems(BiConsumer<ResourceKey<Item>, Item> sink) {
        PlannerItems.registerItems(sink);
    }

    public static InteractionResult useOnEntity(Player player, InteractionHand hand, Entity target) {
        return PlannerInteractions.useOnEntity(player, hand, target);
    }

    private static <T extends CustomPacketPayload> void registerS2C(CamNetwork.ClientBound<T> bound) {
        PropwashNet.registerS2C(bound.type(), bound.codec());
    }

    private static <T extends CustomPacketPayload> void registerC2S(CamNetwork.ServerBound<T> bound) {
        PropwashNet.registerC2S(bound.type(), bound.codec(), (payload, context) -> bound.handler().handle(payload, context.player()));
    }
}
