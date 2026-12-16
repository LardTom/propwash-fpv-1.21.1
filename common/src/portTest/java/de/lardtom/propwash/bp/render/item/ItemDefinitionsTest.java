package de.lardtom.propwash.bp.render.item;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.lardtom.propwash.bp.render.mesh.MeshModel;
import de.lardtom.propwash.bp.render.mesh.MeshModels;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemDefinitionsTest {
    private static final Path RESOURCES = Path.of("src/upstream/resources");
    private static final List<String> CONTEXTS = List.of("none", "thirdperson_lefthand", "thirdperson_righthand", "firstperson_lefthand",
            "firstperson_righthand", "head", "gui", "ground", "fixed");

    private static Map<String, JsonObject> definitions(String ns) {
        Path root = RESOURCES.resolve("assets/" + ns + "/items");
        Map<String, JsonObject> found = new TreeMap<>();
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                String rel = root.relativize(file).toString().replace('\\', '/');
                found.put(ns + ":" + rel.substring(0, rel.length() - 5), JsonParser.parseString(Files.readString(file)).getAsJsonObject());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return found;
    }

    @Test
    void everyDefinitionResolvesToBakeableModels() {
        MeshModels models = new MeshModels(id -> {
            int colon = id.indexOf(':');
            Path file = RESOURCES.resolve("assets/" + id.substring(0, colon) + "/mesh/" + id.substring(colon + 1) + ".json");
            try {
                if (Files.isRegularFile(file)) {
                    return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                }
                var in = ItemDefinitionsTest.class.getResourceAsStream("/assets/minecraft/models/" + id.substring(colon + 1) + ".json");
                return in == null ? null : JsonParser.parseReader(new java.io.InputStreamReader(in)).getAsJsonObject();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
        Map<String, Integer> counts = new TreeMap<>();
        List<String> problems = new ArrayList<>();
        for (String ns : List.of("propwash", "justmoreparts", "camdrones", "mobdefense")) {
            for (Map.Entry<String, JsonObject> entry : definitions(ns).entrySet()) {
                counts.merge(ns, 1, Integer::sum);
                ItemNode root = ItemNodes.definition(entry.getValue());
                counts.merge("root " + root.getClass().getSimpleName(), 1, Integer::sum);
                count(root, counts);
                for (String context : CONTEXTS) {
                    List<ItemLayer> layers = ItemResolver.resolve(root, () -> context);
                    if (layers.isEmpty()) {
                        problems.add(entry.getKey() + " " + context + ": keine Ebene");
                    }
                    for (ItemLayer layer : layers) {
                        try {
                            MeshModel model = models.model(layer.model());
                            if (model.elements().isEmpty() && !model.generated() && !layer.isSpecial()) {
                                problems.add(entry.getKey() + " " + context + ": " + layer.model() + " ohne Geometrie");
                            }
                        } catch (RuntimeException e) {
                            problems.add(entry.getKey() + " " + context + ": " + e.getMessage());
                        }
                    }
                }
            }
        }
        counts.forEach((k, v) -> System.out.println("Items " + k + ": " + v));
        assertTrue(problems.isEmpty(), String.join("\n", problems.subList(0, Math.min(30, problems.size()))));
        assertEquals(68, counts.get("justmoreparts"), "JMP: Plan 2.7 nennt 64, content.json hat 68 (Phase 1, eine Akku-Render-Gruppe doppelt)");
        assertEquals(335, counts.get("propwash"), "Kern: 348 in main ohne Action-Cam, LED-Streifen und zone_marker (13)");
        assertEquals(38, counts.get("camdrones"), "Kino und Planer (Plan 2.7)");
        assertEquals(3, counts.get("mobdefense"), "Dispenser (Plan 2.7)");
        assertEquals(4, counts.get("special propwash:drone_build"), "Plan 2.7");
        assertEquals(1, counts.get("special propwash:remote_gimbals"), "Plan 2.7");
        assertEquals(1, counts.get("node Composite"), "Plan 2.7");
    }

    private static void count(ItemNode node, Map<String, Integer> counts) {
        if (node == null) {
            return;
        }
        counts.merge("node " + node.getClass().getSimpleName(), 1, Integer::sum);
        switch (node) {
            case ItemNode.Model model -> {
                if (!model.tints().isEmpty()) {
                    counts.merge("tinted models", 1, Integer::sum);
                }
            }
            case ItemNode.Select select -> {
                counts.merge("select " + select.property(), 1, Integer::sum);
                select.cases().forEach(c -> count(c.model(), counts));
                count(select.fallback(), counts);
            }
            case ItemNode.Range range -> {
                counts.merge("range " + range.property(), 1, Integer::sum);
                range.entries().forEach(e -> count(e, counts));
                count(range.fallback(), counts);
            }
            case ItemNode.Condition condition -> {
                count(condition.onTrue(), counts);
                count(condition.onFalse(), counts);
            }
            case ItemNode.Composite composite -> composite.models().forEach(m -> count(m, counts));
            case ItemNode.Special special -> counts.merge("special " + special.type(), 1, Integer::sum);
            case ItemNode.Empty empty -> {
            }
        }
    }

    @Test
    void selectsByDisplayContextCustomDataAndDamage() {
        JsonObject json = JsonParser.parseString("""
                {"model":{"type":"minecraft:select","property":"minecraft:display_context","cases":[{"when":["head"],"model":
                {"type":"minecraft:model","model":"a:worn"}}],"fallback":{"type":"minecraft:range_dispatch","property":"propwash:prop_damage",
                "entries":[{"threshold":0.5,"model":{"type":"minecraft:model","model":"a:damaged"}}],"fallback":{"type":"minecraft:select",
                "property":"minecraft:custom_model_data","index":0,"cases":[{"when":"ccw","model":{"type":"minecraft:model","model":"a:ccw",
                "tints":[{"type":"minecraft:custom_model_data","index":1,"default":255}]}}],"fallback":{"type":"minecraft:model","model":"a:cw"}}}}}
                """).getAsJsonObject();
        ItemNode root = ItemNodes.definition(json);
        assertEquals("a:worn", ItemResolver.resolve(root, () -> "head").getFirst().model());
        assertEquals("a:cw", ItemResolver.resolve(root, () -> "gui").getFirst().model());
        ItemContext ccw = new ItemContext() {
            @Override
            public String displayContext() {
                return "gui";
            }

            @Override
            public String customString(int index) {
                return "ccw";
            }

            @Override
            public Integer customColor(int index) {
                return index == 1 ? 0x123456 : null;
            }
        };
        ItemLayer layer = ItemResolver.resolve(root, ccw).getFirst();
        assertEquals("a:ccw", layer.model());
        assertEquals(0xFF123456, layer.tint(0));
        ItemContext damaged = new ItemContext() {
            @Override
            public String displayContext() {
                return "gui";
            }

            @Override
            public float range(String property, JsonObject params) {
                return 0.7F;
            }
        };
        assertEquals("a:damaged", ItemResolver.resolve(root, damaged).getFirst().model());
    }
}
