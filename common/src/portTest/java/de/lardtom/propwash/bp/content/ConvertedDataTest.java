package de.lardtom.propwash.bp.content;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConvertedDataTest {
    private static final Path ROOT = Path.of("src/converted/resources");
    private static final List<String> EXCLUDED = List.of("propwash:action_cam_", "propwash:led_strip", "propwash:zone_marker",
            "minecraft:iron_chain", "minecraft:resin_clump", "minecraft:copper_nugget", "minecraft:abandoned_camp", "minecraft:dappled_forest");

    private static List<Path> files(String glob) throws IOException {
        try (Stream<Path> walk = Files.walk(ROOT)) {
            return walk.filter(Files::isRegularFile).filter(p -> ROOT.relativize(p).toString().replace('\\', '/').matches(glob)).sorted().toList();
        }
    }

    private static JsonObject json(Path path) throws IOException {
        return JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static void walk(JsonElement node, String at, BiConsumer<String, JsonElement> visit) {
        if (node.isJsonObject()) {
            for (var entry : node.getAsJsonObject().entrySet()) {
                visit.accept(entry.getKey(), entry.getValue());
                walk(entry.getValue(), at + "/" + entry.getKey(), visit);
            }
        } else if (node.isJsonArray()) {
            for (JsonElement child : node.getAsJsonArray()) {
                walk(child, at, visit);
            }
        }
    }

    @Test
    void convertedTreeIsComplete() throws IOException {
        assertTrue(Files.isDirectory(ROOT), "common/src/converted/resources fehlt: python3 sync/converters/convert_data.py");
        assertTrue(files("data/propwash/recipe/.*\\.json").size() >= 50);
        assertTrue(files("data/propwash/advancement/.*\\.json").size() >= 80);
        assertTrue(files("data/propwash/loot_table/.*\\.json").size() >= 20);
        assertTrue(Files.exists(ROOT.resolve("data/propwash/recipe/copper_nugget.json")));
        assertTrue(Files.exists(ROOT.resolve("data/c/tags/item/nuggets/copper.json")));
    }

    @Test
    void recipesUseObjectIngredients() throws IOException {
        List<String> bad = new ArrayList<>();
        for (Path path : files("data/[a-z_]+/recipe/.*\\.json")) {
            JsonObject recipe = json(path);
            List<JsonElement> ingredients = new ArrayList<>();
            if (recipe.has("key")) {
                recipe.getAsJsonObject("key").entrySet().forEach(e -> ingredients.add(e.getValue()));
            }
            if (recipe.has("ingredients")) {
                recipe.getAsJsonArray("ingredients").forEach(ingredients::add);
            }
            for (JsonElement ingredient : ingredients) {
                JsonArray options = ingredient.isJsonArray() ? ingredient.getAsJsonArray() : null;
                for (JsonElement option : options == null ? List.of(ingredient) : options.asList()) {
                    if (!option.isJsonObject() || !(option.getAsJsonObject().has("item") || option.getAsJsonObject().has("tag"))) {
                        bad.add(ROOT.relativize(path) + ": " + option);
                    }
                }
            }
        }
        assertEquals(List.of(), bad);
    }

    @Test
    void lootAndAdvancementsUse1211Keys() throws IOException {
        List<String> bad = new ArrayList<>();
        for (Path path : files("data/[a-z_]+/(advancement|loot_table)/.*\\.json")) {
            walk(json(path), "", (key, value) -> {
                if (key.equals("modifier") || key.startsWith("minecraft:entity_type") || key.equals("loot_tables")) {
                    bad.add(ROOT.relativize(path) + ": " + key);
                }
                if (key.equals("conditions") && value.isJsonArray()) {
                    for (JsonElement c : value.getAsJsonArray()) {
                        if (c.isJsonObject() && !c.getAsJsonObject().has("condition")) {
                            bad.add(ROOT.relativize(path) + ": Bedingung ohne condition");
                        }
                    }
                }
                if (key.equals("functions") && value.isJsonArray()) {
                    for (JsonElement f : value.getAsJsonArray()) {
                        if (!f.getAsJsonObject().has("function")) {
                            bad.add(ROOT.relativize(path) + ": Funktion ohne function");
                        }
                    }
                }
            });
        }
        assertEquals(List.of(), bad);
    }

    @Test
    void nothingExcludedIsReferenced() throws IOException {
        List<String> bad = new ArrayList<>();
        for (Path path : files("data/.*\\.json")) {
            String text = Files.readString(path, StandardCharsets.UTF_8);
            for (String id : EXCLUDED) {
                if (text.contains("\"" + id) || text.contains("#" + id)) {
                    bad.add(ROOT.relativize(path) + ": " + id);
                }
            }
        }
        assertEquals(List.of(), bad);
    }

    @Test
    void structuresAreReadableIn1211() throws IOException {
        List<Path> structures = files("data/propwash/structure/.*\\.nbt");
        assertTrue(structures.size() >= 7);
        for (Path path : structures) {
            CompoundTag root = NbtIo.readCompressed(path, NbtAccounter.unlimitedHeap());
            assertEquals(3955, root.getInt("DataVersion"), path.toString());
            for (Tag block : root.getList("blocks", Tag.TAG_COMPOUND)) {
                CompoundTag data = ((CompoundTag) block).getCompound("nbt");
                for (String side : List.of("front_text", "back_text")) {
                    if (data.contains(side)) {
                        ListTag messages = data.getCompound(side).getList("messages", Tag.TAG_STRING);
                        assertEquals(4, messages.size(), path + " " + side);
                        for (int i = 0; i < messages.size(); i++) {
                            JsonParser.parseString(messages.getString(i));
                        }
                    }
                }
            }
        }
    }
}
