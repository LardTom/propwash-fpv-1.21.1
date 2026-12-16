package de.lardtom.propwash.bp.content;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.build.PartInfo;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

public final class ExcludedParts {
    public static final List<String> KEYS = List.of("led_strip", "action_cam_light", "action_cam_heavy", "action_cam_flashback");

    private ExcludedParts() {
    }

    public static boolean excluded(PartInfo part) {
        return excluded(part.id().getNamespace(), part.key());
    }

    public static boolean excluded(ResourceLocation id) {
        return excluded(id.getNamespace(), id.getPath());
    }

    public static boolean excluded(String namespace, String key) {
        if (!Constants.MOD_ID.equals(namespace)) {
            return false;
        }
        for (String excluded : KEYS) {
            if (key.equals(excluded) || key.startsWith(excluded + "_")) {
                return true;
            }
        }
        return false;
    }
}
