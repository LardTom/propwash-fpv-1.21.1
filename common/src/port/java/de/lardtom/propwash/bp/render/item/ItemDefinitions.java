package de.lardtom.propwash.bp.render.item;

import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Reader;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

public final class ItemDefinitions {
    private static final Logger LOG = LoggerFactory.getLogger("propwash/items");
    private static final ItemNode MISSING = new ItemNode.Empty();
    private static final Map<ResourceLocation, ItemNode> CACHE = new ConcurrentHashMap<>();
    private static final List<Function<ItemStack, @Nullable ResourceLocation>> VARIANTS = new CopyOnWriteArrayList<>();

    private ItemDefinitions() {
    }

    public static void clear() {
        CACHE.clear();
    }

    public static void variant(Function<ItemStack, @Nullable ResourceLocation> variant) {
        VARIANTS.add(variant);
    }

    public static ResourceLocation id(ItemStack stack) {
        for (Function<ItemStack, @Nullable ResourceLocation> variant : VARIANTS) {
            ResourceLocation id = variant.apply(stack);
            if (id != null) {
                return id;
            }
        }
        return BuiltInRegistries.ITEM.getKey(stack.getItem());
    }

    public static @Nullable ItemNode get(ResourceLocation id) {
        ItemNode node = CACHE.computeIfAbsent(id, ItemDefinitions::load);
        return node == MISSING ? null : node;
    }

    private static ItemNode load(ResourceLocation id) {
        ResourceLocation file = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "items/" + id.getPath() + ".json");
        Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(file);
        if (resource.isEmpty()) {
            return MISSING;
        }
        try (Reader reader = resource.get().openAsReader()) {
            return ItemNodes.definition(JsonParser.parseReader(reader).getAsJsonObject());
        } catch (Exception e) {
            LOG.warn("Item-Definition {} nicht lesbar: {}", file, e.getMessage());
            return MISSING;
        }
    }
}
