package de.lardtom.propwash.drone.client.render;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.render.submit.CameraRenderState;
import de.lardtom.propwash.bp.render.submit.ImmediateCollector;
import de.lardtom.propwash.compat.iris.client.IrisCompat;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;

public final class FpvPropPass {
    private static final Matrix4f LEVEL_PROJECTION = new Matrix4f();
    private static final CameraRenderState CAMERA = new CameraRenderState();
    private static boolean projectionCaptured;
    private static @Nullable DroneRenderState pending;
    private static boolean disabled;
    private static boolean forceWorld;
    private static boolean warned;
    private static int deferred;
    private static int passes;

    private FpvPropPass() {
    }

    public static boolean take(DroneRenderState state) {
        if (disabled || forceWorld || state.fpvGeometry == null && !state.accessoryDisplay.atLens() || IrisCompat.renderingShadowPass()
                || IrisCompat.shaderPackActive(Util.getNanos())) {
            return false;
        }
        pending = state;
        deferred++;
        return true;
    }

    public static void captureProjection(Matrix4fc matrix) {
        LEVEL_PROJECTION.set(matrix);
        projectionCaptured = LEVEL_PROJECTION.isFinite();
    }

    public static boolean projectionCaptured() {
        return projectionCaptured;
    }

    public static void render(Camera camera, float partialTick) {
        DroneRenderState state = pending;
        pending = null;
        boolean captured = projectionCaptured;
        projectionCaptured = false;
        if (state == null || camera == null || !camera.isInitialized()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        Matrix4f previous = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting previousSorting = RenderSystem.getVertexSorting();
        Matrix4f projection = new Matrix4f(captured ? LEVEL_PROJECTION : previous);
        CAMERA.set(camera, projection, partialTick);
        Matrix4fStack modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix();
        modelView.mul(CAMERA.viewRotationMatrix);
        RenderSystem.applyModelViewMatrix();
        try {
            RenderSystem.setProjectionMatrix(projection, VertexSorting.DISTANCE_TO_ORIGIN);
            minecraft.getMainRenderTarget().bindWrite(false);
            Lighting.setupLevel();
            MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
            ImmediateCollector collector = new ImmediateCollector(buffers);
            PoseStack poseStack = new PoseStack();
            FpvProps.submitAtCamera(state, poseStack, collector, CAMERA);
            state.accessoryDisplay.submitAtCamera(state, poseStack, collector, CAMERA);
            buffers.endBatch();
            passes++;
        } catch (RuntimeException e) {
            disabled = true;
            if (!warned) {
                warned = true;
                Constants.LOG.warn("FPV-Props: eigener Durchgang fehlgeschlagen, zurück zum Zeichnen mit der Welt", e);
            }
        } finally {
            modelView.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(previous, previousSorting);
        }
    }

    public static void clear() {
        pending = null;
    }

    public static void forceWorld(boolean force) {
        forceWorld = force;
    }

    public static boolean forcedWorld() {
        return forceWorld;
    }

    public static int deferred() {
        return deferred;
    }

    public static int passes() {
        return passes;
    }

    public static boolean disabled() {
        return disabled;
    }
}
