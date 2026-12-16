package de.lardtom.propwash.bp.render.submit;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Unit;

import java.util.function.Function;

public abstract class Model<S> {
    protected final ModelPart root;
    protected final Function<ResourceLocation, RenderType> renderType;

    protected Model(ModelPart root, Function<ResourceLocation, RenderType> renderType) {
        this.root = root;
        this.renderType = renderType;
    }

    public final RenderType renderType(ResourceLocation texture) {
        return this.renderType.apply(texture);
    }

    public final ModelPart root() {
        return this.root;
    }

    public void setupAnim(S state) {
        this.root.getAllParts().forEach(ModelPart::resetPose);
    }

    public final void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int lightCoords, int overlayCoords, int color) {
        this.root.render(poseStack, buffer, lightCoords, overlayCoords, color);
    }

    public final void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int lightCoords, int overlayCoords) {
        this.renderToBuffer(poseStack, buffer, lightCoords, overlayCoords, -1);
    }

    public static class Simple extends Model<Unit> {
        public Simple(ModelPart root, Function<ResourceLocation, RenderType> renderType) {
            super(root, renderType);
        }
    }
}
