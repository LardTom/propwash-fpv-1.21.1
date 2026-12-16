package de.lardtom.propwash.bp.render.item;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class ItemSpecials {
    @FunctionalInterface
    public interface Special {
        boolean render(ItemStack stack, ItemDisplayContext context, JsonObject params, PoseStack poseStack, MultiBufferSource buffers, int light,
                       int overlay);
    }

    private static final Map<String, Special> SPECIALS = new ConcurrentHashMap<>();

    private ItemSpecials() {
    }

    public static void register(String type, Special special) {
        SPECIALS.put(type, special);
    }

    static @Nullable Special get(String type) {
        return SPECIALS.get(type);
    }
}
