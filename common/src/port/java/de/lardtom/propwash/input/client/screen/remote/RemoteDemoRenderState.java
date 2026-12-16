package de.lardtom.propwash.input.client.screen.remote;

import de.lardtom.propwash.bp.gui.GuiElement;
import de.lardtom.propwash.bp.gui.PosedItem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.jspecify.annotations.Nullable;

public record RemoteDemoRenderState(PosedItem item, RemoteProjection projection, int x0, int y0, int x1, int y1, float scale,
                                    @Nullable ScreenRectangle scissorArea) implements GuiElement {
    public RemoteDemoRenderState(PosedItem item, RemoteProjection projection, int x0, int y0, int x1, int y1, @Nullable ScreenRectangle scissorArea) {
        this(item, projection, x0, y0, x1, y1, projection.pixelScale() * 16.0F, scissorArea);
    }

    @Override
    public void draw(GuiGraphics graphics) {
        RemoteDemoRenderer.INSTANCE.draw(graphics, this.x0, this.y0, this.x1, this.y1, this.scale, this);
    }
}
