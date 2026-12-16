package de.lardtom.propwash.drone.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import de.lardtom.propwash.bp.render.submit.Model;
import de.lardtom.propwash.bp.render.submit.OrderedSubmitNodeCollector;
import de.lardtom.propwash.bp.render.submit.SubmitNodeCollector;
import de.lardtom.propwash.bp.render.submit.MovingBlockRenderState;
import de.lardtom.propwash.bp.render.submit.BlockStateModelPart;
import de.lardtom.propwash.bp.render.submit.EntityRenderState;
import de.lardtom.propwash.bp.render.submit.ModelFeatureRenderer;
import de.lardtom.propwash.bp.render.submit.DrawableGizmoPrimitives;
import de.lardtom.propwash.bp.render.submit.ItemStackRenderState;
import net.minecraft.client.renderer.RenderType;
import de.lardtom.propwash.bp.render.submit.CameraRenderState;
import de.lardtom.propwash.bp.render.submit.QuadParticleRenderState;
import de.lardtom.propwash.bp.render.submit.UvMapping;
import de.lardtom.propwash.bp.render.submit.ItemQuads;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

final class QuadCapture implements SubmitNodeCollector {
    private final List<Layer> layers = new ArrayList<>();
    private boolean special;

    static Result of(ItemStackRenderState item) {
        QuadCapture capture = new QuadCapture();
        item.submit(new PoseStack(), capture, 0, 0, 0);
        return new Result(List.copyOf(capture.layers), capture.special);
    }

    @Override
    public OrderedSubmitNodeCollector order(int order) {
        return this;
    }

    @Override
    public void submitShadow(PoseStack poseStack, float radius, List<EntityRenderState.ShadowPiece> pieces) {
    }

    @Override
    public void submitNameTag(PoseStack poseStack, @Nullable Vec3 nameTagAttachment, int offset, Component name, boolean seeThrough, int lightCoords,
                              CameraRenderState camera) {
    }

    @Override
    public void submitText(PoseStack poseStack, float x, float y, FormattedCharSequence string, boolean dropShadow, Font.DisplayMode displayMode,
                           int lightCoords, int color, int backgroundColor, int outlineColor) {
    }

    @Override
    public void submitTextBackground(PoseStack poseStack, float x0, float y0, float x1, float y1, int color, Font.DisplayMode displayMode,
                                     int lightCoords) {
    }

    @Override
    public void submitFlame(PoseStack poseStack, EntityRenderState renderState, Quaternionf rotation) {
    }

    @Override
    public void submitLeash(PoseStack poseStack, EntityRenderState.LeashState leashState) {
    }

    @Override
    public <S> void submitModel(Model<? super S> model, S state, PoseStack poseStack, RenderType renderType, int lightCoords, int overlayCoords,
                                int tintedColor, @Nullable UvMapping uvMapping, int outlineColor) {
        this.special = true;
    }

    @Override
    public <S> void submitCrumblingOverlay(Model<? super S> model, S state, PoseStack poseStack, RenderType renderType, int lightCoords,
                                           int overlayCoords, int tintedColor, ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
    }

    @Override
    public void submitMovingBlock(PoseStack poseStack, MovingBlockRenderState movingBlockRenderState, int outlineColor) {
    }

    @Override
    public void submitBlockModel(PoseStack poseStack, RenderType renderType, List<BlockStateModelPart> parts, int[] tintLayers, int lightCoords,
                                 int overlayCoords, int outlineColor) {
        this.special = true;
    }

    @Override
    public void submitBreakingBlockModel(PoseStack poseStack, List<BlockStateModelPart> parts, int progress, boolean isBlockTranslucent) {
    }

    @Override
    public void submitShapeOutline(PoseStack poseStack, VoxelShape shape, RenderType renderType, int color, float width, boolean afterTerrain) {
    }

    @Override
    public void submitItem(PoseStack poseStack, ItemDisplayContext displayContext, int lightCoords, int overlayCoords, int outlineColor,
                           int[] tintLayers, ItemQuads quads, ItemStackRenderState.FoilType foilType) {
        this.layers.add(new Layer(new Matrix4f(poseStack.last().pose()), quads, tintLayers.clone()));
    }

    @Override
    public void submitCustomGeometry(PoseStack poseStack, RenderType renderType, SubmitNodeCollector.CustomGeometryRenderer customGeometryRenderer) {
        this.special = true;
    }

    @Override
    public void submitQuadParticleGroup(QuadParticleRenderState particles) {
    }

    @Override
    public void submitGizmoPrimitives(DrawableGizmoPrimitives.Group group, CameraRenderState camera, boolean onTop) {
    }

    record Layer(Matrix4f pose, ItemQuads quads, int[] tints) {
    }

    record Result(List<Layer> layers, boolean special) {
    }
}
