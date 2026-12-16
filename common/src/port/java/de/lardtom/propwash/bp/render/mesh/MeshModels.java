package de.lardtom.propwash.bp.render.mesh;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.jspecify.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class MeshModels {
    public static final String GENERATED = "minecraft:builtin/generated";
    public static final String ENTITY = "minecraft:builtin/entity";
    private static final int MAX_DEPTH = 32;

    @FunctionalInterface
    public interface Source {
        @Nullable JsonObject read(String id);
    }

    private final Source source;
    private final Map<String, MeshModel> cache = new ConcurrentHashMap<>();

    public MeshModels(Source source) {
        this.source = source;
    }

    public MeshModel model(String id) {
        String key = normalize(id);
        MeshModel known = this.cache.get(key);
        if (known != null) {
            return known;
        }
        MeshModel model = this.resolve(key);
        this.cache.put(key, model);
        return model;
    }

    public void clear() {
        this.cache.clear();
    }

    public static String normalize(String id) {
        int colon = id.indexOf(':');
        return colon < 0 ? "minecraft:" + id : id;
    }

    private MeshModel resolve(String id) {
        List<JsonObject> chain = new ArrayList<>();
        boolean generated = false;
        String current = id;
        while (current != null) {
            if (chain.size() >= MAX_DEPTH) {
                throw new MeshException("Modell " + id + ": Elternkette zu lang");
            }
            if (GENERATED.equals(current)) {
                generated = true;
                break;
            }
            if (ENTITY.equals(current)) {
                break;
            }
            JsonObject json = this.source.read(current);
            if (json == null) {
                throw new MeshException("Modell " + current + " fehlt" + (current.equals(id) ? "" : " (Elternmodell von " + id + ")"));
            }
            chain.add(json);
            current = json.has("parent") ? normalize(json.get("parent").getAsString()) : null;
        }
        List<MeshElement> elements = List.of();
        Map<String, JsonElement> rawTextures = new HashMap<>();
        Map<String, MeshTransform> display = new HashMap<>();
        String guiLight = null;
        Boolean occlusion = null;
        for (int i = chain.size() - 1; i >= 0; i--) {
            JsonObject json = chain.get(i);
            if (json.has("textures")) {
                for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("textures").entrySet()) {
                    rawTextures.put(entry.getKey(), entry.getValue());
                }
            }
        }
        for (JsonObject json : chain) {
            if (elements.isEmpty() && json.has("elements")) {
                elements = elements(id, json.getAsJsonArray("elements"));
            }
            if (json.has("display")) {
                for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("display").entrySet()) {
                    display.putIfAbsent(entry.getKey(), transform(entry.getValue().getAsJsonObject()));
                }
            }
            if (guiLight == null && json.has("gui_light")) {
                guiLight = json.get("gui_light").getAsString();
            }
            if (occlusion == null && json.has("ambientocclusion")) {
                occlusion = json.get("ambientocclusion").getAsBoolean();
            }
        }
        Map<String, MeshTexture> textures = new LinkedHashMap<>();
        for (String slot : rawTextures.keySet()) {
            MeshTexture texture = texture(rawTextures, slot, 0);
            if (texture != null) {
                textures.put(slot, texture);
            }
        }
        return new MeshModel(id, elements, Collections.unmodifiableMap(textures), Collections.unmodifiableMap(display),
                guiLight == null ? "side" : guiLight, generated, occlusion == null || occlusion);
    }

    private static @Nullable MeshTexture texture(Map<String, JsonElement> raw, String slot, int depth) {
        JsonElement value = raw.get(slot);
        if (value == null || depth > MAX_DEPTH) {
            return null;
        }
        if (value.isJsonObject()) {
            JsonObject object = value.getAsJsonObject();
            boolean translucent = object.has("force_translucent") && object.get("force_translucent").getAsBoolean();
            return new MeshTexture(normalize(object.get("sprite").getAsString()), translucent);
        }
        String text = value.getAsString();
        if (text.startsWith("#")) {
            return texture(raw, text.substring(1), depth + 1);
        }
        return new MeshTexture(normalize(text), false);
    }

    private static List<MeshElement> elements(String id, JsonArray array) {
        List<MeshElement> elements = new ArrayList<>(array.size());
        for (JsonElement entry : array) {
            elements.add(element(id, entry.getAsJsonObject()));
        }
        return Collections.unmodifiableList(elements);
    }

    private static MeshElement element(String id, JsonObject json) {
        Vector3f from = vector(json.getAsJsonArray("from"));
        Vector3f to = vector(json.getAsJsonArray("to"));
        Map<MeshDir, MeshFace> faces = new EnumMap<>(MeshDir.class);
        if (json.has("faces")) {
            for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("faces").entrySet()) {
                MeshDir dir = MeshDir.byKey(entry.getKey());
                if (dir == null) {
                    throw new MeshException("Modell " + id + ": unbekannte Seite " + entry.getKey());
                }
                faces.put(dir, face(id, entry.getValue().getAsJsonObject()));
            }
        }
        MeshRotation rotation = json.has("rotation") ? rotation(id, json.getAsJsonObject("rotation")) : null;
        int emission = json.has("light_emission") ? json.get("light_emission").getAsInt() : 0;
        if (emission < 0 || emission > 15) {
            throw new MeshException("Modell " + id + ": light_emission " + emission + " außerhalb 0–15");
        }
        boolean shade = !json.has("shade") || json.get("shade").getAsBoolean();
        String name = json.has("name") ? json.get("name").getAsString() : "";
        return new MeshElement(name, from, to, Collections.unmodifiableMap(faces), rotation, emission, shade);
    }

    private static MeshFace face(String id, JsonObject json) {
        MeshDir cull = json.has("cullface") ? MeshDir.byKey(json.get("cullface").getAsString()) : null;
        int tint = json.has("tintindex") ? json.get("tintindex").getAsInt() : -1;
        float[] uv = null;
        if (json.has("uv")) {
            JsonArray array = json.getAsJsonArray("uv");
            if (array.size() != 4) {
                throw new MeshException("Modell " + id + ": uv braucht 4 Werte");
            }
            uv = new float[]{array.get(0).getAsFloat(), array.get(1).getAsFloat(), array.get(2).getAsFloat(), array.get(3).getAsFloat()};
        }
        int rotation = json.has("rotation") ? json.get("rotation").getAsInt() : 0;
        if (rotation % 90 != 0 || rotation < 0 || rotation > 270) {
            throw new MeshException("Modell " + id + ": UV-Drehung " + rotation);
        }
        return new MeshFace(cull, tint, json.get("texture").getAsString(), uv, rotation / 90);
    }

    private static MeshRotation rotation(String id, JsonObject json) {
        Vector3f origin = vector(json.getAsJsonArray("origin"));
        boolean rescale = json.has("rescale") && json.get("rescale").getAsBoolean();
        if (!json.has("axis") && !json.has("angle")) {
            if (!json.has("x") && !json.has("y") && !json.has("z")) {
                throw new MeshException("Modell " + id + ": Drehung ohne axis/angle und ohne x/y/z");
            }
            return MeshRotation.euler(origin, number(json, "x"), number(json, "y"), number(json, "z"), rescale);
        }
        String axis = json.get("axis").getAsString();
        int index = switch (axis) {
            case "x" -> 0;
            case "y" -> 1;
            case "z" -> 2;
            default -> throw new MeshException("Modell " + id + ": unbekannte Drehachse " + axis);
        };
        return MeshRotation.axis(origin, index, json.get("angle").getAsFloat(), rescale);
    }

    private static float number(JsonObject json, String key) {
        return json.has(key) ? json.get(key).getAsFloat() : 0.0F;
    }

    private static MeshTransform transform(JsonObject json) {
        Vector3f rotation = json.has("rotation") ? vector(json.getAsJsonArray("rotation")) : new Vector3f();
        Vector3f translation = json.has("translation") ? vector(json.getAsJsonArray("translation")).mul(0.0625F) : new Vector3f();
        translation.set(clamp(translation.x, 5.0F), clamp(translation.y, 5.0F), clamp(translation.z, 5.0F));
        Vector3f scale = json.has("scale") ? vector(json.getAsJsonArray("scale")) : new Vector3f(1.0F, 1.0F, 1.0F);
        scale.set(clamp(scale.x, 4.0F), clamp(scale.y, 4.0F), clamp(scale.z, 4.0F));
        return new MeshTransform(rotation, translation, scale);
    }

    private static float clamp(float value, float limit) {
        return Math.max(-limit, Math.min(limit, value));
    }

    private static Vector3f vector(JsonArray array) {
        if (array == null || array.size() != 3) {
            throw new MeshException("Vektor braucht 3 Werte");
        }
        return new Vector3f(array.get(0).getAsFloat(), array.get(1).getAsFloat(), array.get(2).getAsFloat());
    }
}
