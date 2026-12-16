package de.lardtom.propwash.mixin.create.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import de.lardtom.propwash.neoforge.bp.content.CreateItemPoses;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.deployer.DeployerRenderer")
public abstract class DeployerRendererMixin {
    @Unique
    private static Direction propwash$facing = Direction.DOWN;

    @Inject(method = "renderItem", at = @At("HEAD"))
    private void propwash$facing(@Coerce BlockEntity deployer, float partialTicks, PoseStack poseStack, MultiBufferSource buffers, int light,
                                 int overlay, CallbackInfo ci) {
        propwash$facing = deployer.getBlockState().getOptionalValue(BlockStateProperties.FACING).orElse(Direction.DOWN);
    }

    @WrapOperation(method = "renderItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/ItemRenderer;render(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IILnet/minecraft/client/resources/model/BakedModel;)V"))
    private void propwash$holdInHand(ItemRenderer renderer, ItemStack stack, ItemDisplayContext context, boolean leftHand, PoseStack poseStack,
                                     MultiBufferSource buffers, int light, int overlay, BakedModel model, Operation<Void> original) {
        if (!CreateItemPoses.held(renderer, stack, context, propwash$facing, poseStack, buffers, light, overlay, model)) {
            original.call(renderer, stack, context, leftHand, poseStack, buffers, light, overlay, model);
        }
    }
}
