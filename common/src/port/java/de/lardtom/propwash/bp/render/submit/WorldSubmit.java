package de.lardtom.propwash.bp.render.submit;

import com.mojang.blaze3d.vertex.PoseStack;
import de.lardtom.propwash.core.client.ClientBus;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;

public final class WorldSubmit {
    private WorldSubmit() {
    }

    @FunctionalInterface
    public interface Submitter {
        void submit(SubmitNodeCollector collector, PoseStack poseStack, LevelRenderState levelState);
    }

    public static ClientBus.WorldGeometryListener of(Submitter submitter) {
        return (poseStack, buffers, camera, deltaTracker) -> submitter.submit(new ImmediateCollector(buffers), poseStack, state(camera, deltaTracker));
    }

    public static LevelRenderState state(Camera camera, DeltaTracker deltaTracker) {
        LevelRenderState state = new LevelRenderState();
        state.cameraRenderState.pos = camera.getPosition();
        state.cameraRenderState.blockPos = camera.getBlockPosition();
        state.cameraRenderState.initialized = camera.isInitialized();
        state.cameraRenderState.isFirstPerson = !camera.isDetached();
        state.cameraRenderState.orientation.set(camera.rotation());
        state.cameraRenderState.cameraEntityPartialTicks = deltaTracker.getGameTimeDeltaPartialTick(false);
        return state;
    }
}
