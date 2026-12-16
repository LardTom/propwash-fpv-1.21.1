package de.lardtom.propwash.bp.render.gui;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL11;
import org.lwjgl.system.MemoryStack;

import java.nio.IntBuffer;

public abstract class PipRenderer<S> implements AutoCloseable {
    private @Nullable TextureTarget target;
    private final MultiBufferSource.BufferSource buffers = MultiBufferSource.immediate(new com.mojang.blaze3d.vertex.ByteBufferBuilder(1536));
    private long frames;

    public final void draw(GuiGraphics graphics, int x0, int y0, int x1, int y1, float scale, S state) {
        if (x1 <= x0 || y1 <= y0) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        int guiScale = (int) Math.round(mc.getWindow().getGuiScale());
        int width = (x1 - x0) * guiScale;
        int height = (y1 - y0) * guiScale;
        graphics.flush();
        boolean resize = this.target == null || this.target.width != width || this.target.height != height;
        if (resize || !this.reuse(state)) {
            this.renderOffscreen(width, height, guiScale, scale, state);
        }
        this.blit(graphics, x0, y0, x1, y1);
    }

    private void renderOffscreen(int width, int height, int guiScale, float scale, S state) {
        Minecraft mc = Minecraft.getInstance();
        if (this.target == null) {
            this.target = new TextureTarget(width, height, true, Minecraft.ON_OSX);
        } else if (this.target.width != width || this.target.height != height) {
            this.target.resize(width, height, Minecraft.ON_OSX);
        }
        boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        int[] box = new int[4];
        if (scissor) {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                IntBuffer values = stack.mallocInt(4);
                GL11.glGetIntegerv(GL11.GL_SCISSOR_BOX, values);
                values.get(box);
            }
            RenderSystem.disableScissor();
        }
        Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting sorting = RenderSystem.getVertexSorting();
        this.target.setClearColor(0.0F, 0.0F, 0.0F, 0.0F);
        this.target.clear(Minecraft.ON_OSX);
        this.target.bindWrite(true);
        RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0.0F, width, height, 0.0F, -1000.0F, 1000.0F), VertexSorting.ORTHOGRAPHIC_Z);
        Matrix4fStack modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix();
        modelView.identity();
        RenderSystem.applyModelViewMatrix();
        PoseStack poseStack = new PoseStack();
        poseStack.translate(width / 2.0F, this.translateY(height, guiScale), 0.0F);
        float factor = guiScale * scale;
        poseStack.scale(factor, factor, -factor);
        try {
            this.renderToTexture(state, poseStack, this.buffers);
            this.buffers.endBatch();
            this.frames++;
        } finally {
            modelView.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(projection, sorting);
            mc.getMainRenderTarget().bindWrite(true);
            if (scissor) {
                RenderSystem.enableScissor(box[0], box[1], box[2], box[3]);
            }
        }
    }

    private void blit(GuiGraphics graphics, int x0, int y0, int x1, int y1) {
        if (this.target == null) {
            return;
        }
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, this.target.getColorTextureId());
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        Matrix4f pose = graphics.pose().last().pose();
        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        builder.addVertex(pose, x0, y0, 0.0F).setUv(0.0F, 1.0F);
        builder.addVertex(pose, x0, y1, 0.0F).setUv(0.0F, 0.0F);
        builder.addVertex(pose, x1, y1, 0.0F).setUv(1.0F, 0.0F);
        builder.addVertex(pose, x1, y0, 0.0F).setUv(1.0F, 1.0F);
        BufferUploader.drawWithShader(builder.buildOrThrow());
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    public long frames() {
        return this.frames;
    }

    protected boolean reuse(S state) {
        return false;
    }

    protected float translateY(int height, int guiScale) {
        return height;
    }

    protected abstract void renderToTexture(S state, PoseStack poseStack, MultiBufferSource buffers);

    @Override
    public void close() {
        if (this.target != null) {
            this.target.destroyBuffers();
            this.target = null;
        }
    }
}
