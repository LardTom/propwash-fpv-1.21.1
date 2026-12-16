package de.lardtom.propwash.bp.render.item;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.lardtom.propwash.bp.render.submit.ItemModelResolver;
import de.lardtom.propwash.bp.render.submit.ItemStackRenderState;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

import java.util.Map;
import java.util.WeakHashMap;

public final class ItemPlacement {
    public static final float VANILLA_GROUND_LIFT = 0.25F;
    public static final float GROUND_CLEARANCE = 0.0625F;
    public static final float RESTING = 1.0F / 128.0F;
    private static final Map<ItemStack, AABB> GROUND_BOXES = new WeakHashMap<>();

    private ItemPlacement() {
    }

    public static void clear() {
        GROUND_BOXES.clear();
    }

    public static boolean meshItem(ItemStack stack, BakedModel model) {
        return model.isCustomRenderer() && !stack.isEmpty() && ItemDefinitions.get(ItemDefinitions.id(stack)) != null;
    }

    public static AABB groundBox(ItemStack stack) {
        return GROUND_BOXES.computeIfAbsent(stack, key -> {
            ItemStackRenderState state = new ItemStackRenderState();
            ItemModelResolver.INSTANCE.updateForTopItem(state, key, ItemDisplayContext.GROUND, null, null, 0);
            return state.getModelBoundingBox();
        });
    }

    public static float groundLift(ItemStack stack, BakedModel model, float vanillaLift) {
        if (!meshItem(stack, model)) {
            return vanillaLift;
        }
        float scaleY = model.getTransforms().getTransform(ItemDisplayContext.GROUND).scale.y();
        return vanillaLift - VANILLA_GROUND_LIFT * scaleY + (float) -groundBox(stack).minY + GROUND_CLEARANCE;
    }

    public static void onSurface(ItemRenderer renderer, ItemStack stack, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay,
                                 BakedModel model) {
        AABB box = groundBox(stack);
        poseStack.pushPose();
        poseStack.translate(-box.getCenter().x, -box.minY + RESTING, -box.getCenter().z);
        renderer.render(stack, ItemDisplayContext.GROUND, false, poseStack, buffers, light, overlay, model);
        poseStack.popPose();
    }

    public static void held(ItemRenderer renderer, ItemStack stack, Direction facing, PoseStack poseStack, MultiBufferSource buffers, int light,
                            int overlay, BakedModel model) {
        AABB box = groundBox(stack);
        poseStack.pushPose();
        double lift = -box.getCenter().y;
        if (facing == Direction.DOWN) {
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            lift = -box.maxY;
        } else if (facing == Direction.UP) {
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            lift = -box.minY;
        }
        poseStack.translate(-box.getCenter().x, lift, -box.getCenter().z);
        renderer.render(stack, ItemDisplayContext.GROUND, false, poseStack, buffers, light, overlay, model);
        poseStack.popPose();
    }
}
