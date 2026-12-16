package de.lardtom.propwash.mixin.drone.client;

import com.llamalad7.mixinextras.sugar.Local;
import de.lardtom.propwash.drone.client.PilotHeads;
import de.lardtom.propwash.drone.client.RemoteHoldPose;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
    @ModifyVariable(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"), ordinal = 4, argsOnly = true,
            require = 1)
    private float propwash$pilotHeadPitch(float headPitch, @Local(argsOnly = true) LivingEntity entity) {
        return PilotHeads.headPitch(entity, headPitch, LivingEntityRenderer.isEntityUpsideDown(entity));
    }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"), require = 1)
    private void propwash$holdRemote(LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
                                     float headPitch, CallbackInfo ci) {
        RemoteHoldPose.apply((HumanoidModel<?>) (Object) this, entity, ageInTicks);
    }
}
