package de.lardtom.propwash.freecam.client;

import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.freecam.FreecamPreset;
import de.lardtom.propwash.freecam.FreecamRules;
import de.lardtom.propwash.input.StickPositions;
import de.lardtom.propwash.sim.DroneSim;
import net.minecraft.client.Minecraft;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.jspecify.annotations.Nullable;

import java.util.Map;

public final class FreecamSession {
    public static final FreecamSession INSTANCE = new FreecamSession();
    public static final String RULE = "allow_freecam";

    private FreecamSession() {
    }

    public static boolean active() {
        return false;
    }

    public @Nullable DroneSim sim() {
        return null;
    }

    public FreecamPreset preset() {
        return FreecamPreset.FIVE;
    }

    public boolean edge() {
        return false;
    }

    public Vector3d position(Vector3d dest) {
        return dest;
    }

    public Vector3d velocity(Vector3d dest) {
        return dest;
    }

    public boolean testInput() {
        return false;
    }

    public StickPositions sticks() {
        return StickPositions.IDLE;
    }

    public static FreecamRules.Denial denialFromMenu(Minecraft mc) {
        return FreecamRules.Denial.NO_WORLD;
    }

    public FreecamRules.Denial tryStart(Minecraft mc) {
        return FreecamRules.Denial.NO_WORLD;
    }

    public void applyTune(Map<String, Float> values) {
    }

    public boolean cameraPose(Vector3d outPosition, Quaternionf outRotation) {
        return false;
    }

    public DroneBuild build() {
        return DroneBuild.FREESTYLE;
    }
}
