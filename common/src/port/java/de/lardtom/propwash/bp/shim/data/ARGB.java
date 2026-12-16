package de.lardtom.propwash.bp.shim.data;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class ARGB {
    private ARGB() {
    }

    public static int alpha(int color) {
        return color >>> 24;
    }

    public static int red(int color) {
        return color >> 16 & 0xFF;
    }

    public static int green(int color) {
        return color >> 8 & 0xFF;
    }

    public static int blue(int color) {
        return color & 0xFF;
    }

    public static int color(int alpha, int red, int green, int blue) {
        return (alpha & 0xFF) << 24 | (red & 0xFF) << 16 | (green & 0xFF) << 8 | blue & 0xFF;
    }

    public static int color(int red, int green, int blue) {
        return color(255, red, green, blue);
    }

    public static int color(Vec3 color) {
        return color(as8BitChannel((float) color.x()), as8BitChannel((float) color.y()), as8BitChannel((float) color.z()));
    }

    public static int color(int alpha, int rgb) {
        return (alpha & 0xFF) << 24 | rgb & 0xFFFFFF;
    }

    public static int color(float alpha, int rgb) {
        return as8BitChannel(alpha) << 24 | rgb & 0xFFFFFF;
    }

    public static int opaque(int color) {
        return color | 0xFF000000;
    }

    public static int transparent(int color) {
        return color & 0xFFFFFF;
    }

    public static int multiply(int a, int b) {
        return color(alpha(a) * alpha(b) / 255, red(a) * red(b) / 255, green(a) * green(b) / 255, blue(a) * blue(b) / 255);
    }

    public static int multiplyAlpha(int color, float factor) {
        return color(Mth.clamp((int) (alpha(color) * factor), 0, 255), color);
    }

    public static int scaleRGB(int color, float factor) {
        return color(alpha(color), clampChannel(red(color) * factor), clampChannel(green(color) * factor), clampChannel(blue(color) * factor));
    }

    public static int lerp(float delta, int from, int to) {
        return color(Mth.lerpInt(delta, alpha(from), alpha(to)), Mth.lerpInt(delta, red(from), red(to)),
                Mth.lerpInt(delta, green(from), green(to)), Mth.lerpInt(delta, blue(from), blue(to)));
    }

    public static int srgbLerp(float delta, int from, int to) {
        return color(Mth.lerpInt(delta, alpha(from), alpha(to)), srgbChannel(delta, red(from), red(to)),
                srgbChannel(delta, green(from), green(to)), srgbChannel(delta, blue(from), blue(to)));
    }

    public static int colorFromFloat(float alpha, float red, float green, float blue) {
        return color(as8BitChannel(alpha), as8BitChannel(red), as8BitChannel(green), as8BitChannel(blue));
    }

    public static int white(float alpha) {
        return color(as8BitChannel(alpha), 0xFFFFFF);
    }

    public static int toABGR(int color) {
        return color & 0xFF00FF00 | (color & 0xFF0000) >> 16 | (color & 0xFF) << 16;
    }

    public static int fromABGR(int color) {
        return toABGR(color);
    }

    public static float alphaFloat(int color) {
        return alpha(color) / 255.0F;
    }

    public static float redFloat(int color) {
        return red(color) / 255.0F;
    }

    public static float greenFloat(int color) {
        return green(color) / 255.0F;
    }

    public static float blueFloat(int color) {
        return blue(color) / 255.0F;
    }

    public static int as8BitChannel(float value) {
        return Mth.floor(value * 255.0F);
    }

    private static int clampChannel(float value) {
        return Mth.clamp((int) value, 0, 255);
    }

    private static int srgbChannel(float delta, int from, int to) {
        float a = toLinear(from / 255.0F);
        float b = toLinear(to / 255.0F);
        return Mth.clamp(Math.round(toSrgb(Mth.lerp(delta, a, b)) * 255.0F), 0, 255);
    }

    private static float toLinear(float value) {
        return value <= 0.04045F ? value / 12.92F : (float) Math.pow((value + 0.055F) / 1.055F, 2.4F);
    }

    private static float toSrgb(float value) {
        return value <= 0.0031308F ? value * 12.92F : 1.055F * (float) Math.pow(value, 1.0F / 2.4F) - 0.055F;
    }
}
