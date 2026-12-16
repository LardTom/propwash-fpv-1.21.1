package de.lardtom.propwash.guide.client.render;

import de.lardtom.propwash.bp.gui.GuiElement;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.jspecify.annotations.Nullable;

public record SceneRenderState(SceneFrame frame, int x0, int y0, int x1, int y1, float scale, @Nullable ScreenRectangle scissorArea)
        implements GuiElement {
    @Override
    public void draw(GuiGraphics graphics) {
        SceneRenderer.INSTANCE.draw(graphics, this.x0, this.y0, this.x1, this.y1, this.scale, this);
    }
}
