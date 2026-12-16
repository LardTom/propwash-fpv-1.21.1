package de.lardtom.propwash.bp.render.mesh;

import org.joml.Vector3f;
import org.joml.Vector3fc;

public record MeshTransform(Vector3fc rotation, Vector3fc translation, Vector3fc scale) {
    public static final MeshTransform NONE = new MeshTransform(new Vector3f(), new Vector3f(), new Vector3f(1.0F, 1.0F, 1.0F));
}
