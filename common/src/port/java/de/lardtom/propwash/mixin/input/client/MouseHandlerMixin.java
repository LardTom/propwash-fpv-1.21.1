package de.lardtom.propwash.mixin.input.client;

import de.lardtom.propwash.input.client.MouseCapture;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    @Shadow
    private double xpos;
    @Shadow
    private double ypos;
    @Shadow
    private boolean ignoreFirstMove;

    @Inject(method = "onMove", at = @At("HEAD"))
    private void propwash$mouseMotion(long window, double x, double y, CallbackInfo ci) {
        if (!this.ignoreFirstMove) {
            MouseCapture.INSTANCE.onMotion(window, MouseCapture.now(), (float) (x - this.xpos), (float) (y - this.ypos));
        }
    }

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void propwash$mouseWheel(long window, double xOffset, double yOffset, CallbackInfo ci) {
        if (MouseCapture.INSTANCE.onWheel(window, (float) yOffset)) {
            ci.cancel();
        }
    }
}
