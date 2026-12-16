package de.lardtom.camdrones.client.record.model;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class CameraAngles {
    private CameraAngles() {
    }

    public static Quaternionf frame(double forwardX, double forwardY, double forwardZ, double upX, double upY, double upZ, Quaternionf dest) {
        Vector3f forward = new Vector3f((float) forwardX, (float) forwardY, (float) forwardZ);
        Vector3f up = new Vector3f((float) upX, (float) upY, (float) upZ);
        if (!(forward.lengthSquared() > 1.0E-8F) || !Float.isFinite(forward.lengthSquared())) {
            return dest.identity();
        }
        forward.normalize();
        Vector3f right = new Vector3f(forward).cross(up);
        if (!(right.lengthSquared() > 1.0E-8F) || !Float.isFinite(right.lengthSquared())) {
            right.set(forward).cross(Math.abs(forward.y) < 0.9F ? new Vector3f(0.0F, 1.0F, 0.0F) : new Vector3f(1.0F, 0.0F, 0.0F));
        }
        right.normalize();
        Vector3f trueUp = new Vector3f(right).cross(forward).normalize();
        Matrix3f basis = new Matrix3f(right.x, right.y, right.z, trueUp.x, trueUp.y, trueUp.z, -forward.x, -forward.y, -forward.z);
        return dest.setFromNormalized(basis).normalize();
    }
}
