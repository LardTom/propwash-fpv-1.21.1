package de.lardtom.propwash.mixin.preview.client;

import de.lardtom.propwash.preview.PreviewBuild;
import de.lardtom.propwash.preview.client.PreviewMark;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "render(Lnet/minecraft/client/DeltaTracker;Z)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;flush()V", shift = At.Shift.AFTER))
    private void propwash$previewMark(DeltaTracker deltaTracker, boolean renderLevel, CallbackInfo ci) {
        if (PreviewBuild.ENABLED) {
            PreviewMark.draw();
        }
    }
}
