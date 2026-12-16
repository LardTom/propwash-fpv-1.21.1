package de.lardtom.propwash.bp.render.submit;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.lardtom.propwash.bp.render.client.MeshDraw;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

public final class QuadDraw {
    private QuadDraw() {
    }

    public static int color(BakedQuad quad, int[] tints) {
        int index = quad.materialInfo().tintIndex();
        if (index < 0 || index >= tints.length) {
            return 0xFFFFFFFF;
        }
        int tint = tints[index];
        return tint >>> 24 == 0 ? tint | 0xFF000000 : tint;
    }

    public static void put(VertexConsumer consumer, PoseStack.Pose pose, BakedQuad quad, int argb, int light, int overlay) {
        Matrix4f matrix = pose.pose();
        Vector3f normal = pose.normal().transform(new Vector3f(quad.direction().getStepX(), quad.direction().getStepY(), quad.direction().getStepZ()))
                .normalize();
        int packed = MeshDraw.light(light, quad.materialInfo().lightEmission());
        Vector3f position = new Vector3f();
        for (int i = 0; i < 4; i++) {
            Vector3fc p = quad.position(i);
            matrix.transformPosition(p.x(), p.y(), p.z(), position);
            long uv = quad.packedUV(i);
            consumer.addVertex(position.x, position.y, position.z, argb, UVPair.unpackU(uv), UVPair.unpackV(uv), overlay, packed, normal.x, normal.y,
                    normal.z);
        }
    }
}
