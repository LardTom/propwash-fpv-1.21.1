package de.lardtom.propwash.bp.client;

import de.lardtom.propwash.accessory.AccessoryModule;
import de.lardtom.propwash.accessory.client.AccessoryScreen;
import de.lardtom.propwash.content.client.ContentClient;
import de.lardtom.propwash.creative.client.CreativeClient;
import de.lardtom.propwash.guide.client.GuideClient;
import de.lardtom.propwash.drone.DroneModule;
import de.lardtom.propwash.drone.client.DroneServiceScreen;
import de.lardtom.propwash.input.client.screen.KeysTab;
import de.lardtom.propwash.osd.client.OsdClient;
import de.lardtom.propwash.input.client.screen.ModesTab;
import de.lardtom.propwash.input.client.screen.ReceiverTab;
import de.lardtom.propwash.registry.client.ClientRegistrar;
import de.lardtom.propwash.server.client.ServerClient;
import de.lardtom.propwash.ui.client.UiClient;
import de.lardtom.propwash.ui.client.config.ConfigTabs;

public final class GuiClient {
    private static boolean initialized;

    private GuiClient() {
    }

    public static void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        UiClient.init();
        ContentClient.init();
        ServerClient.init();
        OsdClient.init();
        CreativeClient.init();
        GuideClient.init();
        ConfigTabs.register(ReceiverTab::new);
        ConfigTabs.register(ModesTab::new);
        ConfigTabs.register(KeysTab::new);
        ClientRegistrar.menuScreen(AccessoryModule.ACCESSORY_MENU, AccessoryScreen::new);
        ClientRegistrar.menuScreen(DroneModule.DRONE_SERVICE_MENU, DroneServiceScreen::new);
    }
}
