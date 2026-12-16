package de.lardtom.propwash.mixin.race.client;

import de.lardtom.propwash.race.client.ReplaySession;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Camera.class, priority = 1100)
public abstract class CameraMixin {
    @Shadow
    @Final
    private Quaternionf rotation;

    @Shadow
    @Final
    private Vector3f forwards;

    @Shadow
    @Final
    private Vector3f up;

    @Shadow
    @Final
    private Vector3f left;

    @Shadow
    private float xRot;

    @Shadow
    private float yRot;

    @Shadow
    private boolean detached;

    @Unique
    private final Vector3d propwash$replayPosition = new Vector3d();

    @Unique
    private final Quaternionf propwash$replayRotation = new Quaternionf();

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Inject(method = "setup", at = @At("TAIL"), require = 1)
    private void propwash$replayPose(BlockGetter level, Entity entity, boolean detached, boolean mirrored, float partialTick, CallbackInfo ci) {
        if (!ReplaySession.INSTANCE.cameraPose(this.propwash$replayPosition, this.propwash$replayRotation)) {
            return;
        }
        this.setPosition(new Vec3(this.propwash$replayPosition.x, this.propwash$replayPosition.y, this.propwash$replayPosition.z));
        this.rotation.set(this.propwash$replayRotation);
        this.forwards.set(0.0F, 0.0F, -1.0F).rotate(this.rotation);
        this.up.set(0.0F, 1.0F, 0.0F).rotate(this.rotation);
        this.left.set(-1.0F, 0.0F, 0.0F).rotate(this.rotation);
        float horizontal = (float) Math.sqrt(this.forwards.x * this.forwards.x + this.forwards.z * this.forwards.z);
        this.yRot = (float) Math.toDegrees(Math.atan2(-this.forwards.x, this.forwards.z));
        this.xRot = (float) Math.toDegrees(-Math.atan2(this.forwards.y, horizontal));
        this.detached = false;
    }
}
