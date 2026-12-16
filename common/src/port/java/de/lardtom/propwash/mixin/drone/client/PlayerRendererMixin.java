package de.lardtom.propwash.mixin.drone.client;

import com.mojang.blaze3d.vertex.PoseStack;
import de.lardtom.propwash.drone.client.PilotBodyPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererMixin {
    @Inject(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/player/PlayerRenderer;setModelProperties(Lnet/minecraft/client/player/AbstractClientPlayer;)V",
                    shift = At.Shift.AFTER),
            require = 1)
    private void propwash$posePilotBody(AbstractClientPlayer player, float yaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffers,
                                        int lightCoords, CallbackInfo ci) {
        if (PilotBodyPose.posed(player)) {
            PilotBodyPose.apply(player, ((PlayerRenderer) (Object) this).getModel(), partialTicks);
        }
    }

    @Inject(method = "renderNameTag(Lnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/network/chat/Component;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IF)V",
            at = @At("HEAD"), cancellable = true, require = 1)
    private void propwash$hidePilotBodyName(AbstractClientPlayer player, Component name, PoseStack poseStack, MultiBufferSource buffers,
                                            int lightCoords, float partialTicks, CallbackInfo ci) {
        if (PilotBodyPose.posed(player)) {
            ci.cancel();
        }
    }
}
