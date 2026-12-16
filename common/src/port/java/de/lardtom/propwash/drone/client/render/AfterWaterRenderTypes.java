package de.lardtom.propwash.drone.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class AfterWaterRenderTypes extends RenderType {
    private static final int BUFFER_SIZE = 1536;
    private static final Set<RenderType> AFTER_WATER = ConcurrentHashMap.newKeySet();
    private static final Map<ResourceLocation, RenderType> BLUR_ITEMS = new HashMap<>();
    private static final Map<ResourceLocation, RenderType> GHOSTS = new HashMap<>();
    private static @Nullable RenderType blur;
    private static @Nullable RenderType fpvDisc;
    private static @Nullable RenderType halo;
    private static @Nullable RenderType trail;

    private AfterWaterRenderTypes() {
        super("propwash_unused", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 0, false, false, () -> {
        }, () -> {
        });
    }

    public static boolean drawsAfterWater(RenderType type) {
        return AFTER_WATER.contains(type);
    }

    public static boolean isHalo(RenderType type) {
        return type != null && type == halo;
    }

    public static synchronized RenderType blur() {
        if (blur == null) {
            blur = create("propwash_prop_blur", translucent(DroneRenderResources.WHITE_TEXTURE, false));
        }
        return blur;
    }

    public static synchronized RenderType fpvDisc() {
        if (fpvDisc == null) {
            fpvDisc = create("propwash_fpv_disc", translucent(DroneRenderResources.WHITE_TEXTURE, true));
        }
        return fpvDisc;
    }

    public static synchronized RenderType blurItems(ResourceLocation atlas) {
        return BLUR_ITEMS.computeIfAbsent(atlas, texture -> create("propwash_prop_blur_item", translucent(texture, false)));
    }

    public static synchronized RenderType ghost(ResourceLocation texture) {
        return GHOSTS.computeIfAbsent(texture, id -> create("propwash_ghost", translucent(id, true)));
    }

    public static synchronized RenderType halo() {
        if (halo == null) {
            halo = create("propwash_halo", List.of(RENDERTYPE_EYES_SHADER, new TextureStateShard(DroneRenderResources.WHITE_TEXTURE, false, false),
                    ADDITIVE_TRANSPARENCY, LEQUAL_DEPTH_TEST, COLOR_WRITE));
        }
        return halo;
    }

    public static synchronized RenderType trail() {
        if (trail == null) {
            trail = create("propwash_drone_trail", List.of(RENDERTYPE_EYES_SHADER, new TextureStateShard(DroneRenderResources.WHITE_TEXTURE, false, false),
                    TRANSLUCENT_TRANSPARENCY, LEQUAL_DEPTH_TEST, CULL, COLOR_WRITE));
        }
        return trail;
    }

    private static List<RenderStateShard> translucent(ResourceLocation texture, boolean depthWrite) {
        return List.of(RENDERTYPE_ENTITY_TRANSLUCENT_SHADER, new TextureStateShard(texture, false, false), TRANSLUCENT_TRANSPARENCY, NO_CULL,
                LIGHTMAP, OVERLAY, LEQUAL_DEPTH_TEST, depthWrite ? COLOR_DEPTH_WRITE : COLOR_WRITE);
    }

    private static RenderType create(String name, List<RenderStateShard> shards) {
        RenderType type = new RenderType(name, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, BUFFER_SIZE, false, true,
                () -> shards.forEach(RenderStateShard::setupRenderState), () -> shards.forEach(RenderStateShard::clearRenderState)) {
        };
        AFTER_WATER.add(type);
        return type;
    }
}
