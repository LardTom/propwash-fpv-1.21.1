package de.lardtom.propwash.bp.render.item;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import org.jspecify.annotations.Nullable;
import org.joml.Matrix4fc;

import java.util.List;

public sealed interface ItemNode {
    record Model(String model, List<Tint> tints, @Nullable Matrix4fc transform) implements ItemNode {
    }

    record Select(String property, JsonObject params, List<Case> cases, @Nullable ItemNode fallback, @Nullable Matrix4fc transform) implements ItemNode {
    }

    record Range(String property, JsonObject params, float scale, float[] thresholds, List<ItemNode> entries, @Nullable ItemNode fallback,
                 @Nullable Matrix4fc transform) implements ItemNode {
    }

    record Condition(String property, JsonObject params, ItemNode onTrue, ItemNode onFalse, @Nullable Matrix4fc transform) implements ItemNode {
    }

    record Composite(List<ItemNode> models, @Nullable Matrix4fc transform) implements ItemNode {
    }

    record Special(String type, JsonObject params, String base, @Nullable Matrix4fc transform) implements ItemNode {
    }

    record Empty() implements ItemNode {
    }

    record Case(List<JsonPrimitive> when, ItemNode model) {
    }

    record Tint(String type, int index, int value) {
    }
}
