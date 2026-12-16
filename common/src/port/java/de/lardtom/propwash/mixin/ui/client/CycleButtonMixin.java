package de.lardtom.propwash.mixin.ui.client;

import de.lardtom.propwash.bp.gui.Gfx;
import de.lardtom.propwash.ui.client.theme.ThemeStats;
import de.lardtom.propwash.ui.client.theme.ThemedScreen;
import de.lardtom.propwash.ui.client.theme.Metrics;
import de.lardtom.propwash.ui.client.theme.ThemedWidgets;
import de.lardtom.propwash.ui.client.theme.WidgetState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.function.Function;

@Mixin(CycleButton.class)
public abstract class CycleButtonMixin<T> extends AbstractButton {
    @Shadow
    @Final
    private Component name;
    @Shadow
    @Final
    private Function<T, Component> valueStringifier;
    @Shadow
    @Final
    private boolean displayOnlyValue;

    protected CycleButtonMixin(int x, int y, int width, int height, Component message) {
        super(x, y, width, height, message);
    }

    @Shadow
    public abstract T getValue();

    @SuppressWarnings("unchecked")
    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float a) {
        if (!ThemedScreen.active()) {
            ThemeStats.vanilla(ThemeStats.Kind.CYCLE);
            super.renderWidget(graphics, mouseX, mouseY, a);
            return;
        }
        T value = this.getValue();
        Font font = Minecraft.getInstance().font;
        WidgetState state = WidgetState.of(this);
        Component valueText = this.valueStringifier.apply(value);
        boolean withLabel = !this.displayOnlyValue && !this.name.getString().isEmpty();
        boolean onOff = value instanceof Boolean && this.valueStringifier.apply((T) Boolean.TRUE) == CommonComponents.OPTION_ON;
        int controlNeed = onOff ? Metrics.TOGGLE_WIDTH + 5 + font.width(ThemedWidgets.onOff((Boolean) value))
                : font.width(valueText) + 2 * Metrics.ARROW_WIDTH + 8;
        int labelWidth = withLabel ? ThemedWidgets.labelWidth(font, this.name, this.getWidth(), controlNeed) : 0;
        Component label = withLabel ? this.name : null;
        Gfx g = Gfx.of(graphics);
        if (onOff) {
            ThemedWidgets.toggle(g, font, this.getX(), this.getY(), this.getWidth(), this.getHeight(), labelWidth, label, (Boolean) value,
                    ThemedWidgets.onOff((Boolean) value), state, false);
        } else {
            ThemedWidgets.cycle(g, font, this.getX(), this.getY(), this.getWidth(), this.getHeight(), labelWidth, label, valueText, state, false);
        }
        g.flush();
        ThemeStats.themed(ThemeStats.Kind.CYCLE);
    }
}
