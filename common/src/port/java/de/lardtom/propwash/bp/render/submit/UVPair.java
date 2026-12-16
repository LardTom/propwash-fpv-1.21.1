package de.lardtom.propwash.bp.render.submit;

public record UVPair(float u, float v) {
    public static long pack(float u, float v) {
        return (long) Float.floatToRawIntBits(u) << 32 | Float.floatToRawIntBits(v) & 0xFFFFFFFFL;
    }

    public static float unpackU(long packed) {
        return Float.intBitsToFloat((int) (packed >> 32));
    }

    public static float unpackV(long packed) {
        return Float.intBitsToFloat((int) packed);
    }
}
