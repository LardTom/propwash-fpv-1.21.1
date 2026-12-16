package de.lardtom.propwash.bp;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.network.ProtocolVersionPayload;
import de.lardtom.propwash.platform.Services;

public final class Backport {
    public static final String MINECRAFT_VERSION = "1.21.1";
    private static boolean initialized;

    private Backport() {
    }

    public static void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        Constants.LOG.info("{} {} für Minecraft {} auf {} (Netzprotokoll {})", Constants.MOD_NAME, Services.PLATFORM.getModVersion(),
                MINECRAFT_VERSION, Services.PLATFORM.getPlatformName(), ProtocolVersionPayload.localProtocol());
    }
}
