package de.lardtom.propwash.video.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.gui.Gfx;
import de.lardtom.propwash.bp.shim.data.ARGB;
import de.lardtom.propwash.video.HeadlightMath;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

public final class HeadlightOverlay {
    static final ResourceLocation CONE_TEXTURE = Constants.id("video/headlight_cone");
    static final int CONE_SIZE = 256;

    private static boolean textureReady;
    private static boolean textureFailed;
    private static long framesDrawn;

    private HeadlightOverlay() {
    }

    public static long framesDrawn() {
        return framesDrawn;
    }

    static boolean available() {
        return ensureTexture();
    }

    static void extract(Gfx graphics, int width, int height) {
        Headlight light = Headlight.INSTANCE;
        if (!light.usesOverlay() || !available()) {
            return;
        }
        double radius = HeadlightMath.overlayRadius(VideoState.INSTANCE.displayFov(), height * 0.5);
        int size = (int) Math.round(Math.max(8.0, radius * 2.0 / 0.82));
        int x = Math.round(width * 0.5F - size * 0.5F);
        int y = Math.round(height * 0.5F - size * 0.5F);
        float layer = (float) HeadlightMath.overlayLayerGain(light.gain());
        if (layer > 0.0F) {
            int boost = tint(light, layer);
            graphics.submitShape(g -> {
                for (int i = 0; i < HeadlightMath.OVERLAY_LAYERS; i++) {
                    cone(g, true, x, y, size, boost);
                }
            });
        }
        float lift = (float) (HeadlightMath.OVERLAY_LIFT * light.gain() / HeadlightMath.GAIN);
        if (lift > 0.002F) {
            int color = tint(light, lift);
            graphics.submitShape(g -> cone(g, false, x, y, size, color));
        }
        framesDrawn++;
    }

    private static void cone(GuiGraphics g, boolean boost, int x, int y, int size, int color) {
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        if (boost) {
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.DST_COLOR, GlStateManager.DestFactor.ONE, GlStateManager.SourceFactor.ZERO,
                    GlStateManager.DestFactor.ONE);
        } else {
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE, GlStateManager.SourceFactor.ZERO,
                    GlStateManager.DestFactor.ONE);
        }
        g.setColor(ARGB.red(color) / 255.0F, ARGB.green(color) / 255.0F, ARGB.blue(color) / 255.0F, 1.0F);
        try {
            g.blit(CONE_TEXTURE, x, y, size, size, 0.0F, 0.0F, CONE_SIZE, CONE_SIZE, CONE_SIZE, CONE_SIZE);
        } finally {
            g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
        }
    }

    private static int tint(Headlight light, float amount) {
        float a = Math.max(0.0F, Math.min(1.0F, amount));
        double[] warm = HeadlightMath.warmTint(1.0);
        return ARGB.color(255, channel((float) (light.red() * warm[0] * a)), channel((float) (light.green() * warm[1] * a)),
                channel((float) (light.blue() * warm[2] * a)));
    }

    private static int channel(float value) {
        return Math.round(Math.max(0.0F, Math.min(1.0F, value)) * 255.0F);
    }

    static boolean ensureTexture() {
        if (textureReady) {
            return true;
        }
        if (textureFailed) {
            return false;
        }
        try {
            DynamicTexture texture = new DynamicTexture(CONE_SIZE, CONE_SIZE, false);
            NativeImage pixels = texture.getPixels();
            double center = (CONE_SIZE - 1) * 0.5;
            double inner = Math.tan(Math.toRadians(HeadlightMath.CONE_INNER_DEG)) / Math.tan(Math.toRadians(HeadlightMath.CONE_OUTER_DEG));
            for (int py = 0; py < CONE_SIZE; py++) {
                for (int px = 0; px < CONE_SIZE; px++) {
                    double dx = (px - center) / (CONE_SIZE * 0.5 * 0.82);
                    double dy = (py - center) / (CONE_SIZE * 0.5 * 0.82);
                    double r = Math.sqrt(dx * dx + dy * dy);
                    double core = Math.pow(1.0 - HeadlightMath.smoothstep(inner, 1.0, r), HeadlightMath.CONE_EDGE_POWER);
                    double hot = 1.0 - HeadlightMath.smoothstep(0.0, inner, r);
                    core = core * (1.0 + HeadlightMath.HOTSPOT_BOOST * hot) / (1.0 + HeadlightMath.HOTSPOT_BOOST);
                    double spill = HeadlightMath.SPILL * (1.0 - HeadlightMath.smoothstep(1.0, 1.22, r));
                    double value = Math.max(0.0, Math.min(1.0, HeadlightMath.SPILL + (1.0 - HeadlightMath.SPILL) * core));
                    value = r > 1.0 ? spill : value;
                    int level = (int) Math.round(value * 255.0);
                    pixels.setPixelRGBA(px, py, ARGB.toABGR(ARGB.color(level > 0 ? 255 : 0, level, level, level)));
                }
            }
            texture.upload();
            Minecraft.getInstance().getTextureManager().register(CONE_TEXTURE, texture);
            textureReady = true;
        } catch (RuntimeException exception) {
            textureFailed = true;
            Constants.LOG.warn("FPV-Scheinwerfer: Kegeltextur für das Overlay nicht anlegbar ({})", exception.toString());
        }
        return textureReady;
    }
}
