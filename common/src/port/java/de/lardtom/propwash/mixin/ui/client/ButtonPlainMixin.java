package de.lardtom.propwash.mixin.ui.client;

import de.lardtom.propwash.bp.gui.Gfx;
import de.lardtom.propwash.ui.client.theme.ThemeStats;
import de.lardtom.propwash.ui.client.theme.ThemedScreen;
import de.lardtom.propwash.ui.client.theme.ThemeDraw;
import de.lardtom.propwash.ui.client.theme.ThemedWidgets;
import de.lardtom.propwash.ui.client.theme.WidgetState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Button.class)
public abstract class ButtonPlainMixin extends AbstractButton {
    protected ButtonPlainMixin(int x, int y, int width, int height, Component message) {
        super(x, y, width, height, message);
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float a) {
        boolean plain = ((Object) this).getClass() == Button.class;
        if (!plain || !ThemedScreen.active()) {
            if (plain) {
                ThemeStats.vanilla(ThemeStats.Kind.BUTTON);
            }
            super.renderWidget(graphics, mouseX, mouseY, a);
            return;
        }
        Gfx g = Gfx.of(graphics);
        ThemedWidgets.button(g, Minecraft.getInstance().font, this.getX(), this.getY(), this.getWidth(), this.getHeight(), this.getMessage(),
                ThemeDraw.ButtonStyle.NORMAL, WidgetState.of(this), false);
        g.flush();
        ThemeStats.themed(ThemeStats.Kind.BUTTON);
    }
}
