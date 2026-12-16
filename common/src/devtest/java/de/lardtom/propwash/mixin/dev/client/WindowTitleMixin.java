package de.lardtom.propwash.mixin.dev.client;

import com.mojang.blaze3d.platform.Window;
import de.lardtom.propwash.dev.client.PreviewWindow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Window.class)
public abstract class WindowTitleMixin {
    @Inject(method = "setTitle", at = @At("HEAD"))
    private void propwash$recordTitle(String title, CallbackInfo ci) {
        PreviewWindow.title(title);
    }
}
