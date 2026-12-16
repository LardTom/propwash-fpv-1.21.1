package de.lardtom.propwash.bp.shim.data;

public final class LightCoordsUtil {
    public static final int FULL_BRIGHT = 0xF000F0;
    public static final int FULL_SKY = 0xF00000;
    public static final int FULL_BLOCK = 0xF0;

    private LightCoordsUtil() {
    }

    public static int pack(int block, int sky) {
        return block << 4 | sky << 20;
    }

    public static int block(int packed) {
        return packed >>> 4 & 0xF;
    }

    public static int sky(int packed) {
        return packed >>> 20 & 0xF;
    }
}
