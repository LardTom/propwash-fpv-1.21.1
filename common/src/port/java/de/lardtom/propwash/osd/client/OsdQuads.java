package de.lardtom.propwash.osd.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import de.lardtom.propwash.bp.gui.GuiElement;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix3x2fc;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

record OsdQuads(Matrix3x2fc pose, float[] quads, int from, int count, int split, int outlineColor, int fillColor,
                @Nullable ScreenRectangle scissorArea, @Nullable ScreenRectangle bounds) implements GuiElement {
    @Override
    public void draw(GuiGraphics graphics) {
        VertexConsumer buffer = graphics.bufferSource().getBuffer(RenderType.gui());
        Matrix4f matrix = graphics.pose().last().pose();
        int end = this.from + this.count;
        for (int i = this.from; i < end; i++) {
            int b = i * 4;
            float x0 = this.quads[b];
            float y0 = this.quads[b + 1];
            float x1 = this.quads[b + 2];
            float y1 = this.quads[b + 3];
            int color = i < this.split ? this.outlineColor : this.fillColor;
            buffer.addVertex(matrix, x0, y0, 0.0F).setColor(color);
            buffer.addVertex(matrix, x0, y1, 0.0F).setColor(color);
            buffer.addVertex(matrix, x1, y1, 0.0F).setColor(color);
            buffer.addVertex(matrix, x1, y0, 0.0F).setColor(color);
        }
        graphics.flush();
    }
}
