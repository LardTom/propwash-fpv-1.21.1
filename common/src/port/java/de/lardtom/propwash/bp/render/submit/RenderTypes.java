package de.lardtom.propwash.bp.render.submit;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class RenderTypes {
    private static final Map<ResourceLocation, RenderType> EYES = new ConcurrentHashMap<>();

    private RenderTypes() {
    }

    public static RenderType entitySolid(ResourceLocation texture) {
        return RenderType.entitySolid(texture);
    }

    public static RenderType entityCutout(ResourceLocation texture) {
        return RenderType.entityCutout(texture);
    }

    public static RenderType entityCutoutNoCull(ResourceLocation texture) {
        return RenderType.entityCutoutNoCull(texture);
    }

    public static RenderType entityTranslucent(ResourceLocation texture) {
        return RenderType.entityTranslucent(texture);
    }

    public static RenderType eyes(ResourceLocation texture) {
        return EYES.computeIfAbsent(texture, Shards::translucentEyes);
    }

    public static RenderType lines() {
        return RenderType.lines();
    }

    private static final class Shards extends RenderType {
        private Shards() {
            super("propwash_unused", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 0, false, false, () -> {
            }, () -> {
            });
        }

        static RenderType translucentEyes(ResourceLocation texture) {
            List<RenderStateShard> shards = List.of(RENDERTYPE_EYES_SHADER, new TextureStateShard(texture, false, false), TRANSLUCENT_TRANSPARENCY,
                    LEQUAL_DEPTH_TEST, CULL, COLOR_WRITE);
            return new RenderType("propwash_eyes", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, true,
                    () -> shards.forEach(RenderStateShard::setupRenderState), () -> shards.forEach(RenderStateShard::clearRenderState)) {
            };
        }
    }
}
