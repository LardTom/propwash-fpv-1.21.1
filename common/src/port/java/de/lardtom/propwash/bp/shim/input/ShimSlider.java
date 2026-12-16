package de.lardtom.propwash.bp.shim.input;

import de.lardtom.propwash.bp.gui.Gfx;
import de.lardtom.propwash.mixin.ui.client.AbstractSliderButtonAccessor;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

public abstract class ShimSlider extends AbstractSliderButton {
    protected ShimSlider(int x, int y, int width, int height, Component message, double value) {
        super(x, y, width, height, message, value);
    }

    @Override
    public final void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float a) {
        Gfx gfx = Gfx.of(graphics);
        this.extractWidgetRenderState(gfx, mouseX, mouseY, a);
        gfx.flush();
    }

    public void extractWidgetRenderState(Gfx graphics, int mouseX, int mouseY, float a) {
        super.renderWidget(graphics.raw(), mouseX, mouseY, a);
    }

    protected void handleCursor(Gfx graphics) {
    }

    protected boolean canChangeValue() {
        return ((AbstractSliderButtonAccessor) this).propwash$canChangeValue();
    }

    protected void setValue(double newValue) {
        double old = this.value;
        this.value = Mth.clamp(newValue, 0.0, 1.0);
        if (old != this.value) {
            this.applyValue();
        }
        this.updateMessage();
    }

    @Override
    public final void onClick(double x, double y) {
        this.onClick(Inputs.mouse(x, y, 0), Inputs.doubleClick());
    }

    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        super.onClick(event.x(), event.y());
    }

    @Override
    protected final void onDrag(double x, double y, double dx, double dy) {
        this.onDrag(Inputs.mouse(x, y, 0), dx, dy);
    }

    protected void onDrag(MouseButtonEvent event, double dx, double dy) {
        super.onDrag(event.x(), event.y(), dx, dy);
    }

    @Override
    public final void onRelease(double x, double y) {
        this.onRelease(Inputs.mouse(x, y, 0));
    }

    public void onRelease(MouseButtonEvent event) {
        super.onRelease(event.x(), event.y());
    }

    @Override
    public final boolean keyPressed(int key, int scancode, int modifiers) {
        return this.keyPressed(new KeyEvent(key, scancode, modifiers));
    }

    public boolean keyPressed(KeyEvent event) {
        return super.keyPressed(event.key(), event.scancode(), event.modifiers());
    }

    @Override
    public final boolean mouseClicked(double x, double y, int button) {
        return this.mouseClicked(Inputs.mouse(x, y, button), Inputs.doubleClick());
    }

    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return super.mouseClicked(event.x(), event.y(), event.button());
    }

    @Override
    public final boolean mouseReleased(double x, double y, int button) {
        return this.mouseReleased(Inputs.mouse(x, y, button));
    }

    public boolean mouseReleased(MouseButtonEvent event) {
        return super.mouseReleased(event.x(), event.y(), event.button());
    }

    @Override
    public final boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        return this.mouseDragged(Inputs.mouse(x, y, button), dx, dy);
    }

    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return super.mouseDragged(event.x(), event.y(), event.button(), dx, dy);
    }

    @Override
    public final boolean keyReleased(int key, int scancode, int modifiers) {
        return this.keyReleased(new KeyEvent(key, scancode, modifiers));
    }

    public boolean keyReleased(KeyEvent event) {
        return super.keyReleased(event.key(), event.scancode(), event.modifiers());
    }

    @Override
    public final boolean charTyped(char c, int modifiers) {
        return this.charTyped(new CharacterEvent(c, modifiers));
    }

    public boolean charTyped(CharacterEvent event) {
        return event.codepoint() <= Character.MAX_VALUE && super.charTyped((char) event.codepoint(), event.modifiers());
    }
}
