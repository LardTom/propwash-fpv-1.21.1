package de.lardtom.propwash.bp.render.gui;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import de.lardtom.propwash.bp.render.item.ItemContext;
import de.lardtom.propwash.bp.render.item.ItemMeshRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public final class GuiModels {
    public static final int FULL_BRIGHT = LightTexture.FULL_BRIGHT;

    private GuiModels() {
    }

    public static void entityLighting() {
        Lighting.setupForEntityInInventory();
    }

    public static void itemLighting(boolean sideLit) {
        if (sideLit) {
            Lighting.setupFor3DItems();
        } else {
            Lighting.setupForFlatItems();
        }
    }

    public static void stack(ItemStack stack, ItemDisplayContext context, PoseStack poseStack, MultiBufferSource buffers, int light) {
        if (stack.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        BakedModel model = mc.getItemRenderer().getModel(stack, mc.level, mc.player, 0);
        mc.getItemRenderer().render(stack, context, false, poseStack, buffers, light, OverlayTexture.NO_OVERLAY, model);
    }

    public static void stackRaw(ItemStack stack, ItemDisplayContext context, PoseStack poseStack, MultiBufferSource buffers, int light) {
        poseStack.pushPose();
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        ItemMeshRenderer.render(stack, context, poseStack, buffers, light, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }

    public static void itemModel(ResourceLocation itemModel, ItemContext context, PoseStack poseStack, MultiBufferSource buffers, int light) {
        poseStack.pushPose();
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        ItemMeshRenderer.render(itemModel, context, poseStack, buffers, light, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }
}
