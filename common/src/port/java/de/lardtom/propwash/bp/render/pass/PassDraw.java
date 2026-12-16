package de.lardtom.propwash.bp.render.pass;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

public final class PassDraw {
    private static int colorFramebuffer = -1;
    private static boolean colorChecked;
    private static boolean dirty;

    private PassDraw() {
    }

    public static void quad(ShaderInstance shader, PassTarget target) {
        dirty = true;
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, target.framebuffer());
        GlStateManager._viewport(0, 0, target.width(), target.height());
        GlStateManager._disableBlend();
        GlStateManager._disableDepthTest();
        GlStateManager._depthMask(false);
        GlStateManager._colorMask(true, true, true, true);
        shader.apply();
        BufferBuilder builder = RenderSystem.renderThreadTesselator().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.BLIT_SCREEN);
        builder.addVertex(0.0F, 0.0F, 0.0F);
        builder.addVertex(1.0F, 0.0F, 0.0F);
        builder.addVertex(1.0F, 1.0F, 0.0F);
        builder.addVertex(0.0F, 1.0F, 0.0F);
        BufferUploader.draw(builder.buildOrThrow());
        shader.clear();
    }

    public static void sample(RenderTarget source, boolean linear) {
        source.setFilterMode(linear ? GL11.GL_LINEAR : GL11.GL_NEAREST);
    }

    public static void blit(RenderTarget from, PassTarget to) {
        dirty = true;
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, from.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, to.framebuffer());
        GlStateManager._glBlitFrameBuffer(0, 0, from.width, from.height, 0, 0, to.width(), to.height(), GL11.GL_COLOR_BUFFER_BIT,
                GL11.GL_NEAREST);
    }

    public static void clear(PassTarget target, float red, float green, float blue, float alpha) {
        dirty = true;
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, target.framebuffer());
        GlStateManager._viewport(0, 0, target.width(), target.height());
        GlStateManager._colorMask(true, true, true, true);
        GlStateManager._clearColor(red, green, blue, alpha);
        GlStateManager._clear(GL11.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
    }

    public static void upload(RenderTarget target, NativeImage image) {
        dirty = true;
        GlStateManager._bindTexture(target.getColorTextureId());
        image.upload(0, 0, 0, false);
        GlStateManager._bindTexture(0);
    }

    public static PassTarget colorOnly(RenderTarget target) {
        dirty = true;
        if (colorFramebuffer < 0) {
            colorFramebuffer = GlStateManager.glGenFramebuffers();
        }
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, colorFramebuffer);
        GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, target.getColorTextureId(), 0);
        if (!colorChecked) {
            int status = GlStateManager.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
            if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
                throw new IllegalStateException("Framebuffer nur mit Farbe unvollständig (Status " + status + ")");
            }
            colorChecked = true;
        }
        return new PassTarget(colorFramebuffer, target.width, target.height);
    }

    public static TextureTarget target(int width, int height) {
        dirty = true;
        return new TextureTarget(width, height, false, Minecraft.ON_OSX);
    }

    public static void resize(RenderTarget target, int width, int height) {
        dirty = true;
        target.resize(width, height, Minecraft.ON_OSX);
    }

    public static void destroy(RenderTarget target) {
        dirty = true;
        target.destroyBuffers();
    }

    static void touch() {
        dirty = true;
    }

    public static void finish(RenderTarget main, int filter) {
        if (!dirty) {
            return;
        }
        dirty = false;
        main.setFilterMode(filter);
        GlStateManager._depthMask(true);
        GlStateManager._colorMask(true, true, true, true);
        main.bindWrite(true);
    }
}
