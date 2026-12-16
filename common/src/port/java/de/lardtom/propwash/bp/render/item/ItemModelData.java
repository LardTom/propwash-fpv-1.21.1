package de.lardtom.propwash.bp.render.item;

import com.google.gson.JsonObject;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class ItemModelData {
    public interface Values {
        default @Nullable String string(int index) {
            return null;
        }

        default @Nullable Integer color(int index) {
            return null;
        }

        default float number(int index) {
            return 0.0F;
        }

        default boolean flag(int index) {
            return false;
        }
    }

    @FunctionalInterface
    public interface Source {
        @Nullable Values of(ItemStack stack);
    }

    @FunctionalInterface
    public interface RangeProperty {
        float get(ItemStack stack, JsonObject params);
    }

    @FunctionalInterface
    public interface ConditionProperty {
        boolean get(ItemStack stack, JsonObject params);
    }

    @FunctionalInterface
    public interface SelectProperty {
        @Nullable String get(ItemStack stack, JsonObject params);
    }

    private static volatile Source source = stack -> null;
    private static final Map<String, RangeProperty> RANGES = new ConcurrentHashMap<>();
    private static final Map<String, ConditionProperty> CONDITIONS = new ConcurrentHashMap<>();
    private static final Map<String, SelectProperty> SELECTS = new ConcurrentHashMap<>();

    private ItemModelData() {
    }

    public static void source(Source values) {
        source = values;
    }

    public static @Nullable Values values(ItemStack stack) {
        return source.of(stack);
    }

    public static void range(String property, RangeProperty getter) {
        RANGES.put(property, getter);
    }

    public static void condition(String property, ConditionProperty getter) {
        CONDITIONS.put(property, getter);
    }

    public static void select(String property, SelectProperty getter) {
        SELECTS.put(property, getter);
    }

    static @Nullable RangeProperty range(String property) {
        return RANGES.get(property);
    }

    static @Nullable ConditionProperty condition(String property) {
        return CONDITIONS.get(property);
    }

    static @Nullable SelectProperty select(String property) {
        return SELECTS.get(property);
    }
}
