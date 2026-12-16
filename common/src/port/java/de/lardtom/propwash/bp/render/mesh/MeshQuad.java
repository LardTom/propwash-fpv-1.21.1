package de.lardtom.propwash.bp.render.mesh;

import org.jspecify.annotations.Nullable;

public record MeshQuad(float[] positions, float[] uvs, MeshTexture texture, int tintIndex, int lightEmission, MeshDir face,
                       @Nullable MeshDir cull, String element, boolean shade) {
    public float x(int vertex) {
        return this.positions[vertex * 3];
    }

    public float y(int vertex) {
        return this.positions[vertex * 3 + 1];
    }

    public float z(int vertex) {
        return this.positions[vertex * 3 + 2];
    }

    public float u(int vertex) {
        return this.uvs[vertex * 2];
    }

    public float v(int vertex) {
        return this.uvs[vertex * 2 + 1];
    }

    public boolean tinted() {
        return this.tintIndex >= 0;
    }
}
