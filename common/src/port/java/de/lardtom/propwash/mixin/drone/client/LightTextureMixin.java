package de.lardtom.propwash.mixin.drone.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.lardtom.propwash.drone.client.FpvView;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LightTexture.class)
public abstract class LightTextureMixin {
    @WrapOperation(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LightTexture;getDarknessGamma(F)F"),
            require = 1)
    private float propwash$pilotDarknessGamma(LightTexture self, float partialTick, Operation<Float> original) {
        return FpvView.active() ? FpvView.pilotDarknessGamma() : original.call(self, partialTick);
    }

    @WrapOperation(method = "updateLightTexture", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/LightTexture;calculateDarknessScale(Lnet/minecraft/world/entity/LivingEntity;FF)F"), require = 1)
    private float propwash$pilotDarknessScale(LightTexture self, LivingEntity entity, float gamma, float partialTick, Operation<Float> original) {
        return FpvView.active() ? FpvView.pilotDarknessScale() : original.call(self, entity, gamma, partialTick);
    }

    @WrapOperation(method = "updateLightTexture", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;hasEffect(Lnet/minecraft/core/Holder;)Z"), require = 1)
    private boolean propwash$ignorePilotVision(LocalPlayer player, Holder<MobEffect> effect, Operation<Boolean> original) {
        return !FpvView.active() && original.call(player, effect);
    }
}
