package de.lardtom.propwash.bp.render.item;

import com.google.gson.JsonPrimitive;
import org.jspecify.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

import java.util.ArrayList;
import java.util.List;

public final class ItemResolver {
    private ItemResolver() {
    }

    public static List<ItemLayer> resolve(ItemNode node, ItemContext context) {
        List<ItemLayer> layers = new ArrayList<>(2);
        resolve(node, context, null, layers);
        return layers;
    }

    private static void resolve(@Nullable ItemNode node, ItemContext context, @Nullable Matrix4fc outer, List<ItemLayer> layers) {
        if (node == null) {
            return;
        }
        switch (node) {
            case ItemNode.Model model -> {
                int[] tints = new int[model.tints().size()];
                for (int i = 0; i < tints.length; i++) {
                    tints[i] = tint(model.tints().get(i), context);
                }
                layers.add(new ItemLayer(model.model(), tints, combine(outer, model.transform()), null, null));
            }
            case ItemNode.Select select -> {
                Matrix4fc transform = combine(outer, select.transform());
                ItemNode chosen = select.fallback();
                Object value = selected(select, context);
                if (value != null) {
                    for (ItemNode.Case entry : select.cases()) {
                        if (matches(entry.when(), value)) {
                            chosen = entry.model();
                            break;
                        }
                    }
                }
                resolve(chosen, context, transform, layers);
            }
            case ItemNode.Range range -> {
                float value = rangeValue(range, context) * range.scale();
                ItemNode chosen = range.fallback();
                int index = -1;
                for (int i = 0; i < range.thresholds().length; i++) {
                    if (range.thresholds()[i] <= value) {
                        index = i;
                    }
                }
                if (index >= 0 && !Float.isNaN(value)) {
                    chosen = range.entries().get(index);
                }
                resolve(chosen, context, combine(outer, range.transform()), layers);
            }
            case ItemNode.Condition condition -> resolve(context.condition(condition.property(), condition.params()) ? condition.onTrue()
                    : condition.onFalse(), context, combine(outer, condition.transform()), layers);
            case ItemNode.Composite composite -> {
                Matrix4fc transform = combine(outer, composite.transform());
                for (ItemNode part : composite.models()) {
                    resolve(part, context, transform, layers);
                }
            }
            case ItemNode.Special special -> layers.add(new ItemLayer(special.base(), new int[0], combine(outer, special.transform()), special.type(),
                    special.params()));
            case ItemNode.Empty empty -> {
            }
        }
    }

    private static @Nullable Object selected(ItemNode.Select select, ItemContext context) {
        return switch (select.property()) {
            case "minecraft:display_context" -> context.displayContext();
            case "minecraft:custom_model_data" -> context.customString(select.params().has("index") ? select.params().get("index").getAsInt() : 0);
            case "minecraft:component" -> context.component(select.params().get("component").getAsString());
            default -> context.select(select.property(), select.params());
        };
    }

    private static float rangeValue(ItemNode.Range range, ItemContext context) {
        if ("minecraft:custom_model_data".equals(range.property())) {
            return context.customFloat(range.params().has("index") ? range.params().get("index").getAsInt() : 0);
        }
        return context.range(range.property(), range.params());
    }

    static boolean matches(List<JsonPrimitive> when, Object value) {
        for (JsonPrimitive candidate : when) {
            if (value instanceof Number number && candidate.isNumber()) {
                if (Float.compare(number.floatValue(), candidate.getAsFloat()) == 0) {
                    return true;
                }
            } else if (value instanceof Boolean flag && candidate.isBoolean()) {
                if (flag == candidate.getAsBoolean()) {
                    return true;
                }
            } else if (candidate.isString() && candidate.getAsString().equals(value.toString())) {
                return true;
            }
        }
        return false;
    }

    private static int tint(ItemNode.Tint tint, ItemContext context) {
        if ("minecraft:custom_model_data".equals(tint.type())) {
            Integer color = context.customColor(tint.index());
            return color == null ? tint.value() : 0xFF000000 | color;
        }
        return tint.value();
    }

    private static @Nullable Matrix4fc combine(@Nullable Matrix4fc outer, @Nullable Matrix4fc inner) {
        if (outer == null) {
            return inner;
        }
        if (inner == null) {
            return outer;
        }
        return new Matrix4f(outer).mul(inner);
    }
}
