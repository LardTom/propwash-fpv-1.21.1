package de.lardtom.propwash.bp.content;

import de.lardtom.propwash.bp.content.flash.FlashSticks;
import de.lardtom.propwash.bp.content.line.DroneLine;
import de.lardtom.justmoreparts.JustMoreParts;
import de.lardtom.propwash.Constants;
import de.lardtom.propwash.api.PropwashApi;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class BuiltinContent {
    public static final String JUST_MORE_PARTS = "justmoreparts";
    public static final String CAMERA_DRONES = "camdrones";
    public static final String MOB_DEFENSE = "mobdefense";
    public static final List<String> NAMESPACES = List.of(JUST_MORE_PARTS, CAMERA_DRONES, MOB_DEFENSE);
    private static final Map<String, String> MOD_NAMES = Map.of(
            JUST_MORE_PARTS, "Propwash: Just More Parts",
            CAMERA_DRONES, "Propwash: Camera Drones",
            MOB_DEFENSE, "Propwash: Mob Defense");
    private static boolean initialized;

    private BuiltinContent() {
    }

    public static Optional<String> modName(String namespace) {
        return Optional.ofNullable(MOD_NAMES.get(namespace));
    }

    public static String creatorModId(String namespace) {
        return NAMESPACES.contains(namespace) ? Constants.MOD_ID : namespace;
    }

    public static String originKey(String namespace) {
        return Constants.MOD_ID + ".content.origin." + namespace;
    }

    public static synchronized void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        BackportItems.bootstrap();
        ComboGoggles.bootstrap();
        FlashSticks.init();
        DroneLine.init();
        BandoMaps.bootstrap();
        int parts = PropwashApi.parts().loadBundled(Constants.MOD_ID);
        int items = 0;
        for (String namespace : NAMESPACES) {
            items += PropwashApi.partItems().registerItems(namespace);
        }
        JustMoreParts.init();
        MobDefenseGlue.init();
        CamDronesGlue.init();
        Constants.LOG.info("Eingebaute Inhalte: {} Teile aus JSON, {} Teil-Items ({})", parts, items, String.join(", ", NAMESPACES));
    }
}
