package de.lardtom.propwash.mixin.drone.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import de.lardtom.propwash.bp.render.client.FpvCamera;
import de.lardtom.propwash.drone.client.FpvEyeGuard;
import de.lardtom.propwash.drone.client.FpvView;
import de.lardtom.propwash.drone.client.render.FpvPropPass;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Shadow
    @Final
    private Camera mainCamera;

    @ModifyArg(method = "renderLevel",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;getProjectionMatrix(D)Lorg/joml/Matrix4f;", ordinal = 0),
            require = 1)
    private double propwash$fpvClearance(double fov) {
        ((FpvCamera) this.mainCamera).propwash$fpvClearance(fov);
        return fov;
    }

    @ModifyArg(method = "renderLevel",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;resetProjectionMatrix(Lorg/joml/Matrix4f;)V"),
            require = 1)
    private Matrix4f propwash$fpvPropProjection(Matrix4f projection) {
        FpvPropPass.captureProjection(projection);
        return projection;
    }

    @Inject(method = "renderLevel",
            at = @At(value = "INVOKE_STRING", target = "Lnet/minecraft/util/profiling/ProfilerFiller;popPush(Ljava/lang/String;)V", args = "ldc=hand"),
            require = 1)
    private void propwash$fpvPropPass(DeltaTracker deltaTracker, CallbackInfo ci) {
        FpvPropPass.render(this.mainCamera, deltaTracker.getGameTimeDeltaPartialTick(true));
    }

    @ModifyConstant(method = "getProjectionMatrix", constant = @Constant(floatValue = 0.05F), require = 1)
    private float propwash$fpvNear(float near) {
        return FpvEyeGuard.INSTANCE.near(near);
    }

    @WrapOperation(method = "renderItemInHand",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderHandsWithItems(FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;Lnet/minecraft/client/player/LocalPlayer;I)V"),
            require = 1)
    private void propwash$hideHands(ItemInHandRenderer renderer, float partialTick, PoseStack poseStack, MultiBufferSource.BufferSource buffers,
                                    LocalPlayer player, int light, Operation<Void> original) {
        if (!FpvView.active()) {
            original.call(renderer, partialTick, poseStack, buffers, player, light);
        }
    }

    @WrapOperation(method = "renderItemInHand",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/ScreenEffectRenderer;renderScreenEffect(Lnet/minecraft/client/Minecraft;Lcom/mojang/blaze3d/vertex/PoseStack;)V"),
            require = 1)
    private void propwash$pilotScreenEffects(Minecraft minecraft, PoseStack poseStack, Operation<Void> original) {
        if (!FpvView.active()) {
            original.call(minecraft, poseStack);
            return;
        }
        TextureAtlasSprite cover = FpvView.coverInsideBlock(this.mainCamera);
        if (cover != null) {
            ScreenEffectRendererAccessor.propwash$renderTex(cover, poseStack);
        }
    }
}
