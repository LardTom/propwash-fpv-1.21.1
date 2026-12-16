package de.lardtom.propwash.bp.render.submit;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import org.joml.Vector3fc;

public record BakedQuad(Vector3fc position0, Vector3fc position1, Vector3fc position2, Vector3fc position3, long packedUV0, long packedUV1,
                        long packedUV2, long packedUV3, Direction direction, MaterialInfo materialInfo) {
    public static final int VERTEX_COUNT = 4;

    public Vector3fc position(int vertex) {
        return switch (vertex) {
            case 0 -> this.position0;
            case 1 -> this.position1;
            case 2 -> this.position2;
            case 3 -> this.position3;
            default -> throw new IndexOutOfBoundsException(vertex);
        };
    }

    public long packedUV(int vertex) {
        return switch (vertex) {
            case 0 -> this.packedUV0;
            case 1 -> this.packedUV1;
            case 2 -> this.packedUV2;
            case 3 -> this.packedUV3;
            default -> throw new IndexOutOfBoundsException(vertex);
        };
    }

    public record MaterialInfo(TextureAtlasSprite sprite, boolean translucent, int tintIndex, int lightEmission, boolean shade) {
        public boolean isTinted() {
            return this.tintIndex != -1;
        }

        public RenderType itemRenderType() {
            return this.translucent ? de.lardtom.propwash.bp.render.client.MeshDraw.TRANSLUCENT : de.lardtom.propwash.bp.render.client.MeshDraw.SOLID;
        }
    }
}
