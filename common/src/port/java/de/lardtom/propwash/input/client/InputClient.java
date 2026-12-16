package de.lardtom.propwash.input.client;

import de.lardtom.propwash.bp.input.client.InputHost;
import de.lardtom.propwash.bp.input.client.PilotInputHost;
import de.lardtom.propwash.core.client.ClientBus;
import de.lardtom.propwash.input.InputConfig;
import net.minecraft.client.Minecraft;

public final class InputClient {
    private InputClient() {
    }

    public static void init() {
        InputConfig.CONFIG.load();
        InputHost.install(PilotInputHost.INSTANCE);
        InputKeys.bootstrap();
        ClientBus.TICK_END.register(InputClient::onClientTick);
        ClientBus.DISCONNECT.register(minecraft -> TransmitterInput.INSTANCE.onDisconnect());
    }

    public static void openReceiverWizard(Minecraft minecraft) {
        InputHost.get().openReceiverWizard(minecraft);
    }

    private static void onClientTick(Minecraft minecraft) {
        InputHost host = InputHost.get();
        while (InputKeys.RECEIVER_WIZARD.consumeClick()) {
            if (minecraft.screen == null && !host.openOnboardingFromKey(minecraft)) {
                openReceiverWizard(minecraft);
            }
        }
        host.tick(minecraft);
    }
}
