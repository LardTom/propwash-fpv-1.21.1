package de.lardtom.camdrones.part;

import de.lardtom.camdrones.CamDrones;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class GimbalTable {
    public static final ResourceLocation COMPACT = CamDrones.id("gimbal_compact");
    public static final ResourceLocation TOUR = CamDrones.id("gimbal_tour");
    public static final ResourceLocation CINE = CamDrones.id("gimbal_cine");
    public static final int DEFAULT_FOCAL_MM = 24;

    private static final Map<ResourceLocation, Spec> SPECS = Map.of(
            COMPACT, new Spec(-90.0, 30.0, false, false, List.of(DEFAULT_FOCAL_MM)),
            TOUR, new Spec(-90.0, 30.0, false, false, List.of(DEFAULT_FOCAL_MM, 70)),
            CINE, new Spec(-90.0, 60.0, true, true, List.of()));

    private GimbalTable() {
    }

    public static boolean isGimbal(ResourceLocation accessory) {
        return SPECS.containsKey(accessory);
    }

    public static Optional<Spec> spec(ResourceLocation accessory) {
        return Optional.ofNullable(SPECS.get(accessory));
    }

    public record Spec(double minTiltDeg, double maxTiltDeg, boolean fullPan, boolean lensBay, List<Integer> builtInFocalMm) {
        public Spec {
            builtInFocalMm = List.copyOf(builtInFocalMm);
        }
    }
}
