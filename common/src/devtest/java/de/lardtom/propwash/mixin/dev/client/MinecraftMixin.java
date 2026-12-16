package de.lardtom.propwash.mixin.dev.client;

import de.lardtom.propwash.dev.client.PreviewWindow;
import de.lardtom.propwash.dev.client.TestWindow;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Shadow
    private boolean windowActive;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void propwash$activeFromStart(CallbackInfo ci) {
        if (TestWindow.requested()) {
            this.windowActive = true;
            TestWindow.activeForced();
        }
    }

    @Inject(method = "setWindowActive", at = @At("HEAD"), cancellable = true)
    private void propwash$ignoreSystemFocus(boolean active, CallbackInfo ci) {
        if (TestWindow.requested()) {
            this.windowActive = true;
            ci.cancel();
        }
    }

    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;blitToScreen(II)V", shift = At.Shift.AFTER))
    private void propwash$afterBlit(boolean renderLevel, CallbackInfo ci) {
        PreviewWindow.afterBlit();
    }
}
