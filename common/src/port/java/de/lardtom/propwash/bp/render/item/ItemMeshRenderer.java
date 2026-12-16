package de.lardtom.propwash.bp.render.item;

import com.mojang.blaze3d.vertex.PoseStack;
import de.lardtom.propwash.bp.render.client.MeshDraw;
import de.lardtom.propwash.bp.render.client.MeshResources;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public final class ItemMeshRenderer {
    private ItemMeshRenderer() {
    }

    public static boolean render(ItemStack stack, ItemDisplayContext context, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        ItemNode node = ItemDefinitions.get(ItemDefinitions.id(stack));
        if (node == null) {
            return false;
        }
        List<ItemLayer> layers = ItemResolver.resolve(node, new StackContext(stack, context));
        for (ItemLayer layer : layers) {
            poseStack.pushPose();
            if (layer.transform() != null) {
                poseStack.mulPose(new org.joml.Matrix4f(layer.transform()));
            }
            boolean drawn = false;
            if (layer.isSpecial()) {
                ItemSpecials.Special special = ItemSpecials.get(layer.special());
                drawn = special != null && special.render(stack, context, layer.params(), poseStack, buffers, light, overlay);
            }
            if (!drawn) {
                MeshDraw.draw(MeshResources.INSTANCE.quads(layer.model()), poseStack.last(), buffers, light, overlay, layer.tints());
            }
            poseStack.popPose();
        }
        return true;
    }

    public static void render(ResourceLocation itemModel, ItemContext context, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        ItemNode node = ItemDefinitions.get(itemModel);
        if (node == null) {
            return;
        }
        for (ItemLayer layer : ItemResolver.resolve(node, context)) {
            poseStack.pushPose();
            if (layer.transform() != null) {
                poseStack.mulPose(new org.joml.Matrix4f(layer.transform()));
            }
            MeshDraw.draw(MeshResources.INSTANCE.quads(layer.model()), poseStack.last(), buffers, light, overlay, layer.tints());
            poseStack.popPose();
        }
    }
}
