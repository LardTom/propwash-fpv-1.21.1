package de.lardtom.propwash.drone.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;

public final class PilotBodyPose {
    private static long posedFrames;
    private static boolean lastHeadItemVisible;
    private static boolean lastNameHidden;
    private static float lastHeadYaw;
    private static float lastHeadPitch;
    private static float lastBodyRot;

    private PilotBodyPose() {
    }

    public static boolean posed(Object entity) {
        return FpvView.active() && FpvView.isPilotBody(entity);
    }

    public static void apply(LivingEntity entity, HumanoidModel<?> model, float partialTicks) {
        model.crouching = false;
        posedFrames++;
        lastHeadItemVisible = !entity.getItemBySlot(EquipmentSlot.HEAD).isEmpty();
        lastNameHidden = true;
        float bodyRot = Mth.rotLerp(partialTicks, entity.yBodyRotO, entity.yBodyRot);
        float headRot = Mth.rotLerp(partialTicks, entity.yHeadRotO, entity.yHeadRot);
        lastHeadYaw = Mth.wrapDegrees(headRot - bodyRot);
        lastHeadPitch = Mth.lerp(partialTicks, entity.xRotO, entity.getXRot());
        lastBodyRot = bodyRot;
    }

    public static long posedFrames() {
        return posedFrames;
    }

    public static boolean lastHeadItemVisible() {
        return lastHeadItemVisible;
    }

    public static boolean lastNameHidden() {
        return lastNameHidden;
    }

    public static float lastHeadYaw() {
        return lastHeadYaw;
    }

    public static float lastHeadPitch() {
        return lastHeadPitch;
    }

    public static float lastBodyRot() {
        return lastBodyRot;
    }
}
