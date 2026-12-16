package de.lardtom.propwash.share;

import de.lardtom.propwash.api.build.DroneData;

import java.util.Collection;
import java.util.Optional;

public final class ShareService {
    private ShareService() {
    }

    public static String encode(DroneData data, Collection<ShareLayer> layers, boolean addonInfo, Optional<String> osdJson) {
        return "";
    }
}
