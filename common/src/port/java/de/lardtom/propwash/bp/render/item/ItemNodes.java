package de.lardtom.propwash.bp.render.item;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import de.lardtom.propwash.bp.render.mesh.MeshException;
import de.lardtom.propwash.bp.render.mesh.MeshModels;
import org.jspecify.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

public final class ItemNodes {
    private ItemNodes() {
    }

    public static ItemNode definition(JsonObject json) {
        return node(json.getAsJsonObject("model"));
    }

    public static ItemNode node(JsonObject json) {
        String type = MeshModels.normalize(json.get("type").getAsString());
        Matrix4f transform = json.has("transformation") ? transformation(json.get("transformation")) : null;
        return switch (type) {
            case "minecraft:model" -> new ItemNode.Model(MeshModels.normalize(json.get("model").getAsString()), tints(json), transform);
            case "minecraft:select" -> select(json, transform);
            case "minecraft:range_dispatch" -> range(json, transform);
            case "minecraft:condition" -> new ItemNode.Condition(MeshModels.normalize(json.get("property").getAsString()), json,
                    node(json.getAsJsonObject("on_true")), node(json.getAsJsonObject("on_false")), transform);
            case "minecraft:composite" -> {
                List<ItemNode> models = new ArrayList<>();
                for (JsonElement entry : json.getAsJsonArray("models")) {
                    models.add(node(entry.getAsJsonObject()));
                }
                yield new ItemNode.Composite(List.copyOf(models), transform);
            }
            case "minecraft:special" -> {
                JsonObject special = json.getAsJsonObject("model");
                yield new ItemNode.Special(MeshModels.normalize(special.get("type").getAsString()), special,
                        MeshModels.normalize(json.get("base").getAsString()), transform);
            }
            case "minecraft:empty" -> new ItemNode.Empty();
            default -> throw new MeshException("Item-Modell: unbekannter Typ " + type);
        };
    }

    private static ItemNode select(JsonObject json, @Nullable Matrix4f transform) {
        List<ItemNode.Case> cases = new ArrayList<>();
        for (JsonElement entry : json.getAsJsonArray("cases")) {
            JsonObject object = entry.getAsJsonObject();
            JsonElement when = object.get("when");
            List<JsonPrimitive> values = new ArrayList<>();
            if (when.isJsonArray()) {
                for (JsonElement value : when.getAsJsonArray()) {
                    values.add(value.getAsJsonPrimitive());
                }
            } else {
                values.add(when.getAsJsonPrimitive());
            }
            cases.add(new ItemNode.Case(List.copyOf(values), node(object.getAsJsonObject("model"))));
        }
        ItemNode fallback = json.has("fallback") ? node(json.getAsJsonObject("fallback")) : null;
        return new ItemNode.Select(MeshModels.normalize(json.get("property").getAsString()), json, List.copyOf(cases), fallback, transform);
    }

    private static ItemNode range(JsonObject json, @Nullable Matrix4f transform) {
        JsonArray array = json.has("entries") ? json.getAsJsonArray("entries") : new JsonArray();
        List<float[]> keys = new ArrayList<>();
        List<ItemNode> nodes = new ArrayList<>();
        for (JsonElement entry : array) {
            JsonObject object = entry.getAsJsonObject();
            keys.add(new float[]{object.get("threshold").getAsFloat(), nodes.size()});
            nodes.add(node(object.getAsJsonObject("model")));
        }
        keys.sort((a, b) -> Float.compare(a[0], b[0]));
        float[] thresholds = new float[keys.size()];
        List<ItemNode> sorted = new ArrayList<>();
        for (int i = 0; i < keys.size(); i++) {
            thresholds[i] = keys.get(i)[0];
            sorted.add(nodes.get((int) keys.get(i)[1]));
        }
        float scale = json.has("scale") ? json.get("scale").getAsFloat() : 1.0F;
        ItemNode fallback = json.has("fallback") ? node(json.getAsJsonObject("fallback")) : null;
        return new ItemNode.Range(MeshModels.normalize(json.get("property").getAsString()), json, scale, thresholds, List.copyOf(sorted), fallback,
                transform);
    }

    private static List<ItemNode.Tint> tints(JsonObject json) {
        if (!json.has("tints")) {
            return List.of();
        }
        List<ItemNode.Tint> tints = new ArrayList<>();
        for (JsonElement entry : json.getAsJsonArray("tints")) {
            JsonObject object = entry.getAsJsonObject();
            String type = MeshModels.normalize(object.get("type").getAsString());
            int index = object.has("index") ? object.get("index").getAsInt() : 0;
            int value = switch (type) {
                case "minecraft:custom_model_data" -> object.has("default") ? color(object.get("default")) : ItemLayer.WHITE;
                case "minecraft:constant" -> color(object.get("value"));
                default -> object.has("default") ? color(object.get("default")) : ItemLayer.WHITE;
            };
            tints.add(new ItemNode.Tint(type, index, value));
        }
        return List.copyOf(tints);
    }

    static int color(JsonElement value) {
        if (value.isJsonArray()) {
            JsonArray rgb = value.getAsJsonArray();
            int r = Math.round(rgb.get(0).getAsFloat() * 255.0F);
            int g = Math.round(rgb.get(1).getAsFloat() * 255.0F);
            int b = Math.round(rgb.get(2).getAsFloat() * 255.0F);
            return 0xFF000000 | r << 16 | g << 8 | b;
        }
        return 0xFF000000 | value.getAsInt();
    }

    static Matrix4f transformation(JsonElement json) {
        if (json.isJsonArray()) {
            JsonArray array = json.getAsJsonArray();
            if (array.size() != 16) {
                throw new MeshException("Item-Modell: Matrix braucht 16 Werte");
            }
            float[] values = new float[16];
            for (int i = 0; i < 16; i++) {
                values[i] = array.get(i).getAsFloat();
            }
            return new Matrix4f().setTransposed(values);
        }
        JsonObject object = json.getAsJsonObject();
        Matrix4f result = new Matrix4f();
        if (object.has("translation")) {
            result.translation(vector(object.getAsJsonArray("translation")));
        }
        if (object.has("left_rotation")) {
            result.rotate(rotation(object.get("left_rotation")));
        }
        if (object.has("scale")) {
            result.scale(vector(object.getAsJsonArray("scale")));
        }
        if (object.has("right_rotation")) {
            result.rotate(rotation(object.get("right_rotation")));
        }
        return result;
    }

    private static Quaternionf rotation(JsonElement json) {
        if (json.isJsonArray()) {
            JsonArray q = json.getAsJsonArray();
            return new Quaternionf(q.get(0).getAsFloat(), q.get(1).getAsFloat(), q.get(2).getAsFloat(), q.get(3).getAsFloat());
        }
        JsonObject object = json.getAsJsonObject();
        Vector3f axis = vector(object.getAsJsonArray("axis"));
        return new Quaternionf().rotationAxis(object.get("angle").getAsFloat(), axis.x, axis.y, axis.z);
    }

    private static Vector3f vector(JsonArray array) {
        return new Vector3f(array.get(0).getAsFloat(), array.get(1).getAsFloat(), array.get(2).getAsFloat());
    }
}
