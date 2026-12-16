package de.lardtom.propwash.compat.flashback.client;

import net.minecraft.world.entity.Entity;
import org.joml.Vector3fc;

public final class ReplayView {
    private ReplayView() {
    }

    public static boolean hides(Entity drone, double camX, double camY, double camZ, Vector3fc forward) {
        return false;
    }
}
