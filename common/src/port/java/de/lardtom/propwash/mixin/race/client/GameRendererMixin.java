package de.lardtom.propwash.mixin.race.client;

import de.lardtom.propwash.race.client.ReplaySession;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = GameRenderer.class, priority = 1100)
public abstract class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true, require = 1)
    private void propwash$replayFov(Camera camera, float partialTick, boolean useFovSetting, CallbackInfoReturnable<Double> cir) {
        if (useFovSetting && ReplaySession.INSTANCE.active()) {
            cir.setReturnValue((double) ReplaySession.INSTANCE.fov(cir.getReturnValue().floatValue()));
        }
    }
}
