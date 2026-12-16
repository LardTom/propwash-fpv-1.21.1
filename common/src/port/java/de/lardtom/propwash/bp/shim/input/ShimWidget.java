package de.lardtom.propwash.bp.shim.input;

import de.lardtom.propwash.bp.gui.Gfx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

public abstract class ShimWidget extends AbstractWidget {
    protected ShimWidget(int x, int y, int width, int height, Component message) {
        super(x, y, width, height, message);
    }

    @Override
    protected final void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float a) {
        Gfx gfx = Gfx.of(graphics);
        this.extractWidgetRenderState(gfx, mouseX, mouseY, a);
        gfx.flush();
    }

    protected abstract void extractWidgetRenderState(Gfx graphics, int mouseX, int mouseY, float a);

    @Override
    public final void onClick(double x, double y) {
        this.onClick(Inputs.mouse(x, y, 0), false);
    }

    public void onClick(MouseButtonEvent event, boolean doubleClick) {
    }

    @Override
    public final void onRelease(double x, double y) {
        this.onRelease(Inputs.mouse(x, y, 0));
    }

    public void onRelease(MouseButtonEvent event) {
    }

    @Override
    protected final void onDrag(double x, double y, double dx, double dy) {
        this.onDrag(Inputs.mouse(x, y, 0), dx, dy);
    }

    protected void onDrag(MouseButtonEvent event, double dx, double dy) {
    }

    @Override
    protected final boolean isValidClickButton(int button) {
        return this.isValidClickButton(new MouseButtonInfo(button, Inputs.modifiers()));
    }

    protected boolean isValidClickButton(MouseButtonInfo info) {
        return info.button() == 0;
    }

    @Override
    public final boolean mouseClicked(double x, double y, int button) {
        return this.mouseClicked(Inputs.mouse(x, y, button), Inputs.doubleClick());
    }

    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (!this.isActive()) {
            return false;
        }
        if (this.isValidClickButton(event.buttonInfo()) && this.isMouseOver(event.x(), event.y())) {
            this.playDownSound(Minecraft.getInstance().getSoundManager());
            this.onClick(event, doubleClick);
            return true;
        }
        return false;
    }

    @Override
    public final boolean mouseReleased(double x, double y, int button) {
        return this.mouseReleased(Inputs.mouse(x, y, button));
    }

    public boolean mouseReleased(MouseButtonEvent event) {
        if (this.isValidClickButton(event.buttonInfo())) {
            this.onRelease(event);
            return true;
        }
        return false;
    }

    @Override
    public final boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        return this.mouseDragged(Inputs.mouse(x, y, button), dx, dy);
    }

    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.isValidClickButton(event.buttonInfo())) {
            this.onDrag(event, dx, dy);
            return true;
        }
        return false;
    }

    @Override
    public final boolean keyPressed(int key, int scancode, int modifiers) {
        return this.keyPressed(new KeyEvent(key, scancode, modifiers));
    }

    public boolean keyPressed(KeyEvent event) {
        return false;
    }

    @Override
    public final boolean keyReleased(int key, int scancode, int modifiers) {
        return this.keyReleased(new KeyEvent(key, scancode, modifiers));
    }

    public boolean keyReleased(KeyEvent event) {
        return false;
    }

    @Override
    public final boolean charTyped(char c, int modifiers) {
        return this.charTyped(new CharacterEvent(c, modifiers));
    }

    public boolean charTyped(CharacterEvent event) {
        return false;
    }
}
