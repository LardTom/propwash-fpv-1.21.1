package de.lardtom.propwash.mixin.ui.client;

import de.lardtom.propwash.bp.gui.Gfx;
import de.lardtom.propwash.ui.client.theme.ThemeDraw;
import de.lardtom.propwash.ui.client.theme.ThemeStats;
import de.lardtom.propwash.ui.client.theme.ThemedScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TooltipRenderUtil.class)
public abstract class TooltipRenderUtilMixin {
    @Inject(method = "renderTooltipBackground", at = @At("HEAD"), cancellable = true)
    private static void propwash$themedTooltip(GuiGraphics graphics, int x, int y, int w, int h, int z, CallbackInfo ci) {
        ThemeStats.tooltip(x, y, w, h);
        if (!ThemedScreen.active()) {
            ThemeStats.vanilla(ThemeStats.Kind.TOOLTIP);
            return;
        }
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, z);
        Gfx g = Gfx.of(graphics);
        ThemeDraw.tooltipFrame(g, Math.max(x - 4, 0), Math.max(y - 4, 0), Math.min(x + w + 4, g.guiWidth()), Math.min(y + h + 4, g.guiHeight()));
        g.flush();
        graphics.pose().popPose();
        ThemeStats.themed(ThemeStats.Kind.TOOLTIP);
        ci.cancel();
    }
}
