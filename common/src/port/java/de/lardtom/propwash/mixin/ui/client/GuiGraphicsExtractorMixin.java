package de.lardtom.propwash.mixin.ui.client;

import de.lardtom.propwash.ui.client.theme.ScreenTooltipPositioner;
import de.lardtom.propwash.ui.client.theme.ThemedScreen;
import de.lardtom.propwash.ui.client.theme.TooltipScroll;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.List;

@Mixin(GuiGraphics.class)
public abstract class GuiGraphicsExtractorMixin {
    @Shadow
    public abstract int guiHeight();

    @ModifyVariable(method = "renderTooltipInternal", at = @At("HEAD"), argsOnly = true)
    private ClientTooltipPositioner propwash$keepTooltipOnScreen(ClientTooltipPositioner positioner) {
        return ThemedScreen.active() ? ScreenTooltipPositioner.of(positioner) : positioner;
    }

    @ModifyVariable(method = "renderTooltipInternal", at = @At("HEAD"), argsOnly = true)
    private List<ClientTooltipComponent> propwash$scrollTallTooltip(List<ClientTooltipComponent> lines) {
        return ThemedScreen.active() ? TooltipScroll.window(Minecraft.getInstance().font, lines, this.guiHeight()) : lines;
    }
}
