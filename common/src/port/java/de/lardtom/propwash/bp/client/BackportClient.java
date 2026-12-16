package de.lardtom.propwash.bp.client;

import de.lardtom.camdrones.client.CamDronesClient;
import de.lardtom.propwash.accessory.client.AccessoryClient;
import de.lardtom.propwash.apiimpl.client.ApiClient;
import de.lardtom.propwash.audio.client.AudioClient;
import de.lardtom.propwash.core.DevExtensions;
import de.lardtom.propwash.core.client.ClientBus;
import de.lardtom.propwash.drone.client.DroneClient;
import de.lardtom.propwash.input.addon.client.AddonSwitchClient;
import de.lardtom.propwash.input.client.InputClient;
import de.lardtom.propwash.interact.client.InteractClient;
import de.lardtom.propwash.relay.client.RelayClient;
import de.lardtom.propwash.race.client.RaceClient;
import de.lardtom.propwash.rescue.client.RescueClient;
import de.lardtom.propwash.stats.client.StatsClient;

public final class BackportClient {
    private static boolean initialized;

    private BackportClient() {
    }

    public static void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        RescueClient.init();
        InputClient.init();
        DroneClient.init();
        RelayClient.init();
        AudioClient.init();
        InteractClient.init();
        AccessoryClient.init();
        AddonSwitchClient.init();
        ApiClient.init();
        GuiClient.init();
        CamDronesClient.init();
        RaceClient.init();
        StatsClient.init();
        DevExtensions.client();
        ClientBus.REGISTER_HUD_LAYERS.fire(Runnable::run);
    }
}
