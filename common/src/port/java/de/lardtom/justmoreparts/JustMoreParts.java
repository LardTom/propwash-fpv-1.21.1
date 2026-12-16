package de.lardtom.justmoreparts;

import de.lardtom.justmoreparts.preset.PresetModule;
import de.lardtom.propwash.api.PropwashApi;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class JustMoreParts {
    public static final String MOD_ID = "justmoreparts";
    public static final String MOD_NAME = "Propwash: Just More Parts";
    public static final String PROPWASH_ID = PropwashApi.MOD_ID;
    public static final String REQUIRED_API = "1.7";
    public static final Logger LOG = LoggerFactory.getLogger(MOD_NAME);

    private static int bundledParts = -1;
    private static int items = -1;
    private static int loot = -1;

    private JustMoreParts() {
    }

    public static synchronized void init() {
        if (bundledParts >= 0) {
            return;
        }
        PropwashApi.requireVersion(MOD_ID, REQUIRED_API);
        bundledParts = (int) PropwashApi.parts().all().stream().filter(part -> MOD_ID.equals(part.id().getNamespace())).count();
        items = bundledParts;
        loot = 0;
        PresetModule.init();
        LOG.info("{}: {} Teile, {} Presets, Propwash-API {}", MOD_NAME, bundledParts, PresetModule.registered(), PropwashApi.API_VERSION);
    }

    public static int bundledParts() {
        return bundledParts;
    }

    public static int items() {
        return items;
    }

    public static int loot() {
        return loot;
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    public static ResourceLocation propwash(String path) {
        return ResourceLocation.fromNamespaceAndPath(PROPWASH_ID, path);
    }
}
