package de.lardtom.propwash.rescue.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.lardtom.propwash.compat.iris.client.IrisCompat;
import de.lardtom.propwash.drone.client.FpvView;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class HomeMarker {
    private static final int IDLE_COLOR = 0xB040FF90;
    private static final int ACTIVE_TINT = 0xE0FFC040;
    private static final int OPAQUE = 0xFF000000;
    private static final double POLE_HEIGHT = 3.0;
    private static final double MAX_DISTANCE_SQ = 256.0 * 256.0;
    private static final int SEGMENTS = 32;

    private HomeMarker() {
    }

    public static void submit(PoseStack poseStack, MultiBufferSource.BufferSource buffers, Camera view, DeltaTracker deltaTracker) {
        Vec3 home = RescueState.INSTANCE.home();
        if (home == null || Minecraft.getInstance().options.hideGui || FpvView.spectating() || IrisCompat.renderingShadowPass()) {
            return;
        }
        Vec3 camera = view.getPosition();
        if (camera == null || camera.distanceToSqr(home) > MAX_DISTANCE_SQ) {
            return;
        }
        int color = RescueState.INSTANCE.active() ? ACTIVE_TINT : IDLE_COLOR;
        if (IrisCompat.shaderPackActive(Util.getNanos())) {
            color |= OPAQUE;
        }
        float x = (float) (home.x - camera.x);
        float y = (float) (home.y + 0.02 - camera.y);
        float z = (float) (home.z - camera.z);
        PoseStack.Pose pose = poseStack.last();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        circle(pose, lines, x, y, z, 0.75F, color);
        circle(pose, lines, x, y, z, 0.3F, color);
        line(pose, lines, x, y, z, x, y + (float) POLE_HEIGHT, z, color);
        buffers.endBatch(RenderType.lines());
    }

    private static void circle(PoseStack.Pose pose, VertexConsumer lines, float x, float y, float z, float radius, int color) {
        for (int i = 0; i < SEGMENTS; i++) {
            float a0 = i * Mth.TWO_PI / SEGMENTS;
            float a1 = (i + 1) * Mth.TWO_PI / SEGMENTS;
            line(pose, lines, x + Mth.cos(a0) * radius, y, z + Mth.sin(a0) * radius, x + Mth.cos(a1) * radius, y, z + Mth.sin(a1) * radius, color);
        }
    }

    private static void line(PoseStack.Pose pose, VertexConsumer lines, float x0, float y0, float z0, float x1, float y1, float z1, int color) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float dz = z1 - z0;
        float length = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 1.0E-6F) {
            return;
        }
        dx /= length;
        dy /= length;
        dz /= length;
        lines.addVertex(pose, x0, y0, z0).setColor(color).setNormal(pose, dx, dy, dz);
        lines.addVertex(pose, x1, y1, z1).setColor(color).setNormal(pose, dx, dy, dz);
    }
}
