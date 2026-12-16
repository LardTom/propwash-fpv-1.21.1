package de.lardtom.propwash.guide.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.render.gui.GuiModels;
import de.lardtom.propwash.bp.render.gui.PipRenderer;
import de.lardtom.propwash.bp.render.submit.ImmediateCollector;
import de.lardtom.propwash.guide.scene.SceneProjection;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;

public final class SceneRenderer extends PipRenderer<SceneRenderState> {
    public static final SceneRenderer INSTANCE = new SceneRenderer();
    public static final float DEPTH_RANGE = 40000.0F;
    private static long renderedFrames;
    private static long failedDrawables;
    private static boolean warned;

    private SceneRenderer() {
    }

    public static long renderedFrames() {
        return renderedFrames;
    }

    public static long failedDrawables() {
        return failedDrawables;
    }

    @Override
    protected void renderToTexture(SceneRenderState state, PoseStack poseStack, MultiBufferSource buffers) {
        GuiModels.entityLighting();
        Matrix4f base = poseStack.last().pose();
        float width = base.m30() * 2.0F;
        float height = base.m31() * 2.0F;
        if (width > 0.0F && height > 0.0F) {
            RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0.0F, width, height, 0.0F, -DEPTH_RANGE, DEPTH_RANGE), VertexSorting.ORTHOGRAPHIC_Z);
        }
        SceneFrame frame = state.frame();
        float pixelScale = width / Math.max(1, state.x1() - state.x0());
        poseStack.setIdentity();
        frame.projection().applyRaster(state.x0(), state.y0(), pixelScale, new PoseTransform(poseStack));
        PoseStack.Pose scene = poseStack.last();
        frame.markRendered(scene.pose(), state.x0(), state.y0(), pixelScale, width, height);
        ImmediateCollector collector = new ImmediateCollector(buffers);
        for (SceneFrame.Drawable drawable : frame.drawables()) {
            PoseStack local = new PoseStack();
            local.last().pose().set(scene.pose());
            local.last().normal().set(scene.normal());
            try {
                drawable.submit(local, collector);
            } catch (RuntimeException e) {
                failedDrawables++;
                if (!warned) {
                    warned = true;
                    Constants.LOG.error("Flugschule: Szenen-Element konnte nicht gezeichnet werden", e);
                }
            }
        }
        renderedFrames++;
    }

    @Override
    protected float translateY(int height, int guiScale) {
        return height / 2.0F;
    }

    private record PoseTransform(PoseStack poseStack) implements SceneProjection.Transform {
        @Override
        public void translate(float x, float y, float z) {
            this.poseStack.translate(x, y, z);
        }

        @Override
        public void scale(float x, float y, float z) {
            this.poseStack.scale(x, y, z);
        }

        @Override
        public void rotate(Quaternionfc rotation) {
            this.poseStack.mulPose(new Quaternionf(rotation));
        }
    }
}
