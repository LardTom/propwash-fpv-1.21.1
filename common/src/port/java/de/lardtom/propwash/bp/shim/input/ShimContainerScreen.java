package de.lardtom.propwash.bp.shim.input;

import de.lardtom.propwash.bp.gui.Gfx;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;

public abstract class ShimContainerScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {
    private boolean vanillaBackgroundDrawn;

    protected ShimContainerScreen(T menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    protected ShimContainerScreen(T menu, Inventory inventory, Component title, int imageWidth, int imageHeight) {
        super(menu, inventory, title);
        this.imageWidth = imageWidth;
        this.imageHeight = imageHeight;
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

    @Override
    protected final void renderBg(GuiGraphics graphics, float a, int mouseX, int mouseY) {
    }

    @Override
    protected final void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        Gfx gfx = Gfx.of(graphics);
        this.extractLabels(gfx, mouseX, mouseY);
        gfx.flush();
    }

    protected void extractLabels(Gfx graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics.raw(), mouseX, mouseY);
    }

    @Override
    protected final void renderSlot(GuiGraphics graphics, Slot slot) {
        Gfx gfx = Gfx.of(graphics);
        this.extractSlot(gfx, slot, 0, 0);
        gfx.flush();
    }

    protected void extractSlot(Gfx graphics, Slot slot, int mouseX, int mouseY) {
        super.renderSlot(graphics.raw(), slot);
    }

    @Override
    protected final void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        Gfx gfx = Gfx.of(graphics);
        this.extractTooltip(gfx, mouseX, mouseY);
        gfx.flush();
    }

    protected void extractTooltip(Gfx graphics, int mouseX, int mouseY) {
        super.renderTooltip(graphics.raw(), mouseX, mouseY);
    }

    public boolean isInGameUi() {
        return true;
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
