package de.lardtom.propwash.freecam.client;

import de.lardtom.propwash.freecam.FreecamPreset;
import net.minecraft.network.chat.Component;

public final class FreecamClient {
    private FreecamClient() {
    }

    public static void init() {
    }

    public static Component title(FreecamPreset preset) {
        return Component.empty();
    }

    public static Component osdName(FreecamPreset preset) {
        return Component.empty();
    }
}
