package de.lardtom.propwash.mixin.video.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import de.lardtom.propwash.drone.client.FpvView;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelRenderer.class)
public abstract class FpvFrustumMixin {
    @ModifyExpressionValue(method = "setupRender", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/SectionOcclusionGraph;consumeFrustumUpdate()Z"), require = 1)
    private boolean propwash$refreshFrustumWhileFlying(boolean original) {
        return original || FpvView.active();
    }
}
