package de.lardtom.propwash.bp.content;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Create-Bridge ohne Minecraft (Backport-Plan 4.9): die erzeugten Rezepte unter
 * {@code neoforge/src/main/resources/data/propwash/recipe/create} gegen das Rezeptformat von Create 6 auf 1.21.1
 * (@4148fd8) und gegen die festen Id-Listen in {@code tools/create-bridge/ref}. Unabhängig vom Prüfer in
 * {@code create_bridge.py}, damit ein Fehler im Erzeuger nicht in beiden steckt.
 */
final class CreateBridgeRecipesTest {
    private static final JsonObject CREATE_LOADED = obj("{\"type\":\"neoforge:mod_loaded\",\"modid\":\"create\"}");
    private static final Set<String> STEP_TYPES = Set.of("create:pressing", "create:cutting", "create:filling", "create:deploying");
    private static final Set<String> FORBIDDEN = Set.of("minecraft:copper_nugget", "minecraft:iron_chain", "minecraft:resin_clump");

    private static Path root;
    private static Map<String, JsonObject> recipes;
    private static final Set<String> ITEMS = new HashSet<>();
    private static final Set<String> TAGS = new HashSet<>();
    private static final Set<String> FLUIDS = new HashSet<>();
    private static final Set<String> INCOMPLETE = new HashSet<>();
    private static JsonObject tree;

    @BeforeAll
    static void load() throws IOException {
        root = Path.of("").toAbsolutePath();
        while (!Files.isDirectory(root.resolve("tools/create-bridge"))) {
            root = root.getParent();
        }
        Path dir = root.resolve("neoforge/src/main/resources/data/propwash/recipe/create");
        recipes = new TreeMap<>();
        try (Stream<Path> files = Files.walk(dir)) {
            files.filter(p -> p.toString().endsWith(".json"))
                    .forEach(p -> recipes.put(dir.relativize(p).toString().replace('\\', '/'), read(p)));
        }
        Path ref = root.resolve("tools/create-bridge/ref");
        try (Stream<Path> files = Files.list(ref)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                JsonObject o = read(p);
                strings(o, "items", ITEMS);
                strings(o, "item_tags", TAGS);
                strings(o, "fluids", FLUIDS);
            }
        }
        tree = read(root.resolve("tools/create-bridge/tree.json"));
        for (Map.Entry<String, JsonElement> e : tree.getAsJsonObject("transitional").entrySet()) {
            if (!e.getKey().startsWith("_")) {
                INCOMPLETE.add("propwash:" + e.getValue().getAsJsonObject().get("id").getAsString());
            }
        }
        ITEMS.addAll(INCOMPLETE);
    }

    @Test
    void seventyOneRecipesInThreeStages() {
        assertEquals(71, recipes.size(), "Rezepte unter recipe/create");
        assertEquals(5, INCOMPLETE.size());
        assertTrue(INCOMPLETE.contains("propwash:incomplete_drone"), "Werkstück der Drohnen-Linie");
        int[] stages = new int[4];
        for (Map.Entry<String, JsonElement> cat : tree.getAsJsonObject("recipes").entrySet()) {
            cat.getValue().getAsJsonArray().forEach(e -> stages[e.getAsJsonObject().get("stage").getAsInt()]++);
        }
        assertEquals(List.of(32, 23, 16), List.of(stages[1], stages[2], stages[3]), "Rezepte je Stufe 1/2/3");
    }

    @Test
    void everyRecipeLoadsOnlyWithCreate() {
        List<String> errors = new ArrayList<>();
        recipes.forEach((path, r) -> {
            JsonArray expected = new JsonArray();
            expected.add(CREATE_LOADED);
            if (!expected.equals(r.get("neoforge:conditions"))) {
                errors.add(path + ": neoforge:conditions ist nicht [mod_loaded create]");
            }
            if (r.has("conditions")) {
                errors.add(path + ": conditions statt neoforge:conditions (1.20.1)");
            }
        });
        assertTrue(errors.isEmpty(), String.join("\n", errors));
    }

    @Test
    void fieldsMatchCreate6On1211() {
        List<String> errors = new ArrayList<>();
        recipes.forEach((path, r) -> {
            String type = r.get("type").getAsString();
            switch (type) {
                case "create:sequenced_assembly" -> sequenced(path, r, errors);
                case "create:mechanical_crafting" -> mechanical(path, r, errors);
                default -> processing(path, r, type, true, errors);
            }
        });
        assertTrue(errors.isEmpty(), String.join("\n", errors));
    }

    @Test
    void idsExistIn1211CreateOrBackport() {
        List<String> errors = new ArrayList<>();
        recipes.forEach((path, r) -> visit(r, path, errors));
        assertTrue(errors.isEmpty(), String.join("\n", errors));
    }

    @Test
    void noRecipeBuildsAFinishedDrone() {
        List<String> errors = new ArrayList<>();
        recipes.forEach((path, r) -> {
            if (path.startsWith("drone/")) {
                errors.add(path + ": fertige Drohnen entstehen auf der Drohnen-Linie, nicht als Rezept");
            }
            List<JsonElement> results = new ArrayList<>();
            if (r.has("results")) {
                r.getAsJsonArray("results").forEach(results::add);
            }
            if (r.has("result")) {
                results.add(r.get("result"));
            }
            for (JsonElement e : results) {
                JsonObject o = e.getAsJsonObject();
                if (o.has("id") && "propwash:drone".equals(o.get("id").getAsString())) {
                    errors.add(path + ": Ergebnis ist eine fertige Drohne");
                }
                if (o.has("components")) {
                    errors.add(path + ": Ergebnis mit Komponenten " + o.getAsJsonObject("components").keySet());
                }
            }
        });
        assertTrue(errors.isEmpty(), String.join("\n", errors));
    }

    @Test
    void incompleteItemsHaveModelTextureAndNames() {
        Path assets = root.resolve("neoforge/src/main/resources/assets");
        JsonObject en = read(assets.resolve("propwash_create_bridge/lang/en_us.json"));
        JsonObject de = read(assets.resolve("propwash_create_bridge/lang/de_de.json"));
        for (String id : INCOMPLETE) {
            String path = id.substring("propwash:".length());
            assertTrue(Files.isRegularFile(assets.resolve("propwash/models/item/" + path + ".json")), path + " Modell");
            assertTrue(Files.isRegularFile(assets.resolve("propwash/textures/item/" + path + ".png")), path + " Textur");
            assertTrue(en.has("item.propwash." + path) && de.has("item.propwash." + path), path + " Name en/de");
        }
    }

    @Test
    void standardRecipeConditionListed() {
        JsonObject c = read(root.resolve("tools/create-bridge/conditions.json"));
        JsonObject std = c.getAsJsonObject("standard_recipes");
        assertEquals(obj("{\"type\":\"propwash:standard_recipes\"}"), std.get("condition"));
        assertEquals(71, std.getAsJsonArray("recipes").size(), "normale Rezepte mit Create-Weg");
        assertEquals(71, std.getAsJsonArray("advancements").size(), "Fortschritte dieser Rezepte");
        Set<String> listed = new HashSet<>();
        strings(std, "recipes", listed);
        assertTrue(listed.stream().noneMatch(r -> r.contains("special/")), "Spezialrezepte ausgenommen");
        JsonObject nugget = c.getAsJsonObject("not_with_create");
        assertEquals(obj("{\"type\":\"neoforge:not\",\"value\":{\"type\":\"neoforge:mod_loaded\",\"modid\":\"create\"}}"),
                nugget.get("condition"));
        assertTrue(nugget.getAsJsonArray("recipes").toString().contains("propwash:copper_nugget"));
    }

    // --- Format je Typ (Create @4148fd8: ProcessingRecipeParams, getMax*Count, SequencedAssemblyRecipeSerializer) ---

    private static void processing(String where, JsonObject r, String type, boolean topLevel, List<String> errors) {
        // Items, Fluide, Ergebnisse, processing_time, heat_requirement, keep_held_item
        int[] limits;
        boolean duration = false;
        boolean heat = false;
        boolean keep = false;
        switch (type) {
            case "create:pressing" -> limits = new int[] {1, 0, 2, 1, 0};
            case "create:cutting" -> {
                limits = new int[] {1, 0, 4, 1, 0};
                duration = true;
            }
            case "create:filling" -> limits = new int[] {1, 1, 1, 1, 1};
            case "create:mixing", "create:compacting" -> {
                limits = new int[] {64, 2, 4, 1, 0};
                duration = true;
                heat = true;
            }
            case "create:deploying", "create:item_application" -> {
                limits = new int[] {2, 0, 4, 2, 0};
                keep = true;
            }
            default -> {
                errors.add(where + ": Rezepttyp " + type + " nicht vorgesehen");
                return;
            }
        }
        Set<String> allowed = new HashSet<>(Set.of("type", "ingredients", "results"));
        if (topLevel) {
            allowed.add("neoforge:conditions");
        }
        if (duration) {
            allowed.add("processing_time");
        }
        if (heat) {
            allowed.add("heat_requirement");
        }
        if (keep) {
            allowed.add("keep_held_item");
        }
        for (String key : r.keySet()) {
            if (!allowed.contains(key)) {
                errors.add(where + ": Feld " + key + " gibt es bei " + type + " nicht");
            }
        }
        int items = 0;
        int fluids = 0;
        for (JsonElement ing : r.getAsJsonArray("ingredients")) {
            if (ing.getAsJsonObject().has("fluid")) {
                fluids++;
            } else {
                items++;
            }
        }
        if (items > limits[0] || fluids > limits[1] || items < limits[3] || fluids < limits[4]) {
            errors.add(where + ": " + items + " Items/" + fluids + " Fluide passen nicht zu " + type);
        }
        int results = r.getAsJsonArray("results").size();
        if (results < 1 || results > limits[2]) {
            errors.add(where + ": " + results + " Ergebnisse, erlaubt bis " + limits[2]);
        }
        if (r.has("heat_requirement") && !Set.of("none", "heated", "superheated").contains(r.get("heat_requirement").getAsString())) {
            errors.add(where + ": heat_requirement unbekannt");
        }
    }

    private static void sequenced(String where, JsonObject r, List<String> errors) {
        Set<String> allowed = Set.of("neoforge:conditions", "type", "ingredient", "transitional_item", "sequence", "results", "loops");
        for (String key : r.keySet()) {
            if (!allowed.contains(key)) {
                errors.add(where + ": Feld " + key + " gibt es bei sequenced_assembly nicht");
            }
        }
        if (!r.has("ingredient") || !r.get("ingredient").isJsonObject()) {
            errors.add(where + ": ingredient (Singular, ein Objekt) fehlt");
        }
        String transitional = r.has("transitional_item") ? r.getAsJsonObject("transitional_item").get("id").getAsString() : "";
        if (!INCOMPLETE.contains(transitional)) {
            errors.add(where + ": transitional_item " + transitional + " ist keines der incomplete_*-Items");
        }
        if (r.has("loops") && r.get("loops").getAsInt() < 1) {
            errors.add(where + ": loops < 1");
        }
        JsonArray steps = r.getAsJsonArray("sequence");
        if (steps == null || steps.isEmpty()) {
            errors.add(where + ": sequence leer");
            return;
        }
        int n = 0;
        for (JsonElement s : steps) {
            JsonObject step = s.getAsJsonObject();
            String type = step.get("type").getAsString();
            String at = where + " Schritt " + ++n;
            if (!STEP_TYPES.contains(type)) {
                errors.add(at + ": " + type + " ist kein Schritt einer Sequenced Assembly");
                continue;
            }
            processing(at, step, type, false, errors);
            JsonObject first = step.getAsJsonArray("ingredients").get(0).getAsJsonObject();
            if (!first.has("item") || !transitional.equals(first.get("item").getAsString())) {
                errors.add(at + ": erste Zutat ist nicht das Transitional Item");
            }
            JsonArray out = step.getAsJsonArray("results");
            if (out.size() != 1 || !transitional.equals(out.get(0).getAsJsonObject().get("id").getAsString())) {
                errors.add(at + ": Ergebnis ist nicht das Transitional Item");
            }
        }
    }

    private static void mechanical(String where, JsonObject r, List<String> errors) {
        Set<String> allowed = Set.of("neoforge:conditions", "type", "accept_mirrored", "category", "group", "key", "pattern",
                "result", "show_notification");
        for (String key : r.keySet()) {
            if (!allowed.contains(key)) {
                errors.add(where + ": Feld " + key + " gibt es bei mechanical_crafting nicht");
            }
        }
        if (!r.has("accept_mirrored") || !r.get("accept_mirrored").getAsJsonPrimitive().isBoolean()) {
            errors.add(where + ": Pflichtfeld accept_mirrored fehlt");
        }
        JsonArray pattern = r.getAsJsonArray("pattern");
        Set<String> used = new HashSet<>();
        int width = pattern.get(0).getAsString().length();
        if (pattern.size() > 9 || width > 9) {
            errors.add(where + ": Muster größer als 9x9");
        }
        for (JsonElement row : pattern) {
            String s = row.getAsString();
            if (s.length() != width) {
                errors.add(where + ": Muster nicht rechteckig");
            }
            s.chars().filter(c -> c != ' ').forEach(c -> used.add(String.valueOf((char) c)));
        }
        if (!used.equals(r.getAsJsonObject("key").keySet())) {
            errors.add(where + ": Zeichen im Muster " + used + " passen nicht zu key " + r.getAsJsonObject("key").keySet());
        }
    }

    // --- Ids ---

    private static void visit(JsonElement e, String where, List<String> errors) {
        if (e.isJsonArray()) {
            e.getAsJsonArray().forEach(c -> visit(c, where, errors));
        } else if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            for (String key : List.of("item", "id")) {
                if (o.has(key) && o.get(key).isJsonPrimitive()) {
                    String id = o.get(key).getAsString();
                    if (FORBIDDEN.contains(id) || !ITEMS.contains(id)) {
                        errors.add(where + ": Item " + id + " gibt es nicht (1.21.1, Create @4148fd8, Backport)");
                    }
                }
            }
            if (o.has("tag") && !TAGS.contains(o.get("tag").getAsString())) {
                errors.add(where + ": Tag #" + o.get("tag").getAsString() + " gibt es nicht");
            }
            if (o.has("fluid") && !FLUIDS.contains(o.get("fluid").getAsString())) {
                errors.add(where + ": Fluid " + o.get("fluid").getAsString() + " gibt es nicht");
            }
            for (Map.Entry<String, JsonElement> c : o.entrySet()) {
                if (!c.getKey().equals("neoforge:conditions") && !c.getKey().equals("components")) {
                    visit(c.getValue(), where, errors);
                }
            }
        }
    }

    private static void strings(JsonObject o, String key, Set<String> into) {
        if (o.has(key)) {
            o.getAsJsonArray(key).forEach(e -> into.add(e.getAsString()));
        }
    }

    private static JsonObject obj(String json) {
        return JsonParser.parseString(json).getAsJsonObject();
    }

    private static JsonObject read(Path path) {
        try {
            return JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
