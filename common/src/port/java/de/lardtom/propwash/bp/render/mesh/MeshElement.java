package de.lardtom.propwash.bp.render.mesh;

import org.jspecify.annotations.Nullable;
import org.joml.Vector3fc;

import java.util.Map;

public record MeshElement(String name, Vector3fc from, Vector3fc to, Map<MeshDir, MeshFace> faces, @Nullable MeshRotation rotation,
                          int lightEmission, boolean shade) {
}
