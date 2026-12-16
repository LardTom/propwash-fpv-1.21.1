package de.lardtom.propwash.bp.shim.world;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class AxisOrder {
    private static final List<Direction.Axis> YXZ = List.of(Direction.Axis.Y, Direction.Axis.X, Direction.Axis.Z);
    private static final List<Direction.Axis> YZX = List.of(Direction.Axis.Y, Direction.Axis.Z, Direction.Axis.X);

    private AxisOrder() {
    }

    public static List<Direction.Axis> of(Vec3 movement) {
        return Math.abs(movement.x) < Math.abs(movement.z) ? YZX : YXZ;
    }
}
