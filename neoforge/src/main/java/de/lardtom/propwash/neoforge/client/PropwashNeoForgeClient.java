package de.lardtom.propwash.neoforge.client;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.client.BackportClient;
import de.lardtom.propwash.bp.content.client.BuiltinContentClient;
import de.lardtom.propwash.neoforge.bp.gui.NeoForgeGui;
import de.lardtom.propwash.neoforge.bp.render.NeoForgeRender;
import de.lardtom.propwash.bp.client.ClientEvents;
import de.lardtom.propwash.network.client.ClientNet;
import de.lardtom.propwash.registry.client.ClientRegistrar;
import de.lardtom.propwash.registry.client.ConfigScreenFactory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.HashMap;
import java.util.Map;

@Mod(value = Constants.MOD_ID, dist = Dist.CLIENT)
public final class PropwashNeoForgeClient {
    private static Map<CustomPacketPayload.Type<?>, ClientNet.Handler<?>> handlers;

    public PropwashNeoForgeClient() {
        BackportClient.init();
        BuiltinContentClient.init();
        NeoForgeRender.init();
        NeoForgeGui.init();
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> ClientEvents.TICK_END.fire(Minecraft.getInstance()));
        ConfigScreenFactory configScreen = ClientRegistrar.configScreenFactory();
        if (configScreen != null) {
            ModLoadingContext.get().getActiveContainer().registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> configScreen.create(parent));
        }
    }

    private static synchronized Map<CustomPacketPayload.Type<?>, ClientNet.Handler<?>> handlers() {
        if (handlers == null) {
            Map<CustomPacketPayload.Type<?>, ClientNet.Handler<?>> map = new HashMap<>();
            for (ClientNet.Handler<?> handler : ClientNet.freezeAllowingMissing(missing -> {
                if (!missing.isEmpty()) {
                    Constants.LOG.warn("Backport: {} Server→Client-Payloads noch ohne Client-Handler: {}", missing.size(),
                            missing.stream().map(type -> type.id().toString()).toList());
                }
            })) {
                map.put(handler.type(), handler);
            }
            handlers = map;
        }
        return handlers;
    }

    public static void dispatch(CustomPacketPayload payload, IPayloadContext context) {
        ClientNet.Handler<?> handler = handlers().get(payload.type());
        if (handler != null && context.player() instanceof LocalPlayer player) {
            handle(handler, payload, player);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends CustomPacketPayload> void handle(ClientNet.Handler<T> handler, CustomPacketPayload payload, LocalPlayer player) {
        handler.handler().handle((T) payload, new ClientNet.ClientPayloadContext(Minecraft.getInstance(), player));
    }
}
