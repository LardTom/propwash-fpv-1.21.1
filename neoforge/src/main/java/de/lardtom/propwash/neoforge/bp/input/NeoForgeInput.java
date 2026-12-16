package de.lardtom.propwash.neoforge.bp.input;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.core.client.ClientBus;
import de.lardtom.propwash.registry.client.ClientRegistrar;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

import java.util.List;

@EventBusSubscriber(modid = Constants.MOD_ID, value = Dist.CLIENT)
public final class NeoForgeInput {
    private NeoForgeInput() {
    }

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        List<KeyMapping> mappings = ClientRegistrar.freezeKeyMappings();
        for (KeyMapping mapping : mappings) {
            event.register(mapping);
        }
        ClientBus.KEY_MAPPINGS_REGISTERED.fire(l -> l.accept(mappings));
    }

    @SubscribeEvent
    public static void loggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        ClientBus.fireLogin(Minecraft.getInstance());
    }

    @SubscribeEvent
    public static void clientTick(ClientTickEvent.Post event) {
        ClientBus.TICK_END.fire(l -> l.accept(Minecraft.getInstance()));
    }
}
