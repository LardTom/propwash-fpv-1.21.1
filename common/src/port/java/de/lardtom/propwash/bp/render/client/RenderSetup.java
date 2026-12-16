package de.lardtom.propwash.bp.render.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.lardtom.propwash.bp.render.item.ItemDefinitions;
import de.lardtom.propwash.bp.render.item.ItemPlacement;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.Item;

import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class RenderSetup {
    public static final String LOADER = "propwash:mesh";
    public static final Set<String> NAMESPACES = Set.of("propwash", "justmoreparts", "camdrones", "mobdefense");

    private RenderSetup() {
    }

    public static void reload() {
        MeshResources.INSTANCE.reload();
        ItemDefinitions.clear();
        ItemPlacement.clear();
    }

    public static List<Item> items() {
        List<Item> items = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (NAMESPACES.contains(BuiltInRegistries.ITEM.getKey(item).getNamespace())) {
                items.add(item);
            }
        }
        return items;
    }

    public static Map<ResourceLocation, String> meshStubs(ResourceManager manager) {
        Map<ResourceLocation, String> stubs = new HashMap<>();
        Map<ResourceLocation, Resource> found = manager.listResources("models", path -> path.getPath().endsWith(".json")
                && NAMESPACES.contains(path.getNamespace()));
        for (Map.Entry<ResourceLocation, Resource> entry : found.entrySet()) {
            try (Reader reader = entry.getValue().openAsReader()) {
                JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                if (json.has("loader") && LOADER.equals(json.get("loader").getAsString()) && json.has("mesh")) {
                    String path = entry.getKey().getPath();
                    ResourceLocation id = ResourceLocation.fromNamespaceAndPath(entry.getKey().getNamespace(),
                            path.substring("models/".length(), path.length() - ".json".length()));
                    stubs.put(id, json.get("mesh").getAsString());
                }
            } catch (Exception ignored) {
            }
        }
        return stubs;
    }
}
