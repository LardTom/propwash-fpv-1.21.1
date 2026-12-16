package de.lardtom.propwash.bp.gui;

import de.lardtom.propwash.osd.OsdElement;
import net.minecraft.resources.ResourceLocation;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.Set;

public final class Excluded {
    private static final Set<String> RULES = Set.of("allow_freecam", "players_create_zones");
    private static final OsdElement[] OSD = Arrays.stream(OsdElement.values())
            .filter(element -> element != OsdElement.RECORDING && element != OsdElement.FLASHBACK_BUDGET)
            .toArray(OsdElement[]::new);

    private Excluded() {
    }

    public static boolean rule(@Nullable ResourceLocation id) {
        return id != null && RULES.contains(id.getPath());
    }

    public static OsdElement[] osdElements() {
        return OSD.clone();
    }
}
