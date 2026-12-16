package de.lardtom.propwash.mixin.dev.client;

import com.mojang.blaze3d.platform.InputConstants;
import de.lardtom.propwash.dev.client.TestWindow;
import org.lwjgl.glfw.GLFWCursorPosCallbackI;
import org.lwjgl.glfw.GLFWDropCallbackI;
import org.lwjgl.glfw.GLFWMouseButtonCallbackI;
import org.lwjgl.glfw.GLFWScrollCallbackI;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InputConstants.class)
public abstract class InputConstantsMixin {
    @Inject(method = "setupMouseCallbacks", at = @At("HEAD"), cancellable = true)
    private static void propwash$detachSystemMouse(long window, GLFWCursorPosCallbackI move, GLFWMouseButtonCallbackI press,
                                                   GLFWScrollCallbackI scroll, GLFWDropCallbackI drop, CallbackInfo ci) {
        if (TestWindow.requested()) {
            TestWindow.mouseDetached();
            ci.cancel();
        }
    }

    @Inject(method = "grabOrReleaseMouse", at = @At("HEAD"), cancellable = true)
    private static void propwash$keepSystemCursor(long window, int mode, double x, double y, CallbackInfo ci) {
        if (TestWindow.requested()) {
            TestWindow.cursorMode(mode);
            ci.cancel();
        }
    }
}
