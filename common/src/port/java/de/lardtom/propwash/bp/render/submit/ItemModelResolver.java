package de.lardtom.propwash.bp.render.submit;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.render.client.MeshResources;
import de.lardtom.propwash.bp.render.item.ItemContext;
import de.lardtom.propwash.bp.render.item.ItemDefinitions;
import de.lardtom.propwash.bp.render.item.ItemLayer;
import de.lardtom.propwash.bp.render.item.ItemNode;
import de.lardtom.propwash.bp.render.item.ItemResolver;
import de.lardtom.propwash.bp.render.item.ItemSpecials;
import de.lardtom.propwash.bp.render.item.StackContext;
import de.lardtom.propwash.bp.render.mesh.MeshModel;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ItemModelResolver {
    public static final ItemModelResolver INSTANCE = new ItemModelResolver();
    private static final Map<String, SpecialModelRenderer<?>> SPECIALS = new ConcurrentHashMap<>();
    private static final Map<String, MapCodec<? extends SpecialModelRenderer.Unbaked<?>>> UNBAKED = new ConcurrentHashMap<>();
    private static final Map<String, SpecialModelRenderer<?>> BAKED = new ConcurrentHashMap<>();

    public static void registerSpecial(String type, SpecialModelRenderer<?> renderer) {
        SPECIALS.put(type, renderer);
    }

    public static void registerSpecial(ResourceLocation type, MapCodec<? extends SpecialModelRenderer.Unbaked<?>> codec) {
        String key = type.toString();
        UNBAKED.put(key, codec);
        ItemSpecials.register(key, (stack, context, params, poseStack, buffers, light, overlay) -> {
            SpecialModelRenderer<?> renderer = special(key, params);
            if (renderer == null) {
                return false;
            }
            submitSpecial(renderer, stack, poseStack, new ImmediateCollector(buffers), light, overlay);
            return true;
        });
    }

    public static @Nullable SpecialModelRenderer<?> special(String type, @Nullable JsonObject params) {
        SpecialModelRenderer<?> fixed = SPECIALS.get(type);
        if (fixed != null) {
            return fixed;
        }
        MapCodec<? extends SpecialModelRenderer.Unbaked<?>> codec = UNBAKED.get(type);
        if (codec == null) {
            return null;
        }
        JsonObject json = params == null ? new JsonObject() : params;
        return BAKED.computeIfAbsent(type + json, key -> bake(type, codec, json));
    }

    private static @Nullable SpecialModelRenderer<?> bake(String type, MapCodec<? extends SpecialModelRenderer.Unbaked<?>> codec, JsonObject json) {
        SpecialModelRenderer.Unbaked<?> unbaked = codec.codec().parse(JsonOps.INSTANCE, json).resultOrPartial(error ->
                Constants.LOG.warn("Item-Modell: Spezial-Renderer {} nicht lesbar ({})", type, error)).orElse(null);
        return unbaked == null ? null : unbaked.bake(() -> Minecraft.getInstance().getEntityModels());
    }

    private static <T> void submitSpecial(SpecialModelRenderer<T> renderer, ItemStack stack, PoseStack poseStack, SubmitNodeCollector collector,
                                          int light, int overlay) {
        renderer.submit(renderer.extractArgument(stack), poseStack, collector, light, overlay, false, 0);
    }

    public void updateForNonLiving(ItemStackRenderState output, ItemStack item, ItemDisplayContext displayContext, Entity entity) {
        this.updateForTopItem(output, item, displayContext, entity.level(), null, entity.getId());
    }

    public void updateForTopItem(ItemStackRenderState output, ItemStack item, ItemDisplayContext displayContext, @Nullable Level level,
                                 @Nullable ItemOwner owner, int seed) {
        output.clear();
        if (item.isEmpty()) {
            return;
        }
        this.append(output, ItemDefinitions.id(item), new StackContext(item, displayContext), displayContext, item);
        if (output.isEmpty()) {
            output.setFallback(item.copy(), displayContext);
        }
    }

    public void updateForModel(ItemStackRenderState output, ResourceLocation itemModel, ItemContext context, ItemDisplayContext displayContext) {
        output.clear();
        this.append(output, itemModel, context, displayContext, ItemStack.EMPTY);
    }

    public void append(ItemStackRenderState output, ResourceLocation itemModel, ItemContext context, ItemDisplayContext displayContext,
                       ItemStack stack) {
        ItemNode node = ItemDefinitions.get(itemModel);
        if (node == null) {
            return;
        }
        output.displayContext = displayContext;
        for (ItemLayer layer : ItemResolver.resolve(node, context)) {
            ItemStackRenderState.LayerRenderState state = output.newLayer();
            MeshModel model = MeshResources.INSTANCE.model(layer.model());
            if (model != null) {
                state.setItemTransform(model.display(displayContext.getSerializedName()));
                state.setUsesBlockLight(model.sideLit());
            }
            if (layer.transform() != null) {
                state.setLocalTransform(layer.transform());
            }
            for (int tint : layer.tints()) {
                state.tintLayers().add(tint);
            }
            SpecialModelRenderer<?> special = layer.isSpecial() ? special(layer.special(), layer.params()) : null;
            if (special != null) {
                this.special(state, special, stack);
            } else {
                ItemQuadCache.Entry entry = ItemQuadCache.get(layer.model());
                state.setQuads(entry.quads());
                state.setExtents(entry::extents);
            }
        }
    }

    private <T> void special(ItemStackRenderState.LayerRenderState state, SpecialModelRenderer<T> renderer, ItemStack stack) {
        state.setupSpecialModel(renderer, renderer.extractArgument(stack));
        state.setExtents(() -> {
            java.util.List<org.joml.Vector3fc> found = new java.util.ArrayList<>();
            renderer.getExtents(v -> found.add(new org.joml.Vector3f(v)));
            return found.toArray(org.joml.Vector3fc[]::new);
        });
    }
}
