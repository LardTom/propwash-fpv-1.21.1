package de.lardtom.propwash.mixin.video.client;

import de.lardtom.propwash.video.client.VideoState;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;updateDisplay()V", shift = At.Shift.AFTER),
            require = 1)
    private void propwash$presented(boolean renderLevel, CallbackInfo ci) {
        VideoState.INSTANCE.presented(Util.getNanos());
    }
}
