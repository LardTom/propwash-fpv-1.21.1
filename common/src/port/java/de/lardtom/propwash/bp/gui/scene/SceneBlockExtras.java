package de.lardtom.propwash.bp.gui.scene;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

public final class SceneBlockExtras {
    private static final Map<ResourceLocation, Extra> EXTRAS = new ConcurrentHashMap<>();

    private SceneBlockExtras() {
    }

    @FunctionalInterface
    public interface Extra {
        void render(BlockState state, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay);
    }

    public static void register(ResourceLocation block, Extra extra) {
        EXTRAS.put(block, extra);
    }

    public static boolean has(BlockState state) {
        return EXTRAS.containsKey(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    }

    static void render(BlockState state, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        Extra extra = EXTRAS.get(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        if (extra != null) {
            extra.render(state, poseStack, buffers, light, overlay);
        }
    }
}
