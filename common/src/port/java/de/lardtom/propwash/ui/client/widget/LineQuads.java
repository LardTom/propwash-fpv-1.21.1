package de.lardtom.propwash.ui.client.widget;

import com.mojang.blaze3d.vertex.VertexConsumer;
import de.lardtom.propwash.bp.gui.GuiElement;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix3x2fc;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

record LineQuads(Matrix3x2fc pose, float[] corners, int[] colors, int count, @Nullable ScreenRectangle scissorArea,
                 @Nullable ScreenRectangle bounds) implements GuiElement {
    @Override
    public void draw(GuiGraphics graphics) {
        VertexConsumer buffer = graphics.bufferSource().getBuffer(RenderType.gui());
        Matrix4f matrix = graphics.pose().last().pose();
        for (int i = 0; i < this.count; i++) {
            int o = i * 8;
            int color = this.colors[i];
            buffer.addVertex(matrix, this.corners[o], this.corners[o + 1], 0.0F).setColor(color);
            buffer.addVertex(matrix, this.corners[o + 2], this.corners[o + 3], 0.0F).setColor(color);
            buffer.addVertex(matrix, this.corners[o + 4], this.corners[o + 5], 0.0F).setColor(color);
            buffer.addVertex(matrix, this.corners[o + 6], this.corners[o + 7], 0.0F).setColor(color);
        }
        graphics.flush();
    }
}
