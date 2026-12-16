package de.lardtom.propwash.bp.render.mesh;

import org.jspecify.annotations.Nullable;

public record MeshFace(@Nullable MeshDir cull, int tintIndex, String texture, float @Nullable [] uv, int rotation) {
    public float u(int vertex) {
        int index = (vertex + this.rotation) % 4;
        return (index != 0 && index != 1 ? this.uv[2] : this.uv[0]) / 16.0F;
    }

    public float v(int vertex) {
        int index = (vertex + this.rotation) % 4;
        return (index != 0 && index != 3 ? this.uv[3] : this.uv[1]) / 16.0F;
    }
}
