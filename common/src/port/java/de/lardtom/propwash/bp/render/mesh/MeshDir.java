package de.lardtom.propwash.bp.render.mesh;

import org.jspecify.annotations.Nullable;
import org.joml.Vector3f;
import org.joml.Vector3fc;

public enum MeshDir {
    DOWN("down", 0, -1, 0, new int[][]{{0, 1, 5}, {0, 1, 2}, {3, 1, 2}, {3, 1, 5}}),
    UP("up", 0, 1, 0, new int[][]{{0, 4, 2}, {0, 4, 5}, {3, 4, 5}, {3, 4, 2}}),
    NORTH("north", 0, 0, -1, new int[][]{{3, 4, 2}, {3, 1, 2}, {0, 1, 2}, {0, 4, 2}}),
    SOUTH("south", 0, 0, 1, new int[][]{{0, 4, 5}, {0, 1, 5}, {3, 1, 5}, {3, 4, 5}}),
    WEST("west", -1, 0, 0, new int[][]{{0, 4, 2}, {0, 1, 2}, {0, 1, 5}, {0, 4, 5}}),
    EAST("east", 1, 0, 0, new int[][]{{3, 4, 5}, {3, 1, 5}, {3, 1, 2}, {3, 4, 2}});

    private static final MeshDir[] VALUES = values();

    private final String key;
    private final Vector3fc normal;
    private final int[][] corners;

    MeshDir(String key, int x, int y, int z, int[][] corners) {
        this.key = key;
        this.normal = new Vector3f(x, y, z);
        this.corners = corners;
    }

    public String key() {
        return this.key;
    }

    public Vector3fc normal() {
        return this.normal;
    }

    public int axis() {
        return this.normal.x() != 0 ? 0 : this.normal.y() != 0 ? 1 : 2;
    }

    int corner(int vertex, int component) {
        return this.corners[vertex][component];
    }

    public static @Nullable MeshDir byKey(@Nullable String key) {
        if (key == null) {
            return null;
        }
        for (MeshDir dir : VALUES) {
            if (dir.key.equals(key)) {
                return dir;
            }
        }
        return null;
    }

    public static @Nullable MeshDir closest(Vector3fc direction) {
        if (!direction.isFinite()) {
            return null;
        }
        MeshDir best = null;
        float closest = 0.0F;
        for (MeshDir candidate : VALUES) {
            float product = direction.dot(candidate.normal);
            if (product >= 0.0F && product > closest) {
                closest = product;
                best = candidate;
            }
        }
        return best;
    }

    public MeshDir rotate(org.joml.Matrix4fc matrix) {
        Vector3f turned = matrix.transformDirection(new Vector3f(this.normal));
        MeshDir found = closest(turned);
        return found == null ? this : found;
    }
}
