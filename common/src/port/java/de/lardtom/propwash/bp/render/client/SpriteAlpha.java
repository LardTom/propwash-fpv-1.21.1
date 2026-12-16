package de.lardtom.propwash.bp.render.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class SpriteAlpha {
    public enum Transparency {
        NONE,
        CUTOUT,
        TRANSLUCENT
    }

    private record Pixels(int width, int height, byte[] alpha) {
    }

    private static final Pixels EMPTY = new Pixels(0, 0, new byte[0]);
    private static final Map<String, Pixels> CACHE = new ConcurrentHashMap<>();

    private SpriteAlpha() {
    }

    public static void clear() {
        CACHE.clear();
    }

    public static Transparency of(String sprite, float u0, float v0, float u1, float v1) {
        Pixels pixels = CACHE.computeIfAbsent(sprite, SpriteAlpha::load);
        if (pixels.width == 0) {
            return Transparency.NONE;
        }
        int x0 = clamp((int) Math.floor(Math.min(u0, u1) * pixels.width), pixels.width);
        int x1 = clamp((int) Math.ceil(Math.max(u0, u1) * pixels.width), pixels.width);
        int y0 = clamp((int) Math.floor(Math.min(v0, v1) * pixels.height), pixels.height);
        int y1 = clamp((int) Math.ceil(Math.max(v0, v1) * pixels.height), pixels.height);
        if (x1 == x0) {
            x1 = Math.min(pixels.width, x0 + 1);
        }
        if (y1 == y0) {
            y1 = Math.min(pixels.height, y0 + 1);
        }
        boolean cutout = false;
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                int a = pixels.alpha[y * pixels.width + x] & 0xFF;
                if (a != 0 && a != 255) {
                    return Transparency.TRANSLUCENT;
                }
                if (a == 0) {
                    cutout = true;
                }
            }
        }
        return cutout ? Transparency.CUTOUT : Transparency.NONE;
    }

    private static int clamp(int value, int size) {
        return Math.max(0, Math.min(size, value));
    }

    private static Pixels load(String sprite) {
        ResourceLocation id = ResourceLocation.parse(sprite);
        ResourceLocation file = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "textures/" + id.getPath() + ".png");
        Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(file);
        if (resource.isEmpty()) {
            return EMPTY;
        }
        try (InputStream in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
            int width = image.getWidth();
            int height = Math.min(image.getHeight(), width);
            if (image.getHeight() % width != 0) {
                height = image.getHeight();
            }
            byte[] alpha = new byte[width * height];
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    alpha[y * width + x] = (byte) (image.getPixelRGBA(x, y) >>> 24);
                }
            }
            return new Pixels(width, height, alpha);
        } catch (IOException e) {
            return EMPTY;
        }
    }
}
