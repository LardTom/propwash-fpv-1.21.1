package de.lardtom.propwash.mixin.ui.client;

import de.lardtom.propwash.bp.shim.input.Inputs;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerPressMixin {
    @Inject(method = "onPress", at = @At("HEAD"), require = 1)
    private void propwash$recordPress(long window, int button, int action, int modifiers, CallbackInfo ci) {
        if (action == 1) {
            Inputs.physicalPress(button, modifiers);
        }
    }
}
