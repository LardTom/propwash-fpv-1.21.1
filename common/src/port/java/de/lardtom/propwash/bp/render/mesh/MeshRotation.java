package de.lardtom.propwash.bp.render.mesh;

import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

public record MeshRotation(Vector3fc origin, Matrix4fc transform) {
    private static final float DEG = (float) (Math.PI / 180.0);

    public static MeshRotation axis(Vector3fc origin, int axis, float angle, boolean rescale) {
        Matrix4f result = new Matrix4f();
        if (angle != 0.0F) {
            result.rotation(angle * DEG, axis == 0 ? 1 : 0, axis == 1 ? 1 : 0, axis == 2 ? 1 : 0);
        }
        return of(origin, result, rescale);
    }

    public static MeshRotation euler(Vector3fc origin, float x, float y, float z, boolean rescale) {
        return of(origin, new Matrix4f().rotationZYX(z * DEG, y * DEG, x * DEG), rescale);
    }

    private static MeshRotation of(Vector3fc origin, Matrix4f result, boolean rescale) {
        if (rescale && !identity(result)) {
            result.scale(factor(result, 1, 0, 0), factor(result, 0, 1, 0), factor(result, 0, 0, 1));
        }
        return new MeshRotation(new Vector3f(origin).div(16.0F), result);
    }

    private static float factor(Matrix4fc rotation, float x, float y, float z) {
        Vector3f turned = rotation.transformDirection(new Vector3f(x, y, z));
        return 1.0F / Math.max(Math.max(Math.abs(turned.x), Math.abs(turned.y)), Math.abs(turned.z));
    }

    static boolean identity(Matrix4fc matrix) {
        return (matrix.properties() & Matrix4fc.PROPERTY_IDENTITY) != 0 || matrix.equals(new Matrix4f());
    }
}
