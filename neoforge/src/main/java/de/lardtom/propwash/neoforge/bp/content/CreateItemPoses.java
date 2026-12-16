package de.lardtom.propwash.neoforge.bp.content;

import com.mojang.blaze3d.vertex.PoseStack;
import de.lardtom.propwash.bp.render.item.ItemPlacement;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public final class CreateItemPoses {
    public static final float ITEM_SCALE = 0.5F;
    public static final float UPRIGHT_SCALE = 0.755F;
    public static final float UPRIGHT_LIFT = 1.0F / 16.0F;
    public static final float SURFACE = -1.0F / 8.0F;

    private CreateItemPoses() {
    }

    public static boolean onSurface(ItemRenderer renderer, ItemStack stack, ItemDisplayContext context, PoseStack poseStack, MultiBufferSource buffers,
                                    int light, int overlay, BakedModel model, float scale, float surface) {
        if (context != ItemDisplayContext.FIXED || !ItemPlacement.meshItem(stack, model)) {
            return false;
        }
        poseStack.pushPose();
        poseStack.scale(1.0F / scale, 1.0F / scale, 1.0F / scale);
        poseStack.translate(0.0F, surface, 0.0F);
        ItemPlacement.onSurface(renderer, stack, poseStack, buffers, light, overlay, model);
        poseStack.popPose();
        return true;
    }

    public static boolean held(ItemRenderer renderer, ItemStack stack, ItemDisplayContext context, Direction facing, PoseStack poseStack,
                               MultiBufferSource buffers, int light, int overlay, BakedModel model) {
        if (context != ItemDisplayContext.FIXED || !ItemPlacement.meshItem(stack, model)) {
            return false;
        }
        poseStack.pushPose();
        poseStack.scale(1.0F / ITEM_SCALE, 1.0F / ITEM_SCALE, 1.0F / ITEM_SCALE);
        ItemPlacement.held(renderer, stack, facing, poseStack, buffers, light, overlay, model);
        poseStack.popPose();
        return true;
    }
}
