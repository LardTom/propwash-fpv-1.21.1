package de.lardtom.propwash.mixin.ui.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.lardtom.propwash.bp.gui.Gfx;
import de.lardtom.propwash.ui.client.OverlayMessageWrap;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public abstract class HudMixin {
    @Shadow
    private int overlayMessageTime;

    @Inject(method = "setOverlayMessage(Lnet/minecraft/network/chat/Component;Z)V", at = @At("TAIL"))
    private void propwash$longOverlayMessagesStayLonger(Component message, boolean animate, CallbackInfo ci) {
        this.overlayMessageTime += OverlayMessageWrap.extraTicks(message);
    }

    @WrapOperation(method = "renderOverlayMessage",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;drawStringWithBackdrop(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIII)I"))
    private int propwash$wrapLongOverlayMessage(GuiGraphics graphics, Font font, Component text, int x, int y, int width, int color,
                                                Operation<Integer> original) {
        Gfx g = Gfx.of(graphics);
        boolean wrapped = OverlayMessageWrap.extract(g, font, text, y, color);
        g.flush();
        return wrapped ? width : original.call(graphics, font, text, x, y, width, color);
    }
}
