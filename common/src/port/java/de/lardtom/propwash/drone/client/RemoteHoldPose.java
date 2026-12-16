package de.lardtom.propwash.drone.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.lardtom.propwash.content.ContentIds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

public final class RemoteHoldPose {
    public static final float PITCH = (float) Math.toRadians(-40.0);
    public static final float YAW = (float) Math.toRadians(23.0);
    public static final float TILT = 55.0F;
    public static final float SCALE = 0.6F;
    public static final float HAND_Y = 9.5F;
    public static final float GRIP_Y = 3.5F;
    public static final float GRIP_Z = 8.5F;
    public static final float CROUCH_PITCH = 0.4F;
    private static final float BREATH = 0.025F;
    private static final float BREATH_RATE = 0.067F;
    private static final float HAND_X = 1.0F;

    private static int frames;

    private RemoteHoldPose() {
    }

    public static @Nullable HumanoidArm holdingArm(LivingEntity entity) {
        if (!(entity instanceof Player player) || player.isSpectator() || !upright(entity)) {
            return null;
        }
        HumanoidArm main = player.getMainArm();
        if (ContentIds.isRemote(held(entity, main))) {
            return main;
        }
        HumanoidArm off = main.getOpposite();
        if (ContentIds.isRemote(held(entity, off)) && held(entity, main).isEmpty()) {
            return off;
        }
        return null;
    }

    public static boolean hidesItemIn(LivingEntity entity, HumanoidArm arm) {
        HumanoidArm holding = holdingArm(entity);
        return holding != null && holding != arm && !held(entity, arm).isEmpty();
    }

    public static void apply(HumanoidModel<?> model, LivingEntity entity, float ageInTicks) {
        if (holdingArm(entity) == null) {
            return;
        }
        float pitch = PITCH + (model.crouching ? CROUCH_PITCH : 0.0F) + Mth.sin(ageInTicks * BREATH_RATE) * BREATH;
        float twist = model.body.yRot;
        pose(model.rightArm, pitch, -YAW + twist);
        pose(model.leftArm, pitch, YAW + twist);
    }

    public static void render(HumanoidModel<?> model, LivingEntity entity, ItemStack stack, PoseStack poseStack, MultiBufferSource buffers,
                              int lightCoords) {
        poseStack.pushPose();
        transform(model, poseStack);
        Minecraft.getInstance().getItemRenderer().renderStatic(entity, stack, ItemDisplayContext.NONE, false, poseStack, buffers, entity.level(),
                lightCoords, OverlayTexture.NO_OVERLAY, entity.getId());
        poseStack.popPose();
        frames++;
    }

    public static void transform(HumanoidModel<?> model, PoseStack poseStack) {
        Vector3f right = hand(model.rightArm, -HAND_X);
        Vector3f left = hand(model.leftArm, HAND_X);
        poseStack.translate((right.x + left.x) * 0.5F, (right.y + left.y) * 0.5F, (right.z + left.z) * 0.5F);
        poseStack.mulPose(Axis.YP.rotation((model.rightArm.yRot + model.leftArm.yRot) * 0.5F));
        poseStack.mulPose(Axis.XP.rotation((model.rightArm.xRot + model.leftArm.xRot) * 0.5F - PITCH));
        poseStack.mulPose(Axis.ZP.rotationDegrees(180.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(-TILT));
        poseStack.scale(SCALE, SCALE, SCALE);
        poseStack.translate(0.0F, (8.0F - GRIP_Y) / 16.0F, (8.0F - GRIP_Z) / 16.0F);
    }

    public static Vector3f hand(ModelPart arm, float x) {
        PoseStack local = new PoseStack();
        arm.translateAndRotate(local);
        return local.last().pose().transformPosition(x / 16.0F, HAND_Y / 16.0F, 0.0F, new Vector3f());
    }

    public static int frames() {
        return frames;
    }

    private static boolean upright(LivingEntity entity) {
        return !entity.isFallFlying() && !entity.isVisuallySwimming() && !(entity.getSwimAmount(1.0F) > 0.0F) && !entity.isUsingItem()
                && !entity.isAutoSpinAttack() && !entity.hasPose(Pose.SLEEPING);
    }

    private static ItemStack held(LivingEntity entity, HumanoidArm arm) {
        return entity.getMainArm() == arm ? entity.getMainHandItem() : entity.getOffhandItem();
    }

    private static void pose(ModelPart arm, float pitch, float yaw) {
        arm.xRot = pitch;
        arm.yRot = yaw;
        arm.zRot = 0.0F;
    }
}
