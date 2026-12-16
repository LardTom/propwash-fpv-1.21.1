package de.lardtom.propwash.bp.gui;

import de.lardtom.propwash.mixin.ui.client.GuiGraphicsInvoker;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;

import java.util.List;

public final class GuiTooltips {
    private GuiTooltips() {
    }

    public static void render(GuiGraphics graphics, Font font, List<ClientTooltipComponent> lines, int x, int y, ClientTooltipPositioner positioner) {
        if (!lines.isEmpty()) {
            ((GuiGraphicsInvoker) graphics).propwash$renderTooltipInternal(font, lines, x, y, positioner);
        }
    }
}
