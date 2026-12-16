package de.lardtom.propwash.mixin.dev.client;

import com.mojang.blaze3d.platform.GLX;
import de.lardtom.propwash.dev.client.TestWindow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.LongSupplier;

@Mixin(GLX.class)
public abstract class GlxMixin {
    @Inject(method = "_initGlfw", at = @At("HEAD"), remap = false)
    private static void propwash$backgroundWindow(CallbackInfoReturnable<LongSupplier> cir) {
        TestWindow.beforeGlfwInit();
    }
}
