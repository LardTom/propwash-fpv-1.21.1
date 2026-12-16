package de.lardtom.propwash.mixin.input.client;

import com.mojang.blaze3d.platform.Window;
import de.lardtom.propwash.input.client.TransmitterInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Window.class)
public abstract class WindowMixin {
    @Inject(method = "updateDisplay", at = @At("TAIL"))
    private void propwash$afterPollEvents(CallbackInfo ci) {
        TransmitterInput.INSTANCE.onFrame();
    }
}
