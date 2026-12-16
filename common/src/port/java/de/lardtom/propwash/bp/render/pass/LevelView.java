package de.lardtom.propwash.bp.render.pass;

public final class LevelView {
    private static volatile float fov = -1.0F;

    private LevelView() {
    }

    public static void capture(double degrees) {
        fov = (float) degrees;
    }

    public static float fov() {
        return fov;
    }
}
