package de.lardtom.propwash.input.client.screen.remote;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.render.gui.GuiModels;
import de.lardtom.propwash.bp.render.gui.PipRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;

public final class RemoteDemoRenderer extends PipRenderer<RemoteDemoRenderState> {
    public static final RemoteDemoRenderer INSTANCE = new RemoteDemoRenderer();
    private static long renderedFrames;
    private static boolean warned;

    private RemoteDemoRenderer() {
    }

    public static long renderedFrames() {
        return renderedFrames;
    }

    @Override
    protected void renderToTexture(RemoteDemoRenderState state, PoseStack poseStack, MultiBufferSource buffers) {
        GuiModels.entityLighting();
        RemoteProjection projection = state.projection();
        poseStack.scale(1.0F, -1.0F, -1.0F);
        poseStack.translate(0.0F, -projection.centerOffset() / 16.0F, 0.0F);
        poseStack.mulPose(Axis.XP.rotationDegrees(projection.tiltDegrees()));
        poseStack.translate(0.5F - projection.pivotX() / 16.0F, 0.5F - RemoteProjection.PIVOT_Y / 16.0F, 0.5F - RemoteProjection.PIVOT_Z / 16.0F);
        try {
            state.item().render(poseStack, buffers, LightTexture.FULL_BRIGHT);
            renderedFrames++;
        } catch (RuntimeException e) {
            if (!warned) {
                warned = true;
                Constants.LOG.error("Funke im Empfänger-Assistenten konnte nicht gezeichnet werden", e);
            }
        }
    }

    @Override
    protected boolean reuse(RemoteDemoRenderState state) {
        return false;
    }

    @Override
    protected float translateY(int height, int guiScale) {
        return height / 2.0F;
    }
}
