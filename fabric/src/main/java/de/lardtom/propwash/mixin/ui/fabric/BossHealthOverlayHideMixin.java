package de.lardtom.propwash.mixin.ui.fabric;

import de.lardtom.propwash.bp.gui.HudLayers;
import de.lardtom.propwash.registry.client.VanillaHudLayer;
import net.minecraft.client.gui.components.BossHealthOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BossHealthOverlay.class)
public abstract class BossHealthOverlayHideMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void propwash$hideBossBar(CallbackInfo ci) {
        if (HudLayers.hidden(VanillaHudLayer.BOSS_BAR)) {
            ci.cancel();
        }
    }
}
