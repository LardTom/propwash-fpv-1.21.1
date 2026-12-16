package de.lardtom.propwash.bp.render.submit;

import net.minecraft.client.Camera;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

public class CameraRenderState {
    public BlockPos blockPos = BlockPos.ZERO;
    public Vec3 pos = new Vec3(0.0, 0.0, 0.0);
    public float xRot;
    public float yRot;
    public boolean initialized;
    public boolean isPanoramicMode;
    public boolean isFirstPerson;
    public Quaternionf orientation = new Quaternionf();
    public float cameraEntityPartialTicks;
    public float hudFov;
    public float depthFar;
    public Matrix4f projectionMatrix = new Matrix4f();
    public Matrix4f viewRotationMatrix = new Matrix4f();

    public CameraRenderState set(Camera camera, Matrix4f projection, float partialTick) {
        this.blockPos = camera.getBlockPosition();
        this.pos = camera.getPosition();
        this.xRot = camera.getXRot();
        this.yRot = camera.getYRot();
        this.initialized = camera.isInitialized();
        this.isFirstPerson = !camera.isDetached();
        this.orientation.set(camera.rotation());
        this.cameraEntityPartialTicks = partialTick;
        this.projectionMatrix.set(projection);
        this.viewRotationMatrix.rotation(new Quaternionf(camera.rotation()).conjugate());
        return this;
    }
}
