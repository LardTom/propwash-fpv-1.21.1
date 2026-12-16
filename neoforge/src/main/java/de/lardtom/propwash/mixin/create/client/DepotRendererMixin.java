package de.lardtom.propwash.mixin.create.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import de.lardtom.propwash.neoforge.bp.content.CreateItemPoses;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.logistics.depot.DepotRenderer")
public abstract class DepotRendererMixin {
    @WrapOperation(method = "renderItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/ItemRenderer;render(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IILnet/minecraft/client/resources/model/BakedModel;)V"))
    private static void propwash$restOnDepot(ItemRenderer renderer, ItemStack stack, ItemDisplayContext context, boolean leftHand,
                                             PoseStack poseStack, MultiBufferSource buffers, int light, int overlay, BakedModel model,
                                             Operation<Void> original, @Local(argsOnly = true) boolean alwaysUpright) {
        boolean placed = alwaysUpright
                ? CreateItemPoses.onSurface(renderer, stack, context, poseStack, buffers, light, overlay, model, CreateItemPoses.UPRIGHT_SCALE,
                CreateItemPoses.SURFACE - CreateItemPoses.UPRIGHT_LIFT)
                : CreateItemPoses.onSurface(renderer, stack, context, poseStack, buffers, light, overlay, model, CreateItemPoses.ITEM_SCALE,
                CreateItemPoses.SURFACE);
        if (!placed) {
            original.call(renderer, stack, context, leftHand, poseStack, buffers, light, overlay, model);
        }
    }
}
