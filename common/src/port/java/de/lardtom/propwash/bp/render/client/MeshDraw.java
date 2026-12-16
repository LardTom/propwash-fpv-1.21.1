package de.lardtom.propwash.bp.render.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.lardtom.propwash.bp.render.mesh.MeshQuad;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Predicate;

public final class MeshDraw {
    public static final RenderType SOLID = Sheets.cutoutBlockSheet();
    public static final RenderType TRANSLUCENT = Sheets.translucentItemSheet();
    private static final int[] NO_TINTS = new int[0];

    private MeshDraw() {
    }

    public static boolean translucent(MeshQuad quad) {
        if (quad.texture().forceTranslucent()) {
            return true;
        }
        float u0 = Math.min(Math.min(quad.u(0), quad.u(1)), Math.min(quad.u(2), quad.u(3)));
        float u1 = Math.max(Math.max(quad.u(0), quad.u(1)), Math.max(quad.u(2), quad.u(3)));
        float v0 = Math.min(Math.min(quad.v(0), quad.v(1)), Math.min(quad.v(2), quad.v(3)));
        float v1 = Math.max(Math.max(quad.v(0), quad.v(1)), Math.max(quad.v(2), quad.v(3)));
        return SpriteAlpha.of(quad.texture().sprite(), u0, v0, u1, v1) == SpriteAlpha.Transparency.TRANSLUCENT;
    }

    public static void draw(List<MeshQuad> quads, PoseStack.Pose pose, MultiBufferSource buffers, int light, int overlay, int @Nullable [] tints) {
        draw(quads, pose, buffers, light, overlay, tints, null);
    }

    public static void draw(List<MeshQuad> quads, PoseStack.Pose pose, MultiBufferSource buffers, int light, int overlay, int @Nullable [] tints,
                            @Nullable Predicate<MeshQuad> filter) {
        VertexConsumer solid = null;
        VertexConsumer translucent = null;
        for (MeshQuad quad : quads) {
            if (filter != null && !filter.test(quad)) {
                continue;
            }
            boolean blend = translucent(quad);
            VertexConsumer target;
            if (blend) {
                if (translucent == null) {
                    translucent = buffers.getBuffer(TRANSLUCENT);
                }
                target = translucent;
            } else {
                if (solid == null) {
                    solid = buffers.getBuffer(SOLID);
                }
                target = solid;
            }
            quad(target, quad, pose, light, overlay, color(quad, tints == null ? NO_TINTS : tints));
        }
    }

    public static int color(MeshQuad quad, int[] tints) {
        if (!quad.tinted()) {
            return 0xFFFFFFFF;
        }
        return quad.tintIndex() < tints.length ? tints[quad.tintIndex()] : 0xFFFFFFFF;
    }

    public static int light(int packed, int emission) {
        if (emission <= 0) {
            return packed;
        }
        return LightTexture.pack(Math.max(LightTexture.block(packed), emission), LightTexture.sky(packed));
    }

    public static void quad(VertexConsumer consumer, MeshQuad quad, PoseStack.Pose pose, int light, int overlay, int argb) {
        TextureAtlasSprite sprite = MeshResources.blockSprite(quad.texture().sprite());
        Matrix4f matrix = pose.pose();
        Matrix3f normalMatrix = pose.normal();
        Vector3f normal = normalMatrix.transform(new Vector3f(quad.face().normal())).normalize();
        Vector3f position = new Vector3f();
        int packed = light(light, quad.lightEmission());
        for (int i = 0; i < 4; i++) {
            matrix.transformPosition(quad.x(i), quad.y(i), quad.z(i), position);
            consumer.addVertex(position.x, position.y, position.z, argb, sprite.getU(quad.u(i)), sprite.getV(quad.v(i)), overlay, packed,
                    normal.x, normal.y, normal.z);
        }
    }
}
