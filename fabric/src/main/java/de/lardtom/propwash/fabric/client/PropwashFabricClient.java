package de.lardtom.propwash.fabric.client;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.client.BackportClient;
import de.lardtom.propwash.bp.content.client.BuiltinContentClient;
import de.lardtom.propwash.fabric.bp.gui.FabricGui;
import de.lardtom.propwash.fabric.bp.render.FabricRender;
import de.lardtom.propwash.bp.client.ClientEvents;
import de.lardtom.propwash.core.client.ClientBus;
import de.lardtom.propwash.join.JoinClientState;
import de.lardtom.propwash.network.JoinInfoPayload;
import de.lardtom.propwash.network.PartsManifestPayload;
import de.lardtom.propwash.network.ProtocolVersionPayload;
import de.lardtom.propwash.network.client.ClientNet;
import de.lardtom.propwash.parts.PartsModule;
import de.lardtom.propwash.registry.client.ClientRegistrar;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

public final class PropwashFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BackportClient.init();
        BuiltinContentClient.init();
        FabricRender.init();
        registerPayloadHandlers();
        ClientLifecycleEvents.CLIENT_STARTED.register(minecraft -> PartsModule.freeze());
        FabricGui.init();
        ClientTickEvents.END_CLIENT_TICK.register(ClientEvents.TICK_END::fire);
        ClientTickEvents.END_CLIENT_TICK.register(minecraft -> ClientBus.TICK_END.fire(l -> l.accept(minecraft)));
        ClientPlayConnectionEvents.JOIN.register((listener, sender, minecraft) -> ClientBus.fireLogin(minecraft));
        List<KeyMapping> mappings = ClientRegistrar.freezeKeyMappings();
        for (KeyMapping mapping : mappings) {
            KeyBindingHelper.registerKeyBinding(mapping);
        }
        ClientBus.KEY_MAPPINGS_REGISTERED.fire(l -> l.accept(mappings));
    }

    private static void registerPayloadHandlers() {
        for (ClientNet.Handler<?> handler : ClientNet.freezeAllowingMissing(missing -> {
            for (CustomPacketPayload.Type<?> type : missing) {
                ClientPlayNetworking.registerGlobalReceiver(type, (payload, context) -> {
                });
            }
            if (!missing.isEmpty()) {
                Constants.LOG.warn("Backport: {} Server→Client-Payloads noch ohne Client-Handler: {}", missing.size(),
                        missing.stream().map(type -> type.id().toString()).toList());
            }
        })) {
            registerHandler(handler);
        }
        ClientConfigurationNetworking.registerGlobalReceiver(ProtocolVersionPayload.TYPE, (payload, context) ->
                context.responseSender().sendPacket(ProtocolVersionPayload.local()));
        ClientConfigurationNetworking.registerGlobalReceiver(JoinInfoPayload.TYPE, (payload, context) ->
                context.responseSender().sendPacket(JoinClientState.onServerInfo(payload)));
        ClientConfigurationNetworking.registerGlobalReceiver(PartsManifestPayload.TYPE, (payload, context) ->
                context.responseSender().sendPacket(JoinClientState.onServerParts(payload)));
    }

    private static <T extends CustomPacketPayload> void registerHandler(ClientNet.Handler<T> handler) {
        ClientPlayNetworking.registerGlobalReceiver(handler.type(), (payload, context) ->
                handler.handler().handle(payload, new ClientNet.ClientPayloadContext(context.client(), context.player())));
    }
}
