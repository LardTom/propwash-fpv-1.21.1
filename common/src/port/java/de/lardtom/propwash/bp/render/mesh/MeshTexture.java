package de.lardtom.propwash.bp.render.mesh;

public record MeshTexture(String sprite, boolean forceTranslucent) {
    public static final String MISSING = "minecraft:missingno";

    public boolean missing() {
        return MISSING.equals(this.sprite);
    }
}
