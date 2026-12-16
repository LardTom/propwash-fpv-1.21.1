package de.lardtom.propwash.mixin.drone.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.lardtom.propwash.drone.client.RemoteFirstPerson;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
    @Shadow
    private ItemStack mainHandItem;

    @Shadow
    private ItemStack offHandItem;

    @Shadow
    protected abstract void renderMapHand(PoseStack poseStack, MultiBufferSource buffers, int lightCoords, HumanoidArm arm);

    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true, require = 1)
    private void propwash$holdRemoteWithBothHands(AbstractClientPlayer player, float partialTicks, float xRot, InteractionHand hand, float attack,
                                                  ItemStack itemStack, float inverseArmHeight, PoseStack poseStack, MultiBufferSource buffers,
                                                  int lightCoords, CallbackInfo ci) {
        ItemStack remote = RemoteFirstPerson.held(player, this.mainHandItem, this.offHandItem);
        if (remote.isEmpty()) {
            return;
        }
        ci.cancel();
        if (hand != InteractionHand.MAIN_HAND) {
            return;
        }
        poseStack.pushPose();
        RemoteFirstPerson.base(poseStack, xRot, inverseArmHeight, attack);
        if (!player.isInvisible()) {
            for (HumanoidArm arm : HumanoidArm.values()) {
                poseStack.pushPose();
                RemoteFirstPerson.hand(poseStack, arm == HumanoidArm.RIGHT);
                poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
                this.renderMapHand(poseStack, buffers, lightCoords, arm);
                poseStack.popPose();
            }
        }
        RemoteFirstPerson.submitRemote(poseStack, buffers, remote, attack, lightCoords);
        poseStack.popPose();
    }
}
