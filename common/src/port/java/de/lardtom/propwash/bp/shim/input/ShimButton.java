package de.lardtom.propwash.bp.shim.input;

import com.mojang.blaze3d.platform.InputConstants;
import de.lardtom.propwash.bp.gui.Gfx;
import de.lardtom.propwash.bp.gui.RenderPipelines;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public abstract class ShimButton extends AbstractButton {
    private static final WidgetSprites SPRITES = new WidgetSprites(ResourceLocation.withDefaultNamespace("widget/button"),
            ResourceLocation.withDefaultNamespace("widget/button_disabled"), ResourceLocation.withDefaultNamespace("widget/button_highlighted"));

    protected ShimButton(int x, int y, int width, int height, Component message) {
        super(x, y, width, height, message);
    }

    public abstract void onPress(InputWithModifiers input);

    @Override
    public final void onPress() {
        this.onPress(new KeyEvent(InputConstants.KEY_RETURN, 0, Inputs.modifiers()));
    }

    @Override
    protected final void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float a) {
        Gfx gfx = Gfx.of(graphics);
        this.extractContents(gfx, mouseX, mouseY, a);
        gfx.flush();
    }

    protected abstract void extractContents(Gfx graphics, int mouseX, int mouseY, float a);

    protected final void extractDefaultSprite(Gfx graphics) {
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITES.get(this.active, this.isHoveredOrFocused()), this.getX(), this.getY(),
                this.getWidth(), this.getHeight(), Gfx.white(this.alpha));
    }

    @Override
    public final void onClick(double x, double y) {
        this.onClick(Inputs.mouse(x, y, 0), Inputs.doubleClick());
    }

    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        this.onPress(event);
    }

    @Override
    public final boolean keyPressed(int key, int scancode, int modifiers) {
        return this.keyPressed(new KeyEvent(key, scancode, modifiers));
    }

    public boolean keyPressed(KeyEvent event) {
        if (!this.isActive() || !event.isSelection()) {
            return false;
        }
        this.playDownSound(Minecraft.getInstance().getSoundManager());
        this.onPress(event);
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
