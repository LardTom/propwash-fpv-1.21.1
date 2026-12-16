package de.lardtom.propwash.bp.shim.input;

import de.lardtom.propwash.bp.gui.Gfx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public abstract class ShimScreen extends Screen {
    private boolean vanillaBackgroundDrawn;

    protected ShimScreen(Component title) {
        super(title);
    }

    @Override
    public final void render(GuiGraphics graphics, int mouseX, int mouseY, float a) {
        Gfx gfx = Gfx.of(graphics);
        gfx.nextStratum();
        this.extractBackground(gfx, mouseX, mouseY, a);
        gfx.nextStratum();
        this.extractRenderState(gfx, mouseX, mouseY, a);
        gfx.flush();
    }

    public void extractRenderState(Gfx graphics, int mouseX, int mouseY, float a) {
        this.vanillaBackgroundDrawn = true;
        try {
            super.render(graphics.raw(), mouseX, mouseY, a);
        } finally {
            this.vanillaBackgroundDrawn = false;
        }
    }

    @Override
    public final void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float a) {
        if (this.vanillaBackgroundDrawn) {
            return;
        }
        Gfx gfx = Gfx.of(graphics);
        this.extractBackground(gfx, mouseX, mouseY, a);
        gfx.flush();
    }

    public void extractBackground(Gfx graphics, int mouseX, int mouseY, float a) {
        super.renderBackground(graphics.raw(), mouseX, mouseY, a);
    }

    public void extractTransparentBackground(Gfx graphics) {
        super.renderTransparentBackground(graphics.raw());
    }

    protected void extractMenuBackground(Gfx graphics) {
        super.renderMenuBackground(graphics.raw());
    }

    protected void extractMenuBackground(Gfx graphics, int x, int y, int width, int height) {
        super.renderMenuBackground(graphics.raw(), x, y, width, height);
    }

    protected void extractBlurredBackground(Gfx graphics) {
        graphics.raw();
        super.renderBlurredBackground(this.minecraft.getTimer().getGameTimeDeltaPartialTick(false));
    }

    public boolean isInGameUi() {
        return false;
    }

    @Override
    public final void resize(Minecraft minecraft, int width, int height) {
        this.resize(width, height);
    }

    public void resize(int width, int height) {
        super.resize(this.minecraft, width, height);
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
    public final boolean keyPressed(int key, int scancode, int modifiers) {
        return this.keyPressed(new KeyEvent(key, scancode, modifiers));
    }

    public boolean keyPressed(KeyEvent event) {
        return super.keyPressed(event.key(), event.scancode(), event.modifiers());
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
